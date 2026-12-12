"""Stage local weights and check numerical parity before publishing TorchScript."""

from __future__ import annotations

import json
from pathlib import Path
from tempfile import TemporaryDirectory

import torch

from .runtime import FeatureSpec, ModelLoader, file_digest, read_manifest, score_batch

SPEC_NAME = "feature_spec.json"
WEIGHTS_NAME = "deepfm_model.pth"
TRACE_NAME = "deepfm_traced.pt"


def sha256(path: Path) -> str:
    with path.open("rb") as stream:
        return file_digest(stream)


def _write_json(path: Path, document) -> None:
    path.write_text(
        json.dumps(document, ensure_ascii=False, allow_nan=False, indent=2) + "\n",
        encoding="utf-8",
    )


def save_training(directory: Path, checkpoint, spec: dict, history, name=WEIGHTS_NAME) -> Path:
    """Write the spec last, so incomplete replacements fail the checksum check."""
    directory.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=directory) as tmp:
        stage = Path(tmp)
        torch.save(checkpoint, stage / name)
        manifest = {**spec, "weights_sha256": sha256(stage / name)}
        _write_json(stage / SPEC_NAME, manifest)
        _write_json(stage / "training_history.json", history)
        for filename in (name, "training_history.json", SPEC_NAME):
            (stage / filename).replace(directory / filename)
    return directory / name


def read_spec(path: Path) -> dict:
    """Load the JSON contract. Legacy pickle migration is explicit and offline only."""
    if path.suffix != ".pkl":
        return read_manifest(path)

    # Only an explicitly supplied, trusted local training pickle may be migrated.
    import pickle

    with path.open("rb") as handle:
        previous = pickle.load(handle)
    sparse = previous["sparse_cols"]
    dense = previous["dense_cols"]
    scaler = previous["scaler"]
    return {
        "model": "DeepFM",
        "embedding_dim": 4,
        "label": "label",
        "task": "regression",
        "model_params": {"dnn_hidden_units": [64, 32], "dnn_dropout": 0.2},
        "sparse_features": {
            name: {key: previous["mappings"][name][key] for key in ("vocab", "vocab_size")} for name in sparse
        },
        "dense_features": dense,
        "feature_order": sparse + dense,
        "scaler": {
            name: {"min": float(low), "scale": float(span) or 1.0}
            for name, low, span in zip(dense, scaler.data_min_, scaler.data_range_, strict=True)
        },
    }


def load_bundle(model_path: Path, spec: dict):
    """Build a CPU model from a verified state dictionary or scripted archive."""
    return ModelLoader(device="cpu").load_with_spec(model_path, FeatureSpec.from_dict(spec))


def _probes(spec: dict) -> torch.Tensor:
    """Exercise unknown IDs, the upper vocabulary bound and varied dense values."""
    rows = torch.zeros((3, len(spec["feature_order"])), dtype=torch.float32)
    for index, column in enumerate(spec["feature_order"]):
        if column in spec["sparse_features"]:
            last = spec["sparse_features"][column]["vocab_size"] - 1
            rows[1, index] = min(1, last)
            rows[2, index] = last
        else:
            rows[1, index] = 0.5
            rows[2, index] = 1.0
    return rows


def export_trace(model_path: Path, spec_path: Path, directory: Path) -> Path:
    """Trace, reload from disk and compare single and batched scores before deployment."""
    spec = read_spec(spec_path)
    if model_path.suffix == ".pt" or spec.get("sequence_features"):
        raise ValueError("仅可导出使用标量特征的 DeepFM 权重文件")
    model = load_bundle(model_path, spec).model
    sample = _probes(spec)
    directory.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=directory) as tmp, torch.no_grad():
        trace = Path(tmp) / TRACE_NAME
        torch.jit.trace(model, sample[:1]).save(str(trace))
        deployed = torch.jit.load(str(trace), map_location="cpu").eval()
        for batch in (sample[:1], sample):
            torch.testing.assert_close(
                score_batch(deployed, batch),
                score_batch(model, batch),
                rtol=1e-5,
                atol=1e-6,
            )
        spec["model_sha256"] = sha256(trace)
        manifest = Path(tmp) / SPEC_NAME
        _write_json(manifest, spec)
        trace.replace(directory / TRACE_NAME)
        manifest.replace(directory / SPEC_NAME)
    return directory / TRACE_NAME

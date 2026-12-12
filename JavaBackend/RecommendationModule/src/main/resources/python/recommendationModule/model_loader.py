"""Load a local TorchScript artifact or rebuild DeepCTR from a tensor state dict."""

from __future__ import annotations

import hashlib
from dataclasses import dataclass
from pathlib import Path

import torch

from .features import (
    FeatureProcessor,
    FeatureSpec,
    SequenceFeatureSpec,
    SparseFeatureSpec,
    build_vocab_mapping,
    normalize_sparse,
)

__all__ = [
    "FeatureProcessor",
    "FeatureSpec",
    "ModelBundle",
    "ModelLoader",
    "SequenceFeatureSpec",
    "SparseFeatureSpec",
    "build_model_from_spec",
    "file_digest",
    "score_batch",
    "build_vocab_mapping",
    "normalize_sparse",
]

# DeepCTR 0.3.0 does not export every architecture supported by earlier releases.
_SUPPORTED_MODELS = {
    "DeepFM",
    "xDeepFM",
    "DIN",
    "WDL",
    "NFM",
    "DCN",
    "AutoInt",
    "AFM",
    "FM",
    "FNN",
    "DeepCrossing",
}


@dataclass(frozen=True)
class ModelBundle:
    model: torch.nn.Module
    feature_spec: FeatureSpec
    feature_names: list[str]
    device: torch.device


def build_model_from_spec(
    feature_spec: FeatureSpec, device: torch.device | str
) -> tuple[torch.nn.Module, list[str]]:
    """Build training and inference columns in the declared tensor order."""
    # A scripted model needs only PyTorch. DeepCTR also starts a version check at import.
    from deepctr_torch import models
    from deepctr_torch.inputs import DenseFeat, SparseFeat, VarLenSparseFeat

    name = feature_spec.model
    model_class = getattr(models, name, None) if name in _SUPPORTED_MODELS else None
    if model_class is None:
        raise ValueError(f"Unsupported model type: {name}")

    def sparse_column(spec: SparseFeatureSpec | SequenceFeatureSpec) -> SparseFeat:
        return SparseFeat(
            spec.name,
            vocabulary_size=spec.vocab_size,
            embedding_dim=spec.embedding_dim or feature_spec.embedding_dim,
        )

    # DeepCTR derives its input indices from linear columns followed by DNN-only
    # sequences. Sequence length columns are inserted by VarLenSparseFeat.
    linear_columns, dnn_columns = [], []
    for column in feature_spec.feature_order:
        if column in feature_spec.sparse_features:
            feature = sparse_column(feature_spec.sparse_features[column])
        elif column in feature_spec.dense_features:
            feature = DenseFeat(column, 1)
        elif column in feature_spec.sequence_features:
            seq = feature_spec.sequence_features[column]
            dnn_columns.append(
                VarLenSparseFeat(
                    sparse_column(seq),
                    maxlen=seq.max_len,
                    combiner=seq.combiner,
                    length_name=seq.length_name,
                )
            )
            continue
        else:
            continue
        linear_columns.append(feature)
        dnn_columns.append(feature)

    params = dict(feature_spec.model_params)
    params.setdefault("task", feature_spec.task)
    params["device"] = str(device)
    if name == "DIN":
        model = model_class(dnn_columns, **params)
    else:
        model = model_class(linear_columns, dnn_columns, **params)
    names = list(model.feature_index)
    if names != feature_spec.feature_order:
        raise ValueError("DeepCTR feature indices do not match feature_order")
    return model, names


def file_digest(stream) -> str:
    """Compute SHA-256 without loading the entire model or requiring Python 3.11."""
    digest = hashlib.sha256()
    for block in iter(lambda: stream.read(1024 * 1024), b""):
        digest.update(block)
    return digest.hexdigest()


@torch.inference_mode()
def score_batch(model: torch.nn.Module, batch: torch.Tensor) -> torch.Tensor:
    """Accept (N,) or (N, 1) outputs and validate one finite score per input."""
    output = model(batch)
    if isinstance(output, tuple):
        output = output[0]
    if output.shape not in ((len(batch),), (len(batch), 1)):
        raise ValueError("Expected one score per input row")
    scores = output.reshape(-1).to(device="cpu", dtype=torch.float32)
    if not torch.isfinite(scores).all():
        raise ValueError("Model returned non-finite scores")
    return scores


class ModelLoader:
    def __init__(
        self,
        feature_spec_path: str | Path | None = None,
        device: str | torch.device | None = None,
    ):
        self.feature_spec_path = feature_spec_path
        self.device = torch.device(device or ("cuda" if torch.cuda.is_available() else "cpu"))

    def load(self, model_path: str | Path) -> ModelBundle:
        """Verify the declared digest, then load local weights or a trusted .pt archive."""
        path = Path(model_path)
        spec = FeatureSpec.from_json(self.feature_spec_path or path.with_name("feature_spec.json"))
        return self.load_with_spec(path, spec)

    def load_with_spec(self, model_path: str | Path, spec: FeatureSpec) -> ModelBundle:
        """Reuse an already parsed feature contract during evaluation and export."""
        path = Path(model_path)
        scripted = path.suffix.lower() == ".pt"
        checksum = spec.model_sha256 if scripted else spec.weights_sha256
        if scripted and spec.schema_version == 2 and spec.weights_sha256 and not checksum:
            raise ValueError("Missing model_sha256. Export TorchScript with the current training spec first.")
        with path.open("rb") as artifact:
            if checksum is not None:
                if file_digest(artifact) != checksum.lower():
                    raise ValueError(f"SHA-256 mismatch for {path.name}")
                artifact.seek(0)
            if scripted:
                model = torch.jit.load(artifact, map_location=self.device)
                names = spec.feature_order
            else:
                checkpoint = torch.load(artifact, map_location=self.device, weights_only=True)
                if not isinstance(checkpoint, dict):
                    raise ValueError("Expected a PyTorch state dict")
                state = checkpoint.get("state_dict", checkpoint.get("model_state_dict", checkpoint))
                model, names = build_model_from_spec(spec, self.device)
                model.load_state_dict(state)
        model.eval()
        return ModelBundle(model, spec, names, self.device)

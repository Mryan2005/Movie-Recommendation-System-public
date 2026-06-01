import argparse
import json
import sys
from pathlib import Path

import numpy as np
import torch
from deepctr_torch.inputs import DenseFeat, SparseFeat, get_feature_names
from deepctr_torch.models import DeepFM


def load_spec(path: str) -> dict:
    spec_path = Path(path)
    if not spec_path.exists():
        raise FileNotFoundError(f"feature_spec.json not found: {spec_path}")
    with spec_path.open("r", encoding="utf-8") as f:
        return json.load(f)


def build_feature_columns(spec: dict) -> tuple[list, list]:
    embedding_dim = int(spec.get("embedding_dim", 8))
    sparse_columns = [
        SparseFeat(name, vocabulary_size=int(info["vocab_size"]), embedding_dim=embedding_dim)
        for name, info in spec.get("sparse_features", {}).items()
    ]
    dense_columns = [DenseFeat(name, 1) for name in spec.get("dense_features", [])]
    linear_feature_columns = sparse_columns + dense_columns
    dnn_feature_columns = sparse_columns + dense_columns
    return linear_feature_columns, dnn_feature_columns


def build_sparse_mappings(spec: dict) -> dict:
    mappings: dict[str, dict[str, int]] = {}
    for name, info in spec.get("sparse_features", {}).items():
        vocab = [str(value) for value in info.get("vocab", [])]
        mappings[name] = {value: index + 1 for index, value in enumerate(vocab)}
    return mappings


def encode_features(features: dict, spec: dict, mappings: dict) -> dict:
    feature_order = spec.get("feature_order") or []
    dense_features = set(spec.get("dense_features", []))
    sparse_features = set(spec.get("sparse_features", {}).keys())
    encoded: dict[str, np.ndarray] = {}
    for name in feature_order:
        if name in sparse_features:
            raw_value = features.get(name, "unknown")
            idx = mappings.get(name, {}).get(str(raw_value), 0)
            encoded[name] = np.array([idx], dtype="int32")
        elif name in dense_features:
            raw_value = features.get(name, 0.0)
            encoded[name] = np.array([float(raw_value)], dtype="float32")
        else:
            raw_value = features.get(name, 0)
            encoded[name] = np.array([raw_value])
    return encoded


def load_model(model_path: str, spec: dict) -> DeepFM:
    device = "cpu"
    model_type = spec.get("model", "DeepFM")
    if model_type != "DeepFM":
        raise ValueError(f"Unsupported model type: {model_type}")
    linear_feature_columns, dnn_feature_columns = build_feature_columns(spec)
    model = DeepFM(linear_feature_columns, dnn_feature_columns, task="regression", device=device)
    state = torch.load(model_path, map_location=device)
    model.load_state_dict(state)
    model.eval()
    return model


def main() -> None:
    parser = argparse.ArgumentParser(description="DeepCTR-PyTorch inference runner (DeepFM)")
    parser.add_argument("--model_path", required=True, help="Path to model.pth")
    parser.add_argument("--feature_spec", required=True, help="Path to feature_spec.json")
    args = parser.parse_args()

    payload = sys.stdin.read()
    if not payload.strip():
        raise ValueError("Input payload is empty")
    data = json.loads(payload)
    features = data.get("features", {})
    if not isinstance(features, dict):
        raise ValueError("features must be an object")

    spec = load_spec(args.feature_spec)
    feature_names = get_feature_names(build_feature_columns(spec)[0] + build_feature_columns(spec)[1])
    spec.setdefault("feature_order", feature_names)
    mappings = build_sparse_mappings(spec)

    model = load_model(args.model_path, spec)
    model_input = encode_features(features, spec, mappings)

    with torch.no_grad():
        prediction = model.predict(model_input, batch_size=1)
    score = float(prediction[0]) if len(prediction) > 0 else 0.0

    sys.stdout.write(json.dumps({"score": score}, ensure_ascii=False))


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        sys.stderr.write(str(exc))
        sys.exit(1)

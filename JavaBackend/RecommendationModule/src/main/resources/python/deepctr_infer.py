"""Single-row JSON inference entry point for local model artifacts."""

import argparse
import json
import sys

from recommendationModule import RecommendService


def main() -> None:
    parser = argparse.ArgumentParser(description="Score one row with DeepCTR or TorchScript")
    parser.add_argument("--model_path", required=True, help="Path to .pth weights or TorchScript")
    parser.add_argument("--feature_spec", required=True, help="Path to feature_spec.json")
    args = parser.parse_args()

    data = json.load(sys.stdin)
    features = data.get("features", {}) if isinstance(data, dict) else None
    if not isinstance(features, dict):
        raise ValueError("features must be an object")
    # DeepCTR's version check can print after inference has ended.
    # Keep stdout reserved for the response until the process exits.
    output = sys.stdout
    if __name__ == "__main__":
        sys.stdout = sys.stderr
    service = RecommendService(args.model_path, args.feature_spec, device="cpu")
    (score,) = service.predict_rows([features])
    json.dump({"score": score}, output, allow_nan=False)


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        sys.exit(str(exc))

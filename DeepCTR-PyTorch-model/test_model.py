"""Evaluate a fixed validation set without fitting encoders or mixing in synthetic ratings."""

import argparse
import json
import warnings
from pathlib import Path

import pandas as pd

from recommender.artifacts import SPEC_NAME, load_bundle, read_spec
from recommender.cli import database_args, database_splits
from recommender.features import encode
from recommender.metrics import evaluate
from recommender.pipeline import fingerprint, predict
from recommender.runtime import FeatureProcessor


def validation_frame(args, spec: dict) -> pd.DataFrame:
    """Reconstruct the original validation partition or read a supplied evaluation CSV."""
    run = spec.get("training", {})
    source = run.get("source", {})
    if args.valid_csv:
        frame = pd.read_csv(args.valid_csv)
    elif source.get("kind") == "csv":
        raise ValueError("请用 --valid-csv 指定验证文件")
    else:
        # Synthetic training rows cannot contribute to the held-out history.
        _, frame = database_splits(args, {**source.get("split", {}), "unrated_per_user": 0})
    if frame.empty:
        raise ValueError("没有验证样本，请提供带真实评分的 --valid-csv")
    expected = run.get("validation_sha256")
    if expected and not args.external:
        if fingerprint(frame, spec) != expected:
            raise ValueError("验证数据已变化，请使用原始快照，或用 --external 明确评估其他数据")
    else:
        warnings.warn("未核对原训练分割，本次评估无法保证与训练集独立", stacklevel=2)
    if len(frame) > args.samples:
        frame = frame.sample(n=args.samples, random_state=run.get("seed", 42))
    return frame


def main(argv=None):
    parser = argparse.ArgumentParser(description="使用原验证集评估 DeepFM 评分及排序")
    database_args(parser)
    parser.add_argument("--model", type=Path, required=True, help="权重 .pth 或 TorchScript .pt")
    parser.add_argument("--spec", type=Path, help="默认读取模型旁的 JSON，仅对可信旧文件显式指定 .pkl")
    parser.add_argument("--samples", type=int, default=20000)
    parser.add_argument("--topk", type=int, default=20)
    parser.add_argument("--valid-csv", "--valid_csv", type=Path)
    parser.add_argument("--external", action="store_true", help="评估另一个快照，不核对原验证集指纹")
    args = parser.parse_args(argv)
    if args.samples <= 0 or args.topk <= 0:
        parser.error("samples 和 topk 必须为正")
    spec = read_spec(args.spec or args.model.with_name(SPEC_NAME))
    bundle = load_bundle(args.model, spec)
    frame = validation_frame(args, spec)
    if spec.get("schema_version") == 2:
        matrix = encode(frame, spec)
    else:
        matrix = FeatureProcessor(bundle.feature_spec).build_matrix(frame.to_dict("records"))
    scores = predict(bundle.model, matrix, bundle.device)
    metrics = evaluate(frame, scores, spec.get("label", "label"), args.topk)
    print(json.dumps(metrics, indent=2, allow_nan=False))
    return metrics


if __name__ == "__main__":
    main()

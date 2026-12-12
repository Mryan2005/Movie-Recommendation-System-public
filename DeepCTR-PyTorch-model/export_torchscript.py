"""Export and validate a portable DeepFM model and matching JSON spec."""

import argparse
from pathlib import Path

from recommender.artifacts import SPEC_NAME, WEIGHTS_NAME, export_trace


def main(argv=None):
    parser = argparse.ArgumentParser(description="导出 TorchScript 并验证单条与批量预测")
    parser.add_argument("--model", type=Path, default=Path(WEIGHTS_NAME))
    parser.add_argument("--spec", type=Path, help="默认读取权重旁的 JSON，仅对可信旧文件显式指定 .pkl")
    parser.add_argument("--output-dir", "--output_dir", type=Path, help="默认写入权重所在目录")
    args = parser.parse_args(argv)
    path = export_trace(
        args.model,
        args.spec or args.model.with_name(SPEC_NAME),
        args.output_dir or args.model.parent,
    )
    print(f"单条与批量预测一致。请同时部署 {path} 和 {path.with_name(SPEC_NAME)}")


if __name__ == "__main__":
    main()

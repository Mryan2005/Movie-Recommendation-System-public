"""Train a DeepFM movie-rating regressor from a read-only MySQL snapshot."""

import argparse

from recommender.artifacts import WEIGHTS_NAME
from recommender.cli import (
    database_args,
    database_splits,
    options,
    train_and_save,
    training_args,
)
from recommender.features import Columns


def main(argv=None):
    parser = argparse.ArgumentParser(description="从 MySQL 训练 DeepFM 电影评分模型")
    database_args(parser)
    training_args(parser)
    parser.add_argument("--validation-fraction", type=float, default=0.2)
    parser.add_argument(
        "--unrated-per-user", type=int, default=10, help="每人未交互样本上限，设为 0 仅使用真实评分"
    )
    parser.add_argument("--output", help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    if args.output:
        print("旧参数 --output 从未生成 ONNX，现请使用 --output-dir 和 export_torchscript.py")
    settings = options(args)
    split = {
        "seed": settings.seed,
        "validation_fraction": args.validation_fraction,
        "unrated_per_user": args.unrated_per_user,
    }
    train, valid = database_splits(args, split)
    train_and_save(
        train,
        valid,
        Columns(),
        settings,
        args.output_dir,
        WEIGHTS_NAME,
        {"kind": "mysql", "split": split},
    )


if __name__ == "__main__":
    main()

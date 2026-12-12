"""Generic CSV entry point using the same DeepFM pipeline as the movie catalog."""

import argparse
from pathlib import Path

import pandas as pd

from recommender.cli import options, train_and_save, training_args
from recommender.features import Columns


def parse_list(value: str) -> tuple[str, ...]:
    return tuple(part.strip() for part in value.split(",") if part.strip())


def main(argv=None):
    parser = argparse.ArgumentParser(description="使用 CSV 训练 DeepFM 回归模型")
    training_args(parser, csv=True)
    parser.add_argument("--train-csv", "--train_csv", type=Path, default=Path("data/train.csv"))
    parser.add_argument("--valid-csv", "--valid_csv", type=Path)
    parser.add_argument("--label", default="rating")
    parser.add_argument("--sparse-features", "--sparse_features", type=parse_list, default="user_id,movie_id")
    parser.add_argument("--dense-features", "--dense_features", type=parse_list, default="")
    parser.add_argument("--scale-dense", action="store_true", help="根据训练集的数值范围归一化")
    args = parser.parse_args(argv)
    settings = options(args, hidden_units=(256, 128), dropout=0.0, scale_dense=args.scale_dense)
    columns = Columns(args.sparse_features, args.dense_features, args.label)
    train = pd.read_csv(args.train_csv)
    valid = pd.read_csv(args.valid_csv) if args.valid_csv else None
    if valid is not None and valid.empty:
        parser.error("验证 CSV 为空")
    train_and_save(train, valid, columns, settings, args.output_dir, "model.pth", {"kind": "csv"})


if __name__ == "__main__":
    main()

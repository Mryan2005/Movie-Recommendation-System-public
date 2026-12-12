"""Shared command-line options. Importing a script never opens a connection."""

import argparse
import os
from contextlib import closing
from pathlib import Path

from .artifacts import save_training
from .pipeline import TrainingOptions, fit


def database_args(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--db-host", default=os.getenv("DB_HOST", "localhost"))
    parser.add_argument("--db-port", type=int, default=os.getenv("DB_PORT", "3306"))
    parser.add_argument(
        "--db-user", default=os.getenv("DB_USER", os.getenv("SPRING_DATASOURCE_USERNAME", ""))
    )
    parser.add_argument(
        "--db-pass", default=os.getenv("DB_PASSWORD", os.getenv("SPRING_DATASOURCE_PASSWORD", ""))
    )
    parser.add_argument("--db-name", default=os.getenv("DB_NAME", "movie_demo"))


def database_splits(args, split_options: dict):
    """Use a consistent read-only snapshot and release the connection before fitting."""
    import pymysql

    from .data import build_splits

    with closing(
        pymysql.connect(
            host=args.db_host,
            port=args.db_port,
            database=args.db_name,
            user=args.db_user,
            password=args.db_pass,
            charset="utf8mb4",
        )
    ) as connection:
        with connection.cursor() as cursor:
            cursor.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ")
            cursor.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT, READ ONLY")
        return build_splits(connection, **split_options)


def training_args(parser: argparse.ArgumentParser, *, csv: bool = False) -> None:
    parser.add_argument("--output-dir", "--output_dir", type=Path, default=Path("output" if csv else "."))
    parser.add_argument("--epochs", type=int, default=10 if csv else 20)
    parser.add_argument("--embedding-dim", "--embedding_dim", type=int, default=8 if csv else 4)
    parser.add_argument("--batch-size", "--batch_size", type=int, default=256 if csv else 64)
    parser.add_argument("--learning-rate", "--learning_rate", type=float, default=1e-3)
    parser.add_argument("--cpu", action="store_true", help="强制使用 CPU")
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument(
        "--patience", type=int, default=0, help="验证 RMSE 连续未改善的轮数上限，0 表示不提前停止"
    )


def options(args, **kwargs) -> TrainingOptions:
    return TrainingOptions(
        epochs=args.epochs,
        batch_size=args.batch_size,
        learning_rate=args.learning_rate,
        embedding_dim=args.embedding_dim,
        cpu=args.cpu,
        seed=args.seed,
        patience=args.patience,
        **kwargs,
    )


def train_and_save(train, valid, columns, settings, directory, weights_name, source) -> Path:
    """Record reproducibility metadata without persisting database configuration."""
    state, spec, history = fit(train, valid, columns, settings)
    spec["training"]["source"] = source
    path = save_training(directory, state, spec, history, weights_name)
    run = spec["training"]
    print(f"训练样本 {len(train)}，验证样本 {run['validation_rows']}，选用第 {run['best_epoch']} 轮")
    print(f"模型权重已保存至 {path}")
    return path

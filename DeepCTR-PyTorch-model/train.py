import argparse
import json
import os

import pandas as pd
import torch
from deepctr_torch.inputs import DenseFeat, SparseFeat, get_feature_names
from deepctr_torch.models import DeepFM


def parse_list(value: str) -> list[str]:
    if not value:
        return []
    return [item.strip() for item in value.split(",") if item.strip()]


def load_csv(path: str) -> pd.DataFrame:
    if not os.path.exists(path):
        raise FileNotFoundError(f"找不到数据文件: {path}")
    return pd.read_csv(path)


def build_sparse_mappings(df: pd.DataFrame, sparse_features: list[str]) -> dict[str, dict]:
    mappings: dict[str, dict] = {}
    for feature in sparse_features:
        series = df[feature].fillna("unknown").astype(str)
        uniques = [value for value in pd.unique(series) if value != "unknown"]
        mapping = {value: index + 1 for index, value in enumerate(uniques)}
        mapping["unknown"] = 0
        mappings[feature] = {
            "mapping": mapping,
            "vocab": uniques,
            "vocab_size": len(uniques) + 1,
        }
    return mappings


def encode_sparse(df: pd.DataFrame, mappings: dict[str, dict]) -> pd.DataFrame:
    encoded = df.copy()
    for feature, spec in mappings.items():
        mapping = spec["mapping"]
        encoded[feature] = (
            encoded[feature]
            .fillna("unknown")
            .astype(str)
            .map(mapping)
            .fillna(0)
            .astype("int32")
        )
    return encoded


def encode_dense(df: pd.DataFrame, dense_features: list[str]) -> pd.DataFrame:
    encoded = df.copy()
    for feature in dense_features:
        encoded[feature] = encoded[feature].fillna(0).astype("float32")
    return encoded


def build_feature_columns(
    sparse_mappings: dict[str, dict],
    dense_features: list[str],
    embedding_dim: int,
) -> tuple[list, list]:
    sparse_columns = [
        SparseFeat(name, vocabulary_size=spec["vocab_size"], embedding_dim=embedding_dim)
        for name, spec in sparse_mappings.items()
    ]
    dense_columns = [DenseFeat(name, 1) for name in dense_features]
    linear_feature_columns = sparse_columns + dense_columns
    dnn_feature_columns = sparse_columns + dense_columns
    return linear_feature_columns, dnn_feature_columns


def build_model_input(
    df: pd.DataFrame,
    feature_names: list[str],
    sparse_features: list[str],
    dense_features: list[str],
) -> dict[str, pd.Series]:
    model_input = {}
    for name in feature_names:
        if name in dense_features:
            model_input[name] = df[name].astype("float32").values
        elif name in sparse_features:
            model_input[name] = df[name].astype("int32").values
        else:
            model_input[name] = df[name].values
    return model_input


def save_feature_spec(
    output_dir: str,
    sparse_mappings: dict[str, dict],
    dense_features: list[str],
    feature_names: list[str],
    label: str,
    model_name: str,
    embedding_dim: int,
):
    spec = {
        "model": model_name,
        "label": label,
        "embedding_dim": embedding_dim,
        "sparse_features": {
            name: {
                "vocab_size": mapping["vocab_size"],
                "vocab": mapping["vocab"],
            }
            for name, mapping in sparse_mappings.items()
        },
        "dense_features": dense_features,
        "feature_order": feature_names,
    }
    os.makedirs(output_dir, exist_ok=True)
    with open(os.path.join(output_dir, "feature_spec.json"), "w", encoding="utf-8") as f:
        json.dump(spec, f, ensure_ascii=False, indent=2)


def main():
    parser = argparse.ArgumentParser(description="DeepCTR-PyTorch 训练脚本（默认 DeepFM）")
    parser.add_argument("--train_csv", default="data/train.csv", help="训练数据 CSV 路径")
    parser.add_argument("--valid_csv", default="", help="验证数据 CSV 路径，可留空")
    parser.add_argument("--output_dir", default="output", help="模型输出目录")
    parser.add_argument("--label", default="rating", help="标签列名")
    parser.add_argument(
        "--sparse_features",
        default="user_id,movie_id",
        help="类别特征列名，逗号分隔",
    )
    parser.add_argument(
        "--dense_features",
        default="",
        help="数值特征列名，逗号分隔（可为空）",
    )
    parser.add_argument("--embedding_dim", type=int, default=8)
    parser.add_argument("--batch_size", type=int, default=256)
    parser.add_argument("--epochs", type=int, default=10)
    parser.add_argument("--learning_rate", type=float, default=1e-3)
    parser.add_argument("--cpu", action="store_true", help="强制使用 CPU")
    args = parser.parse_args()

    sparse_features = parse_list(args.sparse_features)
    dense_features = parse_list(args.dense_features)

    train_df = load_csv(args.train_csv)
    required_columns = sparse_features + dense_features + [args.label]
    missing = [col for col in required_columns if col not in train_df.columns]
    if missing:
        raise ValueError(f"训练数据缺少字段: {missing}")

    sparse_mappings = build_sparse_mappings(train_df, sparse_features)
    train_encoded = encode_sparse(train_df, sparse_mappings)
    train_encoded = encode_dense(train_encoded, dense_features)

    valid_encoded = None
    if args.valid_csv:
        valid_df = load_csv(args.valid_csv)
        missing_valid = [col for col in required_columns if col not in valid_df.columns]
        if missing_valid:
            raise ValueError(f"验证数据缺少字段: {missing_valid}")
        valid_encoded = encode_sparse(valid_df, sparse_mappings)
        valid_encoded = encode_dense(valid_encoded, dense_features)

    linear_feature_columns, dnn_feature_columns = build_feature_columns(
        sparse_mappings, dense_features, args.embedding_dim
    )
    feature_names = get_feature_names(linear_feature_columns + dnn_feature_columns)

    train_model_input = build_model_input(
        train_encoded, feature_names, sparse_features, dense_features
    )
    train_labels = train_encoded[args.label].values

    if valid_encoded is not None:
        valid_model_input = build_model_input(
            valid_encoded, feature_names, sparse_features, dense_features
        )
        valid_labels = valid_encoded[args.label].values
        validation_data = (valid_model_input, valid_labels)
    else:
        validation_data = None

    device = "cpu" if args.cpu or not torch.cuda.is_available() else "cuda"
    model = DeepFM(linear_feature_columns, dnn_feature_columns, task="regression", device=device)
    model.compile(
        optimizer="adam",
        loss="mse",
        metrics=["mse"],
        optimizer_params={"lr": args.learning_rate},
    )

    model.fit(
        train_model_input,
        train_labels,
        batch_size=args.batch_size,
        epochs=args.epochs,
        validation_data=validation_data,
        verbose=2,
    )

    os.makedirs(args.output_dir, exist_ok=True)
    torch.save(model.state_dict(), os.path.join(args.output_dir, "model.pth"))
    save_feature_spec(
        args.output_dir,
        sparse_mappings,
        dense_features,
        feature_names,
        args.label,
        "DeepFM",
        args.embedding_dim,
    )

    print(f"模型已保存到: {os.path.join(args.output_dir, 'model.pth')}")


if __name__ == "__main__":
    main()

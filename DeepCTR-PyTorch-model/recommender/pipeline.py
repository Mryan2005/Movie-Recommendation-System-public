"""One training loop for SQL and CSV data, using the serving model factory."""

from __future__ import annotations

import hashlib
import math
import random
from dataclasses import dataclass
from typing import Any

import numpy as np
import pandas as pd
import torch
from torch.utils.data import DataLoader, TensorDataset

from .features import Columns, encode, fit_spec
from .metrics import compute_metrics
from .runtime import FeatureSpec, build_model_from_spec, score_batch


@dataclass(frozen=True)
class TrainingOptions:
    """DeepFM defaults for the movie catalog. The generic CSV CLI supplies its own."""

    epochs: int = 20
    batch_size: int = 64
    embedding_dim: int = 4
    learning_rate: float = 1e-3
    seed: int = 42
    patience: int = 0
    cpu: bool = False
    hidden_units: tuple[int, ...] = (64, 32)
    dropout: float = 0.2
    scale_dense: bool = True

    def __post_init__(self):
        if min(self.epochs, self.batch_size, self.embedding_dim) <= 0:
            raise ValueError("epochs、batch_size、embedding_dim 必须为正")
        if not math.isfinite(self.learning_rate) or self.learning_rate <= 0:
            raise ValueError("learning_rate 必须为有限正数")
        if self.patience < 0 or not 0 <= self.seed < 2**32:
            raise ValueError("patience 不能为负，seed 必须在 uint32 范围内")

    def model_params(self) -> dict:
        return {
            "dnn_hidden_units": list(self.hidden_units),
            "dnn_dropout": self.dropout,
            "l2_reg_embedding": 1e-5,
            "l2_reg_linear": 1e-5,
            "seed": self.seed,
        }


def labels(frame: pd.DataFrame, name: str) -> np.ndarray:
    """A missing rating must never be substituted with a neutral training label."""
    values = pd.to_numeric(frame[name], errors="coerce").to_numpy(dtype=np.float32, na_value=np.nan)
    if not np.isfinite(values).all():
        raise ValueError(f"标签列 {name} 含空值或无效数字")
    return values


def fingerprint(frame: pd.DataFrame, spec: dict) -> str:
    """Identify the exact held-out rows without writing any raw samples to disk."""
    names = list(
        dict.fromkeys(
            [*spec["feature_order"], spec["label"]]
            + [name for name in ("user_id", "movie_id", "is_unrated") if name in frame]
        )
    )
    hashes = pd.util.hash_pandas_object(frame[names], index=False)
    return hashlib.sha256(hashes.to_numpy(dtype="<u8").tobytes()).hexdigest()


@torch.inference_mode()
def predict(model, inputs: np.ndarray, device: torch.device, batch_size: int = 1024) -> np.ndarray:
    """Predict in bounded batches with the same input layout as DJL."""
    if not len(inputs):
        raise ValueError("没有可预测的样本")
    model.eval()
    batches = torch.from_numpy(inputs).split(batch_size)
    return torch.cat([score_batch(model, batch.to(device)) for batch in batches]).numpy()


def _epoch(model, loader, optimizer, device) -> float:
    model.train()
    squared = torch.zeros((), device=device)
    for inputs, ratings in loader:
        optimizer.zero_grad(set_to_none=True)
        scores = model(inputs.to(device)).reshape(-1)
        loss = torch.nn.functional.mse_loss(scores, ratings.to(device), reduction="sum")
        # Match DeepCTR's summed regression objective and registered L2 weights.
        objective = loss + model.get_regularization_loss()
        if not torch.isfinite(objective):
            raise FloatingPointError("训练损失非有限值，请检查输入和学习率")
        objective.backward()
        optimizer.step()
        squared += loss.detach()
    return squared.item() / len(loader.dataset)


def fit(
    train: pd.DataFrame,
    valid: pd.DataFrame | None,
    columns: Columns,
    options: TrainingOptions,
) -> tuple[dict[str, torch.Tensor], dict[str, Any], list[dict]]:
    """Fit on training rows only. Return the best validation checkpoint, or the last epoch."""
    random.seed(options.seed)
    np.random.seed(options.seed)
    torch.manual_seed(options.seed)
    spec = fit_spec(
        train,
        columns,
        embedding_dim=options.embedding_dim,
        model_params=options.model_params(),
        scale_dense=options.scale_dense,
    )
    dataset = TensorDataset(
        torch.from_numpy(encode(train, spec)),
        torch.from_numpy(labels(train, columns.label)),
    )
    loader = DataLoader(
        dataset,
        batch_size=options.batch_size,
        shuffle=True,
        generator=torch.Generator().manual_seed(options.seed),
    )
    training = {
        "seed": options.seed,
        "train_rows": len(train),
        "validation_rows": 0,
        "batch_size": options.batch_size,
        "learning_rate": options.learning_rate,
    }
    has_validation = valid is not None and not valid.empty
    if has_validation:
        columns.require(valid)
        val_x, val_y = encode(valid, spec), labels(valid, columns.label)
        training.update(validation_rows=len(valid), validation_sha256=fingerprint(valid, spec))

    device = torch.device("cuda" if not options.cpu and torch.cuda.is_available() else "cpu")
    model, names = build_model_from_spec(FeatureSpec.from_dict(spec), device)
    if list(names) != spec["feature_order"]:
        raise ValueError("模型输入顺序与训练特征顺序不一致")
    optimizer = torch.optim.Adam(model.parameters(), lr=options.learning_rate)
    history = []
    best_rmse, best_epoch = math.inf, 0
    for epoch in range(1, options.epochs + 1):
        summary = {"epoch": epoch, "train_mse": _epoch(model, loader, optimizer, device)}
        if has_validation:
            scores = predict(model, val_x, device)
            summary.update(compute_metrics(val_y, scores))
        history.append(summary)
        print("  ".join(f"{name}={value:.6g}" for name, value in summary.items()))
        if not has_validation or summary["RMSE"] < best_rmse:
            best_rmse = summary.get("RMSE", math.inf)
            best_epoch = epoch
            checkpoint = {k: v.detach().to("cpu", copy=True) for k, v in model.state_dict().items()}
        elif options.patience and epoch - best_epoch >= options.patience:
            break
    if not all(torch.isfinite(value).all() for value in checkpoint.values()):
        raise FloatingPointError("模型参数包含非有限值，未写入权重")
    spec["training"] = {**training, "best_epoch": best_epoch, "epochs_run": len(history)}
    return checkpoint, spec, history

"""Regression and per-user retrieval metrics for held-out ratings."""

from __future__ import annotations

import numpy as np
import pandas as pd


def _vector(values, length: int) -> np.ndarray:
    vector = np.asarray(values, dtype=np.float64).reshape(-1)
    if len(vector) != length or not np.isfinite(vector).all():
        raise ValueError("预测与样本数量不符，或包含非有限值")
    return vector


def compute_metrics(y_true, y_pred) -> dict[str, float]:
    """Measure prediction error on real ratings, before rounding display values."""
    if not len(y_true):
        raise ValueError("没有可评估的评分")
    errors = _vector(y_pred, len(y_true)) - _vector(y_true, len(y_true))
    return {"MAE": float(np.abs(errors).mean()), "RMSE": float(np.sqrt(np.mean(errors**2)))}


def compute_topk_metrics(frame: pd.DataFrame, y_pred, k: int = 20) -> dict[str, float]:
    """Rank by raw user identity. Ratings >= 4 are relevant. Ties keep input order."""
    if k < 1 or frame.empty or frame["user_id"].isna().any():
        raise ValueError("排名评估需要用户、真实评分和正整数 K")
    ranked = pd.DataFrame(
        {
            "user": frame["user_id"].to_numpy(),
            "score": _vector(y_pred, len(frame)),
            "liked": _vector(frame["label"], len(frame)) >= 4,
        }
    ).sort_values("score", ascending=False, kind="stable")
    group = ranked.groupby("user", sort=False, observed=True)
    ranked["rank"] = group.cumcount() + 1
    top = ranked.loc[ranked["rank"] <= k]
    hits = top.groupby("user", sort=False, observed=True)["liked"].sum()
    liked = group["liked"].sum()
    # The ideal ranking puts all relevant movies first, up to K.
    discount = 1.0 / np.log2(top["rank"] + 1)
    dcg = (top["liked"] * discount).groupby(top["user"], observed=True).sum()
    ideal = np.cumsum(1 / np.log2(np.arange(2, min(k, len(top)) + 2)))
    ideal = np.insert(ideal, 0, 0.0)
    idcg = pd.Series(ideal[liked.clip(upper=k).to_numpy()], index=liked.index)
    return {
        f"Precision@{k}": float(hits.mean() / k),
        f"HitRate@{k}": float(hits.gt(0).mean()),
        f"Recall@{k}": float(hits.div(liked.replace(0, np.nan)).fillna(0).mean()),
        f"NDCG@{k}": float(dcg.div(idcg.replace(0, np.nan)).fillna(0).mean()),
    }


def evaluate(frame: pd.DataFrame, predictions, label: str, k: int) -> dict[str, float]:
    """Ignore synthetic neutral samples and never merge users encoded as OOV."""
    real = frame.get("is_unrated", pd.Series(0, index=frame.index)).eq(0).to_numpy()
    scores = _vector(predictions, len(frame))[real]
    observed = frame.loc[real]
    metrics = compute_metrics(observed[label], scores)
    if "user_id" in frame:
        metrics.update(compute_topk_metrics(observed.assign(label=observed[label]), scores, k))
    return metrics

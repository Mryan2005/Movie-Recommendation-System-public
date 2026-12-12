"""Fit categories and ranges on the training partition, never on validation rows."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

import numpy as np
import pandas as pd

SPARSE_COLUMNS = [
    "user_id",
    "movie_id",
    "genre",
    "main_type",
    "language",
    "director",
    "country_region",
    "movie_tags",
    "user_top_emotion_tag",
    "user_sentiment",
    "user_favorite_genres",
    "user_disliked_genres",
]
DENSE_COLUMNS = [
    "user_avg_rating",
    "user_comment_count",
    "user_fav_actor_count",
    "user_fav_role_count",
    "user_fav_movie_count",
    "movie_avg_rating",
    "movie_comment_count",
    "movie_fav_count",
    "runtime",
    "user_emotion_tag_count",
    "genre_match_score",
    "genre_dislike_match_score",
]
DEFAULTS = {
    **dict.fromkeys(SPARSE_COLUMNS, "unknown"),
    **dict.fromkeys(DENSE_COLUMNS, 0),
    "user_sentiment": "neutral",
    "user_avg_rating": 3.0,
    "movie_avg_rating": 3.0,
    "runtime": 90,
}


@dataclass(frozen=True)
class Columns:
    """Describe raw inputs. Order here is the flat TorchScript tensor layout."""

    sparse: tuple[str, ...] = tuple(SPARSE_COLUMNS)
    dense: tuple[str, ...] = tuple(DENSE_COLUMNS)
    label: str = "label"

    def __post_init__(self):
        names = [*self.sparse, *self.dense, self.label]
        if len(names) == 1 or not all(names) or len(set(names)) != len(names):
            raise ValueError("特征不能为空或重复，也不能包含标签列")

    def require(self, frame: pd.DataFrame) -> None:
        """Reject incomplete frames rather than silently training on a constant."""
        missing = set((*self.sparse, *self.dense, self.label)) - set(frame)
        if missing:
            raise ValueError(f"数据缺少字段: {sorted(missing)}")


def _categories(values: pd.Series, default: str) -> pd.Series:
    text = values.replace([np.inf, -np.inf], np.nan).astype("string").fillna(default).str.strip()
    if values.name.endswith("_id"):
        text = text.str.replace(r"^([+-]?[0-9]+)\.0$", r"\1", regex=True)
    return text.replace("", "unknown")


def _numbers(values: pd.Series, default: float) -> np.ndarray:
    numbers = pd.to_numeric(values, errors="coerce").to_numpy(dtype=np.float64, na_value=np.nan)
    return np.where(np.isfinite(numbers), numbers, default)


def fit_spec(
    train: pd.DataFrame,
    columns: Columns,
    *,
    embedding_dim: int,
    model_params: dict[str, Any],
    scale_dense: bool = True,
) -> dict:
    """Build a portable, versioned JSON spec with OOV row zero in every embedding."""
    columns.require(train)
    if train.empty or embedding_dim < 1:
        raise ValueError("训练数据不能为空，嵌入维度必须为正")
    defaults = {
        **{name: DEFAULTS[name] if name in SPARSE_COLUMNS else "unknown" for name in columns.sparse},
        **{name: DEFAULTS[name] if name in DENSE_COLUMNS else 0 for name in columns.dense},
    }
    sparse = {}
    for name in columns.sparse:
        values = _categories(train[name], defaults[name])
        vocab = values[values != "unknown"].unique().tolist()
        sparse[name] = {
            "vocab_size": len(vocab) + 1,
            "vocab": vocab,
            "embedding_dim": embedding_dim,
        }
    scaler = {}
    for name in columns.dense:
        values = _numbers(train[name], defaults[name])
        # The denominator is the range, not sklearn's multiplicative scale_.
        low, span = (float(values.min()), float(np.ptp(values))) if scale_dense else (0.0, 1.0)
        scaler[name] = {"min": low, "scale": span or 1.0}
    return {
        "schema_version": 2,
        "model": "DeepFM",
        "task": "regression",
        "embedding_dim": embedding_dim,
        "model_params": model_params,
        "label": columns.label,
        "sparse_features": sparse,
        "dense_features": list(columns.dense),
        "sequence_features": {},
        "feature_order": [*columns.sparse, *columns.dense],
        "defaults": defaults,
        "scaler": scaler,
    }


def encode(frame: pd.DataFrame, spec: dict) -> np.ndarray:
    """Apply the fitted spec column-wise without mutating the original user IDs."""
    result = np.empty((len(frame), len(spec["feature_order"])), dtype=np.float32)
    for i, name in enumerate(spec["feature_order"]):
        default = spec.get("defaults", {}).get(name)
        if name in spec["sparse_features"]:
            vocab = spec["sparse_features"][name]["vocab"]
            lookup = {value: index for index, value in enumerate(vocab, 1)}
            values = _categories(frame[name], default or "unknown")
            result[:, i] = values.map(lookup).fillna(0)
        else:
            values = _numbers(frame[name], default or 0.0)
            params = spec.get("scaler", {}).get(name, {"min": 0.0, "scale": 1.0})
            result[:, i] = (values - params["min"]) / params["scale"]
    if not np.isfinite(result).all():
        raise ValueError("特征超出有限 float32 范围")
    return result

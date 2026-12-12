"""Candidate ranking shared by the application and the single-score JSON runner."""

from __future__ import annotations

import logging
import uuid
from collections.abc import Iterable
from itertools import islice
from pathlib import Path
from typing import Any

import torch

from .model_loader import FeatureProcessor, ModelLoader, score_batch

logger = logging.getLogger("recommendationModule")
Row = dict[str, Any]


class RecommendService:
    def __init__(
        self,
        model_path: str | Path | None = None,
        feature_spec_path: str | Path | None = None,
        device: str | None = None,
        feature_name_map: dict[str, str] | None = None,
        batch_size: int = 256,
    ) -> None:
        if batch_size <= 0:
            raise ValueError("batch_size must be positive")
        self.batch_size = batch_size
        self.feature_name_map = feature_name_map or {}
        self.model: torch.nn.Module | None = None
        self.feature_spec = None
        self.feature_names: list[str] = []
        self.device: torch.device | None = None
        self.processor: FeatureProcessor | None = None
        if model_path:
            self.load_model(model_path, feature_spec_path=feature_spec_path, device=device)

    def load_model(
        self,
        model_path: str | Path,
        feature_spec_path: str | Path | None = None,
        device: str | None = None,
    ) -> None:
        """Replace the current model after its metadata and weights have been verified."""
        bundle = ModelLoader(feature_spec_path, device).load(model_path)
        self.processor = FeatureProcessor(bundle.feature_spec, self.feature_name_map, bundle.feature_names)
        self.model = bundle.model
        self.feature_spec = bundle.feature_spec
        self.feature_names = bundle.feature_names
        self.device = bundle.device

    @torch.inference_mode()
    def predict_rows(self, rows: Iterable[Row]) -> list[float]:
        """Evaluate one float32 score per row using the same forward path for .pt and .pth."""
        if self.model is None or self.processor is None:
            raise RuntimeError("Model not loaded")
        scores = []
        iterator = iter(rows)
        while batch := list(islice(iterator, self.batch_size)):
            matrix = self.processor.build_matrix(batch)
            values = score_batch(self.model, torch.as_tensor(matrix, device=self.device))
            scores.extend(values.tolist())
        return scores

    def predict(self, user_features: Row | Iterable[Row], item_features: list) -> list:
        """Score one user's items, aligned pairs or a list of item groups per user."""
        users = [user_features] if isinstance(user_features, dict) else list(user_features)
        if not isinstance(item_features, list):
            raise ValueError("item_features must be a list")
        if item_features and isinstance(item_features[0], list):
            groups = item_features
        elif len(users) == 1:
            groups = [item_features]
        else:
            groups = [[item] for item in item_features]
        if len(groups) != len(users):
            raise ValueError("item_features must align with user_features")

        scores = self.predict_rows(
            {**user, **item} for user, group in zip(users, groups, strict=True) for item in group
        )
        if len(groups) <= 1:
            return scores
        iterator = iter(scores)
        return [list(islice(iterator, len(group))) for group in groups]

    def rank_candidates(
        self,
        user_input: Row,
        candidate_items: list[Row],
        top_k: int | None = 10,
        request_id: str | None = None,
    ) -> Row:
        """Rank candidate items for one user, retaining source order for ties."""
        if top_k is not None and (type(top_k) is not int or top_k <= 0):
            raise ValueError("top_k must be a positive integer")
        user_id = user_input.get("user_id")
        user_features = dict(user_input.get("user_features", {}))
        context = user_input.get("context", {})
        if isinstance(context, dict):
            user_features.update(context)
        if user_id is not None:
            user_features.setdefault("user_id", user_id)
        logger.info(
            "ranking candidates",
            extra={"request_id": request_id or str(uuid.uuid4()), "candidate_count": len(candidate_items)},
        )
        uses_movie_id = self.feature_spec and "movie_id" in self.feature_spec.sparse_features

        def rows() -> Iterable[Row]:
            for item in candidate_items:
                merged = {**user_features, **item}
                if uses_movie_id and "item_id" in item and "movie_id" not in item:
                    merged["movie_id"] = item["item_id"]
                yield merged

        scores = self.predict_rows(rows())
        recommendations = [
            {"item_id": item.get("item_id", item.get("movie_id")), "score": score}
            for item, score in zip(candidate_items, scores, strict=True)
        ]
        recommendations.sort(key=lambda entry: entry["score"], reverse=True)
        return {"user_id": user_id, "recommendations": recommendations[:top_k]}

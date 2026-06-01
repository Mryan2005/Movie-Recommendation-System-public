from __future__ import annotations

import logging
import uuid
from typing import Any, Dict, Iterable, List, Optional, Tuple

import numpy as np
import torch

from .model_loader import FeatureProcessor, ModelBundle, ModelLoader

logger = logging.getLogger("recommendationModule")


class RecommendService:
    def __init__(
        self,
        model_path: Optional[str] = None,
        feature_spec_path: Optional[str] = None,
        device: Optional[str] = None,
        feature_name_map: Optional[Dict[str, str]] = None,
        batch_size: int = 256,
    ) -> None:
        self.batch_size = batch_size
        self.feature_name_map = feature_name_map or {}
        self.model: Optional[torch.nn.Module] = None
        self.feature_spec = None
        self.feature_names: list[str] = []
        self.device: Optional[torch.device] = None
        self.processor: Optional[FeatureProcessor] = None
        if model_path:
            self.load_model(model_path, feature_spec_path=feature_spec_path, device=device)

    def load_model(
        self, model_path: str, feature_spec_path: Optional[str] = None, device: Optional[str] = None
    ) -> None:
        loader = ModelLoader(feature_spec_path=feature_spec_path, device=device)
        bundle = loader.load(model_path)
        self._configure_from_bundle(bundle)

    def _configure_from_bundle(self, bundle: ModelBundle) -> None:
        self.model = bundle.model
        self.feature_spec = bundle.feature_spec
        self.feature_names = bundle.feature_names
        self.device = bundle.device
        self.processor = FeatureProcessor(
            bundle.feature_spec,
            feature_name_map=self.feature_name_map,
            feature_names=self.feature_names,
        )

    def predict(self, user_features: Any, item_features: Any) -> List[Any]:
        """Score user-item pairs for single or batched feature inputs."""
        rows, group_sizes = self._combine_features(user_features, item_features)
        scores = self._predict_rows(rows)
        return self._group_scores(scores, group_sizes)

    def rank_candidates(
        self,
        user_input: Dict[str, Any],
        candidate_items: List[Dict[str, Any]],
        top_k: int = 10,
        request_id: Optional[str] = None,
    ) -> Dict[str, Any]:
        """Rank candidate items for a user and return Top-K results."""
        if not self.model or not self.processor:
            raise RuntimeError("Model not loaded")
        request_id = request_id or str(uuid.uuid4())
        user_id = user_input.get("user_id")
        user_features = dict(user_input.get("user_features", {}))
        context = user_input.get("context", {})
        if isinstance(context, dict):
            user_features.update(context)
        if user_id is not None and "user_id" not in user_features:
            user_features["user_id"] = user_id
        items = []
        for item in candidate_items:
            merged_item = dict(item)
            if (
                self.feature_spec
                and "movie_id" in self.feature_spec.sparse_features
                and "item_id" in merged_item
                and "movie_id" not in merged_item
            ):
                merged_item["movie_id"] = merged_item["item_id"]
            items.append({**user_features, **merged_item})
        logger.info("ranking candidates", extra={"request_id": request_id, "user_id": user_id})
        scores = self._predict_rows(items)
        recommendations = [
            {"item_id": item.get("item_id"), "score": float(score)}
            for item, score in zip(candidate_items, scores)
        ]
        recommendations.sort(key=lambda entry: entry["score"], reverse=True)
        if top_k is not None:
            recommendations = recommendations[:top_k]
        return {"user_id": user_id, "recommendations": recommendations}

    def _combine_features(self, user_features: Any, item_features: Any) -> Tuple[List[Dict[str, Any]], List[int]]:
        if isinstance(user_features, dict):
            users = [user_features]
        else:
            users = list(user_features)
        if not isinstance(item_features, list):
            raise ValueError("item_features must be a list")
        rows: List[Dict[str, Any]] = []
        group_sizes: List[int] = []
        if item_features and isinstance(item_features[0], list):
            if len(users) != len(item_features):
                raise ValueError("Batch user size must match batch item list size")
            for user, items in zip(users, item_features):
                group_sizes.append(len(items))
                for item in items:
                    rows.append({**user, **item})
        else:
            if len(users) == 1:
                group_sizes.append(len(item_features))
                for item in item_features:
                    rows.append({**users[0], **item})
            elif len(users) == len(item_features):
                group_sizes = [1 for _ in users]
                for user, item in zip(users, item_features):
                    rows.append({**user, **item})
            else:
                raise ValueError("item_features must align with user_features")
        return rows, group_sizes

    def _predict_rows(self, rows: Iterable[Dict[str, Any]]) -> List[float]:
        if not self.model or not self.processor:
            raise RuntimeError("Model not loaded")
        model_input = self.processor.build_model_input(rows)
        if not model_input:
            return []
        if hasattr(self.model, "predict"):
            with torch.no_grad():
                scores = self.model.predict(model_input, batch_size=self.batch_size)
            return np.asarray(scores).reshape(-1).tolist()
        tensors = self._to_tensors(model_input)
        with torch.no_grad():
            output = self.model(tensors)
        if isinstance(output, tuple):
            output = output[0]
        return output.detach().cpu().numpy().reshape(-1).tolist()

    def _to_tensors(self, model_input: Dict[str, np.ndarray]) -> Dict[str, torch.Tensor]:
        if not self.feature_spec or not self.device:
            raise RuntimeError("Feature spec not loaded")
        tensors: Dict[str, torch.Tensor] = {}
        for name, values in model_input.items():
            if name in self.feature_spec.dense_features:
                dtype = torch.float32
            else:
                dtype = torch.long
            tensors[name] = torch.as_tensor(values, dtype=dtype, device=self.device)
        return tensors

    def _group_scores(self, scores: List[float], group_sizes: List[int]) -> List[Any]:
        if not group_sizes:
            return []
        if len(group_sizes) == 1:
            return scores
        grouped: List[List[float]] = []
        cursor = 0
        for size in group_sizes:
            grouped.append(scores[cursor : cursor + size])
            cursor += size
        return grouped

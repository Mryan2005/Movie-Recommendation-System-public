from __future__ import annotations

import json
import os
from dataclasses import dataclass
from typing import Any, Dict, Iterable, Optional

import numpy as np
import torch
from deepctr_torch.inputs import DenseFeat, SparseFeat, VarLenSparseFeat, get_feature_names
from deepctr_torch import models as deepctr_models


MODEL_REGISTRY: Dict[str, Any] = {
    "DeepFM": deepctr_models.DeepFM,
    "xDeepFM": deepctr_models.xDeepFM,
    "DIN": deepctr_models.DIN,
    "WDL": deepctr_models.WDL,
    "NFM": deepctr_models.NFM,
    "DCN": deepctr_models.DCN,
    "AutoInt": deepctr_models.AutoInt,
    "AFM": deepctr_models.AFM,
    "FM": deepctr_models.FM,
    "FNN": deepctr_models.FNN,
    "DeepCrossing": deepctr_models.DeepCrossing,
}


@dataclass(frozen=True)
class SparseFeatureSpec:
    name: str
    vocab_size: int
    vocab: list[Any]
    embedding_dim: Optional[int] = None

    def build_mapping(self) -> Dict[Any, int]:
        mapping: Dict[Any, int] = {"unknown": 0}
        for index, value in enumerate(self.vocab, start=1):
            mapping[value] = index
            mapping[str(value)] = index
        return mapping


@dataclass(frozen=True)
class SequenceFeatureSpec:
    name: str
    vocab_size: int
    max_len: int
    vocab: list[Any]
    embedding_dim: Optional[int] = None
    combiner: str = "mean"
    length_name: Optional[str] = None

    def build_mapping(self) -> Dict[Any, int]:
        mapping: Dict[Any, int] = {"unknown": 0}
        for index, value in enumerate(self.vocab, start=1):
            mapping[value] = index
            mapping[str(value)] = index
        return mapping


@dataclass(frozen=True)
class FeatureSpec:
    model: str
    embedding_dim: int
    sparse_features: Dict[str, SparseFeatureSpec]
    dense_features: list[str]
    sequence_features: Dict[str, SequenceFeatureSpec]
    feature_order: list[str]
    label: Optional[str]
    task: str
    model_params: Dict[str, Any]

    @classmethod
    def from_json(cls, path: str) -> "FeatureSpec":
        """Load feature specifications from a JSON file generated during training."""
        if not os.path.exists(path):
            raise FileNotFoundError(f"feature_spec.json not found: {path}")
        with open(path, "r", encoding="utf-8") as handle:
            payload = json.load(handle)
        sparse_features: Dict[str, SparseFeatureSpec] = {}
        for name, spec in payload.get("sparse_features", {}).items():
            sparse_features[name] = SparseFeatureSpec(
                name=name,
                vocab_size=int(spec["vocab_size"]),
                vocab=list(spec.get("vocab", [])),
                embedding_dim=spec.get("embedding_dim"),
            )
        sequence_features: Dict[str, SequenceFeatureSpec] = {}
        sequence_payload = payload.get("sequence_features", {})
        if isinstance(sequence_payload, list):
            for item in sequence_payload:
                name = item["name"]
                sequence_features[name] = SequenceFeatureSpec(
                    name=name,
                    vocab_size=int(item["vocab_size"]),
                    max_len=int(item["max_len"]),
                    vocab=list(item.get("vocab", [])),
                    embedding_dim=item.get("embedding_dim"),
                    combiner=item.get("combiner", "mean"),
                    length_name=item.get("length_name"),
                )
        else:
            for name, spec in sequence_payload.items():
                sequence_features[name] = SequenceFeatureSpec(
                    name=name,
                    vocab_size=int(spec["vocab_size"]),
                    max_len=int(spec["max_len"]),
                    vocab=list(spec.get("vocab", [])),
                    embedding_dim=spec.get("embedding_dim"),
                    combiner=spec.get("combiner", "mean"),
                    length_name=spec.get("length_name"),
                )
        return cls(
            model=payload.get("model", "DeepFM"),
            embedding_dim=int(payload.get("embedding_dim", 8)),
            sparse_features=sparse_features,
            dense_features=list(payload.get("dense_features", [])),
            sequence_features=sequence_features,
            feature_order=list(payload.get("feature_order", [])),
            label=payload.get("label"),
            task=payload.get("task", "regression"),
            model_params=dict(payload.get("model_params", {})),
        )


@dataclass(frozen=True)
class ModelBundle:
    model: torch.nn.Module
    feature_spec: FeatureSpec
    feature_names: list[str]
    device: torch.device


class FeatureProcessor:
    def __init__(
        self,
        feature_spec: FeatureSpec,
        feature_name_map: Optional[Dict[str, str]] = None,
        feature_names: Optional[list[str]] = None,
    ):
        self.feature_spec = feature_spec
        self.feature_name_map = feature_name_map or {}
        self.sparse_mappings = {
            name: spec.build_mapping() for name, spec in feature_spec.sparse_features.items()
        }
        self.sequence_mappings = {
            name: spec.build_mapping() for name, spec in feature_spec.sequence_features.items()
        }
        self.sequence_lengths = {
            name: spec.length_name
            for name, spec in feature_spec.sequence_features.items()
            if spec.length_name
        }
        self.feature_names = feature_names or feature_spec.feature_order

    def normalize_row(self, row: Dict[str, Any]) -> Dict[str, Any]:
        """Apply feature name mapping to a single input feature row."""
        normalized: Dict[str, Any] = {}
        for key, value in row.items():
            mapped = self.feature_name_map.get(key, key)
            normalized[mapped] = value
        return normalized

    def build_model_input(self, rows: Iterable[Dict[str, Any]]) -> Dict[str, np.ndarray]:
        """Convert structured feature rows into model-ready numpy inputs."""
        if not self.feature_names:
            raise ValueError("Feature order is empty; provide feature_names in FeatureSpec.")
        normalized_rows = [self.normalize_row(row) for row in rows]
        if not normalized_rows:
            return {}
        prepared_rows: list[Dict[str, Any]] = []
        for row in normalized_rows:
            prepared = dict(row)
            for name, spec in self.feature_spec.sequence_features.items():
                mapping = self.sequence_mappings[name]
                values = prepared.get(name, []) or []
                if not isinstance(values, list):
                    values = [values]
                encoded = [int(mapping.get(val, 0)) for val in values][: spec.max_len]
                padded = encoded + [0] * (spec.max_len - len(encoded))
                prepared[name] = padded
                if spec.length_name and spec.length_name not in prepared:
                    prepared[spec.length_name] = len(encoded)
            prepared_rows.append(prepared)
        outputs: Dict[str, list[Any]] = {name: [] for name in self.feature_names}
        for row in prepared_rows:
            for name in self.feature_names:
                if name in self.feature_spec.sparse_features:
                    mapping = self.sparse_mappings[name]
                    value = row.get(name, "unknown")
                    outputs[name].append(int(mapping.get(value, 0)))
                elif name in self.feature_spec.dense_features:
                    value = row.get(name, 0.0)
                    outputs[name].append(float(value))
                elif name in self.feature_spec.sequence_features:
                    outputs[name].append(row.get(name, []))
                elif name in self.sequence_lengths.values():
                    outputs[name].append(int(row.get(name, 0)))
                else:
                    outputs[name].append(row.get(name, 0))
        return {name: np.asarray(values) for name, values in outputs.items()}


class ModelLoader:
    def __init__(self, feature_spec_path: Optional[str] = None, device: Optional[str] = None):
        self.feature_spec_path = feature_spec_path
        self.device = torch.device(device) if device else self._auto_device()

    def load(self, model_path: str) -> ModelBundle:
        if not os.path.exists(model_path):
            raise FileNotFoundError(f"Model file not found: {model_path}")
        artifact = torch.load(model_path, map_location=self.device)
        feature_spec = self._load_feature_spec(model_path)
        if isinstance(artifact, torch.nn.Module):
            model = artifact
            feature_names = feature_spec.feature_order
        elif isinstance(artifact, dict):
            state_dict = artifact.get("state_dict") or artifact.get("model_state_dict") or artifact
            model, feature_names = build_model_from_spec(feature_spec, self.device)
            model.load_state_dict(state_dict)
        else:
            raise ValueError("Unsupported model artifact format")
        model.to(self.device)
        model.eval()
        return ModelBundle(model=model, feature_spec=feature_spec, feature_names=feature_names, device=self.device)

    def _load_feature_spec(self, model_path: str) -> FeatureSpec:
        if self.feature_spec_path:
            return FeatureSpec.from_json(self.feature_spec_path)
        default_path = os.path.join(os.path.dirname(model_path), "feature_spec.json")
        return FeatureSpec.from_json(default_path)

    @staticmethod
    def _auto_device() -> torch.device:
        return torch.device("cuda" if torch.cuda.is_available() else "cpu")


def build_model_from_spec(feature_spec: FeatureSpec, device: torch.device) -> tuple[torch.nn.Module, list[str]]:
    """Construct a DeepCTR-Torch model instance from the feature specification."""
    if feature_spec.model not in MODEL_REGISTRY:
        raise ValueError(f"Unsupported model type: {feature_spec.model}")
    linear_columns: list[Any] = []
    dnn_columns: list[Any] = []
    for spec in feature_spec.sparse_features.values():
        embedding_dim = spec.embedding_dim or feature_spec.embedding_dim
        sparse_feat = SparseFeat(spec.name, vocabulary_size=spec.vocab_size, embedding_dim=embedding_dim)
        linear_columns.append(sparse_feat)
        dnn_columns.append(sparse_feat)
    for name in feature_spec.dense_features:
        dense_feat = DenseFeat(name, 1)
        linear_columns.append(dense_feat)
        dnn_columns.append(dense_feat)
    for spec in feature_spec.sequence_features.values():
        embedding_dim = spec.embedding_dim or feature_spec.embedding_dim
        seq_sparse = SparseFeat(spec.name, vocabulary_size=spec.vocab_size, embedding_dim=embedding_dim)
        varlen_feat = VarLenSparseFeat(
            seq_sparse,
            maxlen=spec.max_len,
            combiner=spec.combiner,
            length_name=spec.length_name,
        )
        dnn_columns.append(varlen_feat)
    feature_names = feature_spec.feature_order
    if not feature_names:
        feature_names = get_feature_names(linear_columns + dnn_columns)
    model_params = dict(feature_spec.model_params)
    model_params.setdefault("task", feature_spec.task)
    model_params.setdefault("device", device.type)
    model_class = MODEL_REGISTRY[feature_spec.model]
    model = model_class(linear_columns, dnn_columns, **model_params)
    return model, feature_names

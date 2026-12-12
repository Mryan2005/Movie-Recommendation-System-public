"""Shared JSON feature contract for DeepCTR training, validation and inference."""

from __future__ import annotations

import json
import math
import re
from collections.abc import Iterable, Mapping
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import numpy as np


def _missing(value: Any) -> bool:
    return value is None or (isinstance(value, (float, np.floating)) and not math.isfinite(value))


def normalize_sparse(name: str, value: Any, *, legacy: bool = False) -> str:
    """Keep v1's .0 suffix rule, restricting it to numeric ID columns for v2."""
    if _missing(value):
        return "unknown"
    key = str(value).strip()
    if key.endswith(".0") and (legacy or (name.endswith("_id") and re.fullmatch(r"[+-]?[0-9]+\.0", key))):
        key = key[:-2]
    return key or "unknown"


def build_vocab_mapping(vocab: Iterable[Any]) -> dict[str, int]:
    """Preserve legacy embedding offsets even when a vocabulary contains blanks."""
    mapping = {"unknown": 0}
    for index, value in enumerate(vocab, start=1):
        if value not in (None, "", "unknown"):
            mapping[str(value)] = index
    return mapping


@dataclass(frozen=True)
class SparseFeatureSpec:
    name: str
    vocab_size: int
    vocab: list[Any]
    embedding_dim: int | None = None

    def build_mapping(self) -> dict[str, int]:
        return build_vocab_mapping(self.vocab)


@dataclass(frozen=True)
class SequenceFeatureSpec:
    name: str
    vocab_size: int
    max_len: int
    vocab: list[Any]
    embedding_dim: int | None = None
    combiner: str = "mean"
    length_name: str | None = None

    def build_mapping(self) -> dict[str, int]:
        return build_vocab_mapping(self.vocab)


def _vocab_options(name: str, data: dict, strict: bool) -> dict:
    if not isinstance(data, dict):
        raise ValueError(f"{name}: invalid vocabulary specification")
    vocab = data.get("vocab", [])
    if not isinstance(vocab, list) or any(type(v) not in (str, int, float) for v in vocab):
        raise ValueError(f"{name}: vocab must be an array")
    size = data.get("vocab_size", len(vocab) + 1)
    if type(size) is not int or size <= len(vocab) or (strict and size != len(vocab) + 1):
        raise ValueError(f"{name}: inconsistent vocab_size")
    vocab = [normalize_sparse(name, token) if strict else str(token) for token in vocab]
    if len(set(vocab)) != len(vocab) or (strict and "unknown" in vocab):
        raise ValueError(f"{name}: duplicate or reserved vocabulary key")
    return dict(name=name, vocab_size=size, vocab=vocab, embedding_dim=data.get("embedding_dim"))


def _sequences(data: dict | list, strict: bool) -> dict[str, SequenceFeatureSpec]:
    if not isinstance(data, (dict, list)):
        raise ValueError("Invalid sequence_features")
    entries = ((item["name"], item) for item in data) if isinstance(data, list) else data.items()
    result = {}
    for name, item in entries:
        max_len = int(item["max_len"])
        if max_len < 1 or name in result:
            raise ValueError(f"{name}: duplicate sequence or invalid max_len")
        result[name] = SequenceFeatureSpec(
            **_vocab_options(name, item, strict),
            max_len=max_len,
            combiner=item.get("combiner", "mean"),
            length_name=item.get("length_name"),
        )
    return result


def _number(name: str, value: Any) -> float:
    if type(value) not in (int, float) or not math.isfinite(value):
        raise ValueError(f"{name}: expected a finite number")
    return float(value)


def _scalers(payload: dict, dense: list | dict, strict: bool) -> dict[str, dict[str, float]]:
    """Read v2 ranges and both legacy layouts, retaining unscaled legacy columns."""
    source = payload.get("scaler")
    if not strict:
        if isinstance(dense, dict):
            source = dense
        elif source is None:
            source = payload.get("scaler_params", {})
    if not isinstance(source, dict):
        raise ValueError("Invalid scaler")
    result = {}
    for name in dense:
        params = source.get(name, {})
        if not strict and isinstance(params, list) and len(params) >= 2:
            params = dict(zip(("min", "scale"), params, strict=False))
        if not isinstance(params, dict) or (strict and not {"min", "scale"} <= params.keys()):
            raise ValueError(f"{name}: missing scaler min or scale")
        minimum = _number(name, params.get("min", 0))
        scale = _number(name, params.get("scale", 1))
        if not strict and scale == 0:
            scale = 1.0
        if scale <= 0:
            raise ValueError(f"{name}: invalid scaler min or scale")
        result[name] = {"min": minimum, "scale": scale}
    return result


def _defaults(payload: dict, sparse: dict, dense: list | dict, strict: bool) -> dict:
    values = payload.get("defaults", {})
    if not isinstance(values, dict):
        raise ValueError("Invalid defaults")
    defaults = dict(values)
    for name in [*sparse, *dense]:
        if strict and defaults.get(name) is None:
            raise ValueError(f"{name}: missing defaults entry")
        if name in dense:
            defaults[name] = _number(name, defaults.get(name, 0))
        elif type(defaults.get(name, "unknown")) not in (str, int, float):
            raise ValueError(f"{name}: invalid sparse default")
    return defaults


def _feature_order(
    order: list[str] | None,
    names: list[str],
    sequences: dict[str, SequenceFeatureSpec],
    strict: bool,
) -> list[str]:
    if (
        not names
        or any(not isinstance(name, str) or not name.strip() for name in names)
        or len(names) != len(set(names))
    ):
        raise ValueError("Feature names must be nonempty and unique")
    for seq in sequences.values():
        if seq.length_name and seq.length_name not in names:
            names.insert(names.index(seq.name) + 1, seq.length_name)
    if not order and not strict:
        return names
    if (
        not isinstance(order, list)
        or len(order) != len(names)
        or any(not isinstance(name, str) for name in order)
        or set(order) != set(names)
    ):
        raise ValueError("feature_order must include each feature exactly once")
    return list(order)


def _unique_keys(pairs: list[tuple[str, Any]]) -> dict:
    result = dict(pairs)
    if len(result) != len(pairs):
        raise ValueError("Duplicate key in feature spec")
    return result


def read_manifest(path: str | Path) -> dict:
    """Reject duplicate keys before either the offline or serving path uses a spec."""
    with Path(path).open(encoding="utf-8") as handle:
        return json.load(handle, object_pairs_hook=_unique_keys)


@dataclass(frozen=True)
class FeatureSpec:
    model: str
    embedding_dim: int
    sparse_features: dict[str, SparseFeatureSpec]
    dense_features: list[str]
    sequence_features: dict[str, SequenceFeatureSpec]
    feature_order: list[str]
    label: str | None
    task: str
    model_params: dict[str, Any]
    schema_version: int = 1
    scaler: dict[str, dict[str, float]] = field(default_factory=dict)
    defaults: dict[str, Any] = field(default_factory=dict)
    model_sha256: str | None = None
    weights_sha256: str | None = None

    @classmethod
    def from_json(cls, path: str | Path) -> FeatureSpec:
        """Load the feature contract written alongside the model."""
        return cls.from_dict(read_manifest(path))

    @classmethod
    def from_dict(cls, payload: dict) -> FeatureSpec:
        """Validate columns and metadata before creating a model or encoding data."""
        if not isinstance(payload, dict):
            raise ValueError("Feature spec must be an object")
        version = payload.get("schema_version", 1)
        if type(version) is not int or version not in (1, 2):
            raise ValueError(f"Unsupported schema_version: {version}")
        strict = version == 2
        for field_name in ("model_sha256", "weights_sha256"):
            if field_name not in payload:
                continue
            digest = payload[field_name]
            if not isinstance(digest, str) or not re.fullmatch("[0-9a-fA-F]{64}", digest):
                raise ValueError(f"Invalid {field_name}")
        if not isinstance(payload.get("sparse_features", {}), dict):
            raise ValueError("Invalid sparse_features")
        sparse = {
            name: SparseFeatureSpec(**_vocab_options(name, item, strict))
            for name, item in payload.get("sparse_features", {}).items()
        }
        dense = payload.get("dense_features", [])
        if not isinstance(dense, list) and (strict or not isinstance(dense, dict)):
            raise ValueError("Invalid dense_features")
        sequences = _sequences(payload.get("sequence_features", {}), strict)
        order = _feature_order(payload.get("feature_order"), [*sparse, *dense, *sequences], sequences, strict)

        return cls(
            model=payload.get("model", "DeepFM"),
            embedding_dim=int(payload.get("embedding_dim", 8)),
            sparse_features=sparse,
            dense_features=list(dense),
            sequence_features=sequences,
            feature_order=order,
            label=payload.get("label"),
            task=payload.get("task", "regression"),
            model_params=dict(payload.get("model_params", {})),
            schema_version=version,
            scaler=_scalers(payload, dense, strict),
            defaults=_defaults(payload, sparse, dense, strict),
            model_sha256=payload.get("model_sha256"),
            weights_sha256=payload.get("weights_sha256"),
        )


class FeatureProcessor:
    """Encode raw rows once, in the order shared by DeepCTR and TorchScript."""

    def __init__(
        self,
        feature_spec: FeatureSpec,
        feature_name_map: dict[str, str] | None = None,
        feature_names: list[str] | None = None,
    ):
        self.feature_spec = feature_spec
        self.feature_name_map = feature_name_map or {}
        self.feature_names = feature_names or feature_spec.feature_order
        if not self.feature_names or self.feature_names != feature_spec.feature_order:
            raise ValueError("feature_names must match feature_order")
        self.sparse_mappings = {
            name: spec.build_mapping() for name, spec in feature_spec.sparse_features.items()
        }
        self.sequence_mappings = {
            name: spec.build_mapping() for name, spec in feature_spec.sequence_features.items()
        }

    def normalize_row(self, row: Mapping[str, Any]) -> dict[str, Any]:
        return {self.feature_name_map.get(key, key): value for key, value in row.items()}

    def _encode_row(self, row: Mapping[str, Any]) -> dict[str, Any]:
        spec = self.feature_spec
        values = self.normalize_row(row)
        for name, mapping in self.sparse_mappings.items():
            raw = values.get(name)
            key = normalize_sparse(
                name,
                spec.defaults.get(name) if _missing(raw) else raw,
                legacy=spec.schema_version == 1,
            )
            values[name] = mapping.get(key, 0)
        for name in spec.dense_features:
            default = spec.defaults.get(name, 0.0)
            try:
                raw = float(values.get(name, default))
            except (TypeError, ValueError, OverflowError):
                raw = default
            if not math.isfinite(raw):
                raw = default
            scaler = spec.scaler.get(name)
            values[name] = (raw - scaler["min"]) / scaler["scale"] if scaler else raw
        for name, seq in spec.sequence_features.items():
            raw = values.get(name)
            items = [] if _missing(raw) else raw
            if not isinstance(items, (list, tuple, np.ndarray)):
                items = [items]
            lookup = self.sequence_mappings[name]
            ids = [lookup.get(normalize_sparse(name, v), 0) for v in items[: seq.max_len]]
            values[name] = ids + [0] * (seq.max_len - len(ids))
            if seq.length_name:
                length = values.get(seq.length_name)
                values[seq.length_name] = (
                    len(ids) if length is None else min(seq.max_len, max(0, int(length)))
                )
        return values

    def build_model_input(self, rows: Iterable[Mapping[str, Any]]) -> dict[str, np.ndarray]:
        """Return ordered float32 columns, preserving the prior DeepCTR dict interface."""
        columns = {name: [] for name in self.feature_names}
        for row in rows:
            encoded = self._encode_row(row)
            for name, column in columns.items():
                column.append(encoded[name])
        result = {}
        for name, column in columns.items():
            if not column:
                return {}
            with np.errstate(over="ignore"):
                values = np.asarray(column, dtype=np.float32)
            if not np.isfinite(values).all():
                raise ValueError(f"{name}: non-finite float32 input")
            result[name] = values
        return result

    def build_matrix(self, rows: Iterable[Mapping[str, Any]]) -> np.ndarray:
        """Return a contiguous (batch, width) matrix, expanding sequence columns."""
        columns = self.build_model_input(rows)
        if columns:
            return np.column_stack(tuple(columns.values()))
        width = len(self.feature_names) + sum(
            seq.max_len - 1 for seq in self.feature_spec.sequence_features.values()
        )
        return np.empty((0, width), dtype=np.float32)

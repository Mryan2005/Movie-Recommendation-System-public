"""CPU regression tests for both CLI paths, including a real DeepFM round trip."""

import json

import numpy as np
import pandas as pd
import pytest
import torch

import export_and_train
import export_torchscript
import test_model as evaluator
import train as csv_cli
from recommender.artifacts import (
    SPEC_NAME,
    TRACE_NAME,
    WEIGHTS_NAME,
    load_bundle,
    read_spec,
)
from recommender.features import DEFAULTS, Columns, encode, fit_spec
from recommender.metrics import compute_metrics, compute_topk_metrics, evaluate
from recommender.pipeline import TrainingOptions, fit, predict


@pytest.fixture
def rows():
    return pd.DataFrame(
        {
            "user_id": [1, 1, 3, 3, 4, 4],
            "movie_id": [10, 11, 10, 12, 12, 11],
            "runtime": [60, 90, 60, 120, 120, 90],
            "rating": [4.0, 1.0, 3.0, 2.0, 4.0, 5.0],
        }
    )


def test_training_partition_owns_vocab_and_ranges(rows):
    columns = Columns(("user_id", "movie_id"), ("runtime",), "rating")
    spec = fit_spec(rows.iloc[:2], columns, embedding_dim=2, model_params={})
    assert spec["scaler"]["runtime"] == {"min": 60.0, "scale": 30.0}
    assert spec["sparse_features"]["user_id"]["vocab"] == ["1"]
    encoded = encode(rows, spec)
    assert encoded.dtype == np.float32
    np.testing.assert_array_equal(encoded[3], [0, 0, 2])
    assert rows.at[3, "user_id"] == 3


def test_constant_columns_nulls_and_literal_unknown():
    train = pd.DataFrame(
        {
            "movie_id": ["1.0", " ", None, "unknown", "1"],
            "runtime": [None, 90, "?", np.inf, 90],
            "rating": [5] * 5,
        }
    )
    spec = fit_spec(train, Columns(("movie_id",), ("runtime",), "rating"), embedding_dim=2, model_params={})
    assert spec["scaler"]["runtime"] == {"min": 90, "scale": 1}
    np.testing.assert_array_equal(encode(train, spec), [[1, 0], [0, 0], [0, 0], [0, 0], [1, 0]])


def test_metrics_use_original_users_and_ignore_neutral_fillers():
    frame = pd.DataFrame(
        {
            "user_id": [10, 10, 20, 20, 30],
            "label": [5, 2, 3, 4, 3],
            "is_unrated": [0, 0, 0, 0, 1],
        }
    )
    metrics = evaluate(frame, [4, 1, 5, 2, 100], "label", 1)
    assert metrics["MAE"] == 1.5
    assert metrics["RMSE"] == pytest.approx(np.sqrt(2.5))
    for name in ("Precision", "Recall", "HitRate", "NDCG"):
        assert metrics[name + "@1"] == 0.5
    assert compute_topk_metrics(frame, [1] * 5, 2)["NDCG@2"] == pytest.approx((1 + 1 / np.log2(3)) / 3)


@pytest.mark.parametrize(
    "invalid",
    [
        lambda: Columns((), ()),
        lambda: Columns(("rating",), (), "rating"),
        lambda: Columns(("movie_id",), ("movie_id",)),
        lambda: TrainingOptions(epochs=0),
        lambda: TrainingOptions(learning_rate=float("inf")),
        lambda: compute_metrics([1, 2], [1]),
        lambda: compute_metrics([1], [np.nan]),
        lambda: compute_metrics([], []),
    ],
)
def test_bad_inputs_stop_before_training_or_reporting(invalid):
    with pytest.raises(ValueError):
        invalid()


def test_training_is_reproducible_and_learning_rate_is_used(rows):
    columns = Columns(("user_id", "movie_id"), ("runtime",), "rating")

    def checkpoint(lr):
        opts = TrainingOptions(epochs=2, batch_size=3, cpu=True, learning_rate=lr)
        state, spec, _ = fit(rows, None, columns, opts)
        assert spec["training"]["best_epoch"] == 2
        return state

    first, second, changed = checkpoint(0.001), checkpoint(0.001), checkpoint(0.01)
    assert all(torch.equal(first[k], second[k]) for k in first)
    assert any(not torch.equal(first[k], changed[k]) for k in first)


def test_csv_train_export_evaluate_and_reject_stale_data(tmp_path, rows):
    train_file = tmp_path / "train.csv"
    valid_file = tmp_path / "valid.csv"
    rows.iloc[:4].to_csv(train_file, index=False)
    rows.iloc[4:].to_csv(valid_file, index=False)
    csv_cli.main(
        [
            "--train_csv",
            str(train_file),
            "--valid_csv",
            str(valid_file),
            "--output_dir",
            str(tmp_path),
            "--dense_features",
            "runtime",
            "--batch_size",
            "2",
            "--learning_rate",
            "0.002",
            "--epochs",
            "2",
            "--cpu",
        ]
    )
    model = tmp_path / "model.pth"
    export_torchscript.main(["--model", str(model)])
    spec = read_spec(tmp_path / SPEC_NAME)
    assert spec["scaler"]["runtime"] == {"min": 0, "scale": 1}
    assert spec["training"]["validation_rows"] == 2
    assert spec["model_sha256"] and spec["weights_sha256"]
    params = ["--valid-csv", str(valid_file), "--topk", "1"]
    metrics = evaluator.main(["--model", str(model), *params])
    trace = tmp_path / TRACE_NAME
    assert evaluator.main(["--model", str(trace), *params]) == pytest.approx(metrics)
    rows.iloc[:2].to_csv(valid_file, index=False)
    with pytest.raises(ValueError, match="验证数据已变化"):
        evaluator.main(["--model", str(model), *params])
    with trace.open("ab") as file:
        file.write(b"bad")
    with pytest.raises(ValueError, match="SHA-256"):
        load_bundle(trace, spec)


def test_database_cli_trains_all_features_without_persisting_credentials(tmp_path, rows, monkeypatch):
    frame = rows.rename(columns={"rating": "label"})
    frame = frame.assign(**{key: value for key, value in DEFAULTS.items() if key not in frame})
    monkeypatch.setattr(
        export_and_train, "database_splits", lambda args, split: (frame.iloc[:4], frame.iloc[4:])
    )
    export_and_train.main(
        [
            "--epochs",
            "1",
            "--output-dir",
            str(tmp_path),
            "--cpu",
            "--seed",
            "12",
            "--db-user",
            "example-only",
            "--unrated-per-user",
            "5",
        ]
    )
    spec = read_spec(tmp_path / SPEC_NAME)
    assert "example-only" not in json.dumps(spec)
    assert spec["training"]["source"]["split"]["unrated_per_user"] == 5
    assert len(spec["feature_order"]) == 24
    weights = tmp_path / WEIGHTS_NAME
    before = load_bundle(weights, spec)
    export_torchscript.main(["--model", str(weights)])
    after = load_bundle(tmp_path / TRACE_NAME, read_spec(tmp_path / SPEC_NAME))
    batch = encode(frame, spec)
    np.testing.assert_allclose(
        predict(before.model, batch, before.device),
        predict(after.model, batch, after.device),
        atol=1e-6,
    )


def test_explicit_legacy_training_spec_retains_minmax_and_vocab(tmp_path):
    import pickle

    from sklearn.preprocessing import MinMaxScaler

    from recommender.runtime import FeatureProcessor, FeatureSpec

    path = tmp_path / "feature_spec.pkl"
    scaler = MinMaxScaler().fit([[60, 3], [120, 3]])
    with path.open("wb") as handle:
        pickle.dump(
            {
                "sparse_cols": ["movie_id"],
                "dense_cols": ["runtime", "avg"],
                "mappings": {"movie_id": {"vocab": ["", "13"], "vocab_size": 3}},
                "scaler": scaler,
            },
            handle,
        )
    spec = FeatureSpec.from_dict(read_spec(path))
    expected = FeatureProcessor(spec).build_matrix([{"movie_id": 13, "runtime": 90, "avg": 3}])
    np.testing.assert_allclose(expected, [[2, 0.5, 0]])


def test_best_epoch_is_retained_and_patience_stops_stale_epochs(rows, monkeypatch):
    columns = Columns(("user_id", "movie_id"), (), "rating")
    metrics = iter([1.0, 0.5, 0.7, 0.8])
    monkeypatch.setattr("recommender.pipeline.compute_metrics", lambda *_: {"RMSE": next(metrics)})
    settings = TrainingOptions(epochs=8, patience=2, cpu=True)
    weights, spec, _ = fit(rows, rows, columns, settings)
    assert spec["training"]["best_epoch"] == 2
    assert spec["training"]["epochs_run"] == 4
    reference, _, _ = fit(rows, None, columns, TrainingOptions(epochs=2, cpu=True))
    assert all(torch.equal(reference[key], weights[key]) for key in weights)

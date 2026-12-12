"""Use only synthetic examples and temporary artifacts to verify Python inference."""

import hashlib
import json
import pickle
import subprocess
import sys

import numpy as np
import pandas as pd
import pytest
import torch

from recommender.features import encode
from recommender.runtime import (
    RESOURCES,
    FeatureProcessor,
    FeatureSpec,
    ModelLoader,
    RecommendService,
    build_model_from_spec,
    recommend,
)


@pytest.fixture
def manifest():
    # Deliberately use a different JSON object order from the tensor order.
    return {
        "schema_version": 2,
        "sparse_features": {
            "title": {"vocab": ["film.0"]},
            "movie_id": {"vocab": ["7", "8"], "vocab_size": 3},
            "user_sentiment": {"vocab": ["positive", "neutral"]},
        },
        "dense_features": ["runtime"],
        "feature_order": ["movie_id", "runtime", "user_sentiment", "title"],
        "defaults": {
            "movie_id": "unknown",
            "title": "unknown",
            "user_sentiment": "neutral",
            "runtime": 90,
        },
        "scaler": {"runtime": {"min": 60, "scale": 60}},
        "embedding_dim": 2,
        "model_params": {"dnn_hidden_units": [4, 2], "dnn_dropout": 0.25},
    }


def test_order_types_and_training_parity(manifest):
    rows = [
        {"movie_id": " 7.0 ", "runtime": " 120 ", "title": "film.0", "user_sentiment": None},
        {"movie_id": 8.0, "runtime": 0, "title": "film", "user_sentiment": "positive"},
        {"movie_id": 9, "runtime": np.inf, "title": "unknown", "user_sentiment": ""},
        {},
    ]
    processor = FeatureProcessor(FeatureSpec.from_dict(manifest))
    columns = processor.build_model_input(iter(rows))
    assert list(columns) == manifest["feature_order"]
    assert all(column.dtype == np.float32 for column in columns.values())
    matrix = processor.build_matrix(rows)
    np.testing.assert_array_equal(
        matrix,
        [
            [1, 1, 2, 1],
            [2, -1, 1, 0],
            [0, 0.5, 0, 0],
            [0, 0.5, 2, 0],
        ],
    )
    np.testing.assert_array_equal(matrix, encode(pd.DataFrame(rows), manifest))
    assert processor.build_matrix([]).shape == (0, 4)
    with pytest.raises(ValueError, match="non-finite"):
        processor.build_matrix([{"runtime": 1e100}])


def test_legacy_blank_offsets_ranges_aliases_and_sequence_lengths():
    spec = FeatureSpec.from_dict(
        {
            "sparse_features": {"genre": {"vocab": ["", "8", "unknown", "drama"]}},
            "dense_features": {"score": [1, 0], "votes": {}},
            "sequence_features": [
                {"name": "history", "vocab": ["a", "b"], "max_len": 2, "length_name": "size"},
            ],
        }
    )
    processor = FeatureProcessor(spec, feature_name_map={"raw": "genre"})
    assert spec.feature_order == ["genre", "score", "votes", "history", "size"]
    np.testing.assert_array_equal(
        processor.build_matrix(
            [
                {"raw": " 8.0 ", "score": 4, "votes": 5, "history": ["b", "a", "b"]},
                {"raw": "drama", "history": "unknown"},
                {"raw": ""},
            ]
        ),
        [[2, 3, 5, 2, 1, 2], [4, -1, 0, 0, 0, 1], [0, -1, 0, 0, 0, 0]],
    )


@pytest.mark.parametrize(
    ("change", "message"),
    [
        ({"schema_version": 3}, "schema_version"),
        ({"scaler": {}}, "scaler"),
        ({"scaler": {"runtime": {"min": 0, "scale": 0}}}, "scaler"),
        ({"defaults": {}}, "defaults"),
        ({"feature_order": ["title", "title", "movie_id", "runtime"]}, "feature_order"),
        ({"model_sha256": "invalid"}, "model_sha256"),
    ],
)
def test_reject_invalid_specs(manifest, change, message):
    with pytest.raises(ValueError, match=message):
        FeatureSpec.from_dict({**manifest, **change})


@pytest.mark.parametrize("vocab", [["7.0", "7"], ["unknown", "7"], ["", "7"], ["7"]])
def test_reject_ambiguous_or_inconsistent_embeddings(manifest, vocab):
    manifest["sparse_features"]["movie_id"] = {"vocab": vocab, "vocab_size": 3}
    with pytest.raises(ValueError, match="movie_id"):
        FeatureSpec.from_dict(manifest)


def test_duplicate_spec_keys_are_not_silently_replaced(tmp_path):
    spec = tmp_path / "spec.json"
    spec.write_text('{"dense_features":["a"], "dense_features":["b"]}', encoding="utf-8")
    with pytest.raises(ValueError, match="Duplicate"):
        FeatureSpec.from_json(spec)


def test_deepfm_state_and_trace_agree_in_eval_mode(tmp_path, manifest):
    spec = FeatureSpec.from_dict(manifest)
    model, names = build_model_from_spec(spec, "cpu")
    assert names == spec.feature_order
    rows = [{"movie_id": 8}, {"runtime": "invalid"}, {"title": "film.0"}]
    matrix = torch.from_numpy(FeatureProcessor(spec).build_matrix(rows))
    model.eval()
    expected = model(matrix).detach().flatten().numpy()
    weights, script = tmp_path / "model.pth", tmp_path / "model.pt"
    torch.save({"model_state_dict": model.state_dict()}, weights)
    torch.jit.trace(model, matrix[:1]).save(str(script))
    manifest["weights_sha256"] = hashlib.sha256(weights.read_bytes()).hexdigest()
    manifest["model_sha256"] = hashlib.sha256(script.read_bytes()).hexdigest()
    (tmp_path / "feature_spec.json").write_text(json.dumps(manifest), encoding="utf-8")

    for path in (weights, script):
        service = RecommendService(path, device="cpu", batch_size=2)
        assert not service.model.training
        np.testing.assert_allclose(service.predict_rows(rows), expected, atol=1e-6)
        path.write_bytes(b"invalid archive")
        with pytest.raises(ValueError, match="SHA-256"):
            ModelLoader(device="cpu").load(path)


def test_never_unpickle_whole_models(tmp_path, manifest):
    weights = tmp_path / "legacy.pth"
    torch.save(torch.nn.Linear(1, 1), weights)
    with pytest.raises(pickle.UnpicklingError):
        ModelLoader(device="cpu").load_with_spec(weights, FeatureSpec.from_dict(manifest))


def test_reject_invalid_model_outputs(tmp_path, manifest):
    path = tmp_path / "model.pt"
    spec = tmp_path / "feature_spec.json"
    spec.write_text(json.dumps(manifest), encoding="utf-8")
    torch.jit.script(torch.nn.Linear(4, 2)).save(str(path))
    with pytest.raises(ValueError, match="one score"):
        RecommendService(path, device="cpu").predict_rows([{}])
    model = torch.nn.Linear(4, 1)
    torch.nn.init.constant_(model.bias, float("nan"))
    torch.jit.script(model).save(str(path))
    with pytest.raises(ValueError, match="non-finite scores"):
        RecommendService(path, device="cpu").predict_rows([{}])


def test_rank_group_and_cli(tmp_path, manifest):
    # The first column is the encoded movie ID, so the expected order is known.
    model = torch.nn.Linear(4, 1, bias=False)
    with torch.no_grad():
        model.weight.copy_(torch.tensor([[1.0, 1.0, 0.0, 0.0]]))
    script = tmp_path / "model.pt"
    torch.jit.script(model).save(str(script))
    spec = tmp_path / "feature_spec.json"
    spec.write_text(json.dumps(manifest), encoding="utf-8")
    service = RecommendService(script, device="cpu", batch_size=1)
    scores = service.predict([{}, {}], [[{"movie_id": 7}, {"movie_id": 8}], []])
    assert scores == [[1.5, 2.5], []]
    result = recommend(
        {
            "user_id": 1,
            "context": {"runtime": 120},
            "top_k": 1,
            "candidate_items": [{"item_id": 7}, {"item_id": 8}],
        },
        service,
    )
    assert result["recommendations"] == [{"item_id": 8, "score": 3.0}]

    response = subprocess.run(
        [
            sys.executable,
            str(RESOURCES / "deepctr_infer.py"),
            "--model_path",
            str(script),
            "--feature_spec",
            str(spec),
        ],
        input=json.dumps({"features": {"movie_id": "8.0"}}),
        text=True,
        capture_output=True,
        check=True,
        timeout=60,
    )
    assert json.loads(response.stdout) == {"score": 2.5}


def test_missing_export_and_invalid_topk_stop_before_prediction(tmp_path, manifest):
    current = FeatureSpec.from_dict({**manifest, "weights_sha256": "a" * 64})
    with pytest.raises(ValueError, match="model_sha256"):
        ModelLoader(device="cpu").load_with_spec(tmp_path / "old.pt", current)
    with pytest.raises(ValueError, match="top_k"):
        RecommendService().rank_candidates({"user_id": 1}, [], top_k=-1)

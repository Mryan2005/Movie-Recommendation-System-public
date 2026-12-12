"""Use the deployed Python model factory for training and serving alike."""

import sys
from pathlib import Path

RESOURCES = Path(__file__).resolve().parents[2] / "JavaBackend/RecommendationModule/src/main/resources/python"
if str(RESOURCES) not in sys.path:
    sys.path.insert(0, str(RESOURCES))

from recommendationModule import RecommendService, recommend  # noqa: E402
from recommendationModule.features import read_manifest  # noqa: E402
from recommendationModule.model_loader import (  # noqa: E402
    FeatureProcessor,
    FeatureSpec,
    ModelLoader,
    build_model_from_spec,
    file_digest,
    score_batch,
)

__all__ = [
    "FeatureProcessor",
    "FeatureSpec",
    "ModelLoader",
    "RecommendService",
    "recommend",
    "build_model_from_spec",
    "file_digest",
    "read_manifest",
    "score_batch",
]

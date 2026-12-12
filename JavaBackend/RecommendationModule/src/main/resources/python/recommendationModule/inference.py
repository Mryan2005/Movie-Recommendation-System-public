"""JSON request boundary for recommendation ranking."""

from typing import Any

from .service import RecommendService


def validate_payload(payload: dict[str, Any]) -> None:
    """Check request structure before starting inference."""
    if "user_id" not in payload:
        raise ValueError("payload missing user_id")
    if "candidate_items" not in payload:
        raise ValueError("payload missing candidate_items")
    candidates = payload["candidate_items"]
    if not isinstance(candidates, list) or not all(isinstance(row, dict) for row in candidates):
        raise ValueError("candidate_items must be a list of objects")


def recommend(payload: dict[str, Any], service: RecommendService, top_k: int | None = None) -> dict[str, Any]:
    """Rank a request using the supplied service, optionally overriding its top-k."""
    validate_payload(payload)
    return service.rank_candidates(
        user_input=payload,
        candidate_items=payload["candidate_items"],
        top_k=payload.get("top_k", 10) if top_k is None else top_k,
        request_id=payload.get("request_id"),
    )

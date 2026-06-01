from __future__ import annotations

import uuid
from typing import Any, Dict, List, Optional

from .service import RecommendService


def validate_payload(payload: Dict[str, Any]) -> None:
    if "user_id" not in payload:
        raise ValueError("payload missing user_id")
    if "candidate_items" not in payload:
        raise ValueError("payload missing candidate_items")
    if not isinstance(payload["candidate_items"], list):
        raise ValueError("candidate_items must be a list")


def recommend(
    payload: Dict[str, Any],
    service: RecommendService,
    top_k: Optional[int] = None,
) -> Dict[str, Any]:
    validate_payload(payload)
    request_id = payload.get("request_id") or str(uuid.uuid4())
    user_input = {
        "user_id": payload.get("user_id"),
        "context": payload.get("context", {}),
        "user_features": payload.get("user_features", {}),
    }
    candidate_items: List[Dict[str, Any]] = payload.get("candidate_items", [])
    if top_k is None:
        top_k = payload.get("top_k", 10)
    return service.rank_candidates(
        user_input=user_input,
        candidate_items=candidate_items,
        top_k=top_k,
        request_id=request_id,
    )

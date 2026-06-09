"""Data models for the Agent Simulation System."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Optional


@dataclass
class Agent:
    """Represents a virtual agent user."""
    id: Optional[int] = None
    username: str = ""
    nickname: str = ""
    age: int = 0
    gender: int = 0        # 0=unspecified, 1=male, 2=female
    occupation: str = ""
    interests_json: str = "[]"   # JSON array like '["科幻","动漫"]'
    password_hash: str = ""
    token: Optional[str] = None
    is_active: bool = True

    @property
    def interests(self) -> list[str]:
        """Parse interests_json into a Python list."""
        import json
        try:
            return json.loads(self.interests_json)
        except (json.JSONDecodeError, TypeError):
            return []

    @staticmethod
    def encode_interests(interests: list[str]) -> str:
        import json
        return json.dumps(interests, ensure_ascii=False)


@dataclass
class ReviewRecord:
    """Tracks a submitted review."""
    agent_id: int = 0
    target_type: str = ""   # "movie", "actor", "character"
    target_id: int = 0
    content: str = ""
    created_at: str = ""


@dataclass
class MemoryItem:
    """Tracks what agents have reviewed (dedup)."""
    agent_id: int = 0
    target_type: str = ""   # "movie", "actor", "character"
    target_id: int = 0

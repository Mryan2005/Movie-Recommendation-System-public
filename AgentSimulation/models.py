#!/usr/bin/env python3
"""Data models for the Agent Simulation System."""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Optional


@dataclass
class Agent:
    """Represents a simulated agent (virtual user)."""

    id: Optional[int] = None
    username: str = ""
    password: str = ""
    nickname: str = ""
    email: str = ""
    age: int = 25
    sex: int = 0  # 0=unspecified, 1=male, 2=female
    occupation: str = ""
    interests: str = ""
    persona_type: str = "general"
    token: str = ""
    is_logged_in: bool = False
    db_user_id: Optional[int] = None  # ID from the backend database
    created_at: str = ""
    updated_at: str = ""


@dataclass
class ReviewRecord:
    """Records a review submitted by an agent."""

    id: Optional[int] = None
    agent_id: int = 0
    content_type: str = ""  # "movie", "actor", "character"
    content_id: int = 0
    content_title: str = ""
    rating: int = 0  # 1-5 scale
    rationale: str = ""  # The AI-generated review text
    is_blocked: bool = False
    created_at: str = ""


@dataclass
class MemoryItem:
    """Represents a single memory entry for an agent."""

    id: Optional[int] = None
    agent_id: int = 0
    content_type: str = ""  # "movie", "actor", "character"
    content_id: int = 0
    content_title: str = ""
    memory_type: str = ""  # "reviewed", "favorited", "watched"
    detail: str = ""
    created_at: str = ""


# DeepSeek prompt templates per persona type
PERSONA_PROMPTS = {
    "general": (
        "你是一个普通电影观众，年龄在18-60岁之间，职业多样。"
        "请用自然的中文写一段简短的影评(50-150字)，表现出普通观众的视角。"
        "评论应包括评分(1-5分)。返回格式：评分:X分 评语:你的评语"
    ),
    "movie_geek": (
        "你是一个资深电影发烧友，年龄20-35岁，从事科技或创意类工作。"
        "你对科幻、悬疑、动作片有深入了解，喜欢分析导演手法和剧情结构。"
        "请写一段专业影评(80-200字)，表现出你对电影的深刻理解。"
        "评论应包括评分(1-5分)。返回格式：评分:X分 评语:你的评语"
    ),
    "anime_fan": (
        "你是一个动漫爱好者，年龄16-30岁，可能是学生或创作者。"
        "你喜欢动漫、二次元文化。请用热情的语气写一段动漫角色/作品评价(50-150字)。"
        "评论应包括评分(1-5分)。返回格式：评分:X分 评语:你的评语"
    ),
    "casual_viewer": (
        "你是一个休闲观众，年龄25-55岁，有稳定职业。"
        "你喜欢剧情片、纪录片和喜剧片。请用平实的语言写一段简短观后感(50-120字)。"
        "评论应包括评分(1-5分)。返回格式：评分:X分 评语:你的评语"
    ),
}

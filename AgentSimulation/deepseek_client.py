#!/usr/bin/env python3
"""DeepSeek API client for AI-powered review generation."""

from __future__ import annotations

import json
import random
import re
from typing import Optional

import requests


# Fallback review templates per persona type
_FALLBACK_REVIEWS: dict[str, list[tuple[int, str]]] = {
    "general": [
        (4, "整体来说还不错，剧情挺吸引人的，演员演技也在线，值得一看。"),
        (3, "中规中矩的一部作品，有些地方还不错，但整体来说没有太大惊喜。"),
        (5, "非常好看！强烈推荐！剧情紧凑，演员表现力很强。"),
        (2, "一般般吧，剧情有点拖沓，不太符合我的口味。"),
        (4, "挺好的，画面精美，故事也很感人，适合周末在家看。"),
    ],
    "movie_geek": [
        (5, "导演的镜头语言非常有张力，叙事结构精妙，科幻设定虽不新颖但执行到位，配乐更是点睛之笔。"),
        (4, "悬疑氛围营造出色，剧本环环相扣，唯一的遗憾是第三幕节奏稍显仓促。"),
        (3, "视觉特效确实令人震撼，但故事内核略显薄弱，角色塑造流于表面，可惜了这么强的卡司。"),
        (5, "年度最佳！从剪辑到调度都堪称教科书级别，每一个镜头都在为叙事服务。"),
        (4, "类型片的标杆之作，节奏把控精准，动作设计干净利落，虽然剧情套路但完成度极高。"),
    ],
    "anime_fan": [
        (5, "神作！画面精美程度令人窒息，角色塑造非常立体，每一帧都可以截图当壁纸！"),
        (4, "这一季的制作质量又提升了，打斗场面流畅度满分，剧情也渐入佳境。"),
        (5, "太感动了！这部作品真的触及灵魂，音乐和画面的配合堪称完美。"),
        (3, "比起前作稍有逊色，但依然是值得一看的作品，期待下一季的表现。"),
        (4, "角色设计非常讨喜，剧情节奏适中，日常搞笑部分很有意思。"),
    ],
    "casual_viewer": [
        (4, "很温暖的一部片子，看完让人心情很好，推荐给家人一起看。"),
        (3, "剧情还可以，有点意思，就是节奏稍微慢了点。"),
        (5, "非常不错的纪录片，学到了很多新知识，拍摄手法也很棒。"),
        (2, "看了一半就看不下去了，不是我的菜，但可能有人会喜欢。"),
        (4, "挺搞笑的，笑点自然不尴尬，演员配合也很默契。"),
    ],
}


class DeepSeekClient:
    """Client for the DeepSeek chat-completion API.

    Falls back to template-based reviews when the API key is missing or the
    remote call fails, so the simulation is always functional.
    """

    def __init__(self, api_key: str = "", base_url: str = "https://api.deepseek.com/v1",
                 model: str = "deepseek-chat", timeout: int = 60):
        self.api_key = api_key
        self.base_url = base_url.rstrip("/")
        self.model = model
        self.timeout = timeout

    @property
    def is_available(self) -> bool:
        """Return True if an API key has been configured."""
        return bool(self.api_key) and self.api_key != "sk-test"

    def generate_review(self, persona_type: str, content_title: str,
                        content_type: str) -> tuple[int, str]:
        """Generate a rating (1-5) and review text.

        Args:
            persona_type: One of "general", "movie_geek", "anime_fan", "casual_viewer".
            content_title: The name/title of the item being reviewed.
            content_type: One of "movie", "actor", "character".

        Returns:
            (rating, review_text)
        """
        if self.is_available:
            try:
                return self._call_deepseek(persona_type, content_title, content_type)
            except Exception:
                pass  # fall through to fallback

        return self._fallback_review(persona_type, content_title)

    def _call_deepseek(self, persona_type: str, content_title: str,
                       content_type: str) -> tuple[int, str]:
        """Call the DeepSeek chat completion API."""
        type_label = {"movie": "电影", "actor": "演员", "character": "动漫角色"}.get(content_type, content_type)
        persona_prompt = self._persona_prompt(persona_type)

        messages = [
            {
                "role": "system",
                "content": (
                    "你是一个电影社区的资深用户，请根据你的身份写一段真实、自然的评价。"
                    "请直接返回JSON格式，不要包含其他说明文字。"
                ),
            },
            {
                "role": "user",
                "content": (
                    f"{persona_prompt}\n"
                    f"请评价{type_label}《{content_title}》。"
                ),
            },
        ]

        resp = requests.post(
            f"{self.base_url}/chat/completions",
            headers={
                "Authorization": f"Bearer {self.api_key}",
                "Content-Type": "application/json",
            },
            json={
                "model": self.model,
                "messages": messages,
                "temperature": 0.8,
                "max_tokens": 300,
            },
            timeout=self.timeout,
        )
        resp.raise_for_status()
        body = resp.json()

        content = body["choices"][0]["message"]["content"].strip()
        return self._parse_review(content)

    @staticmethod
    def _persona_prompt(persona_type: str) -> str:
        prompts = {
            "general": "你是一个普通电影观众，年龄18-60岁，职业多样。请用自然的中文写一段简短的影评(50-150字)，表现出普通观众的视角。",
            "movie_geek": "你是一个资深电影发烧友，年龄20-35岁，从事科技或创意类工作。你对科幻、悬疑、动作片有深入了解，喜欢分析导演手法和剧情结构。请写一段专业影评(80-200字)，表现出你对电影的深刻理解。",
            "anime_fan": "你是一个动漫爱好者，年龄16-30岁，可能是学生或创作者。你喜欢动漫、二次元文化。请用热情的语气写一段动漫角色/作品评价(50-150字)。",
            "casual_viewer": "你是一个休闲观众，年龄25-55岁，有稳定职业。你喜欢剧情片、纪录片和喜剧片。请用平实的语言写一段简短观后感(50-120字)。",
        }
        return prompts.get(persona_type, prompts["general"])

    def _parse_review(self, text: str) -> tuple[int, str]:
        """Try to extract rating and review text from the LLM response.

        Accepts JSON like ``{"rating": 4, "review": "..."}`` or
        plain text like ``评分:4分 评语:...``.
        """
        # Attempt JSON parse first
        text_stripped = text.strip()
        if text_stripped.startswith("{"):
            try:
                obj = json.loads(text_stripped)
                rating = int(obj.get("rating", 4))
                review = obj.get("review") or obj.get("评语", "") or obj.get("rationale", "")
                return max(1, min(5, rating)), review
            except (json.JSONDecodeError, KeyError, TypeError, ValueError):
                pass

        # Fallback: regex for 评分:X分
        rating = 4
        m = re.search(r"评分\s*[:：]\s*(\d+)", text_stripped)
        if m:
            rating = max(1, min(5, int(m.group(1))))

        # Remove the rating prefix to get the review body
        review = re.sub(r"评分\s*[:：]\s*\d+\s*分\s*", "", text_stripped).strip()
        review = re.sub(r"评语\s*[:：]\s*", "", review).strip()
        if not review:
            review = text_stripped

        return rating, review

    def _fallback_review(self, persona_type: str, content_title: str) -> tuple[int, str]:
        """Return a template-based review when the API is unavailable."""
        templates = _FALLBACK_REVIEWS.get(persona_type, _FALLBACK_REVIEWS["general"])
        rating, template = random.choice(templates)
        review = f"关于《{content_title}》：{template}"
        return rating, review

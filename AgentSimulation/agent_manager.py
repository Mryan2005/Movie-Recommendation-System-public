#!/usr/bin/env python3
"""Agent lifecycle manager — creates, registers, logs in, and drives agents.

Orchestrates the simulation loop:
  1. Generate agent personas (name, bio, interests)
  2. Register each agent on the Java backend
  3. Log in to obtain JWT tokens
  4. Generate AI (or fallback) reviews and submit them
  5. Record everything locally via ``db``
"""

from __future__ import annotations

import random
import threading
import time
from collections import deque
from typing import Optional

import db
from api_client import AgentApiClient, AgentApiError
from deepseek_client import DeepSeekClient
from models import Agent, MemoryItem, ReviewRecord

# ── Persona generation data ─────────────────────────────────────────

_USERNAME_ADJECTIVES = [
    "happy", "cool", "smart", "sunny", "lucky", "fast", "brave", "calm",
    "keen", "wise", "bold", "free", "wild", "young", "bright",
]

_USERNAME_NOUNS = [
    "panda", "tiger", "eagle", "dragon", "phoenix", "wolf", "lion",
    "fox", "bear", "hawk", "koala", "otter", "rabbit", "deer",
]

_NICKNAME_TEMPLATES = {
    "general": [
        "小明{}", "影迷{}", "看剧{}", "小观众{}", "爱电影{}",
    ],
    "movie_geek": [
        "电影狂{}", "影评人{}", "胶片控{}", "迷影{}", "导演粉{}",
    ],
    "anime_fan": [
        "动漫迷{}", "二次元{}", "追番{}", "漫控{}", "补番{}",
    ],
    "casual_viewer": [
        "休闲看{}", "追剧{}", "随便看看{}", "观众{}", "看片{}",
    ],
}

_OCCUPATIONS_GENERAL = [
    "学生", "教师", "工程师", "医生", "律师", "销售", "程序员",
    "设计师", "会计", "自由职业", "公务员",
]
_OCCUPATIONS_GEEK = [
    "软件工程师", "产品经理", "数据科学家", "游戏设计师",
    "UI设计师", "技术作家", "创业者",
]
_OCCUPATIONS_ANIME = [
    "大学生", "漫画作者", "插画师", "动画专业学生",
    "coser", "游戏玩家", "自媒体创作者",
]
_OCCUPATIONS_CASUAL = [
    "教师", "银行职员", "公务员", "护士", "会计",
    "人力资源", "市场营销",
]
_OCCUPATIONS = {
    "general": _OCCUPATIONS_GENERAL,
    "movie_geek": _OCCUPATIONS_GEEK,
    "anime_fan": _OCCUPATIONS_ANIME,
    "casual_viewer": _OCCUPATIONS_CASUAL,
}

_INTERESTS = {
    "general": ["科幻", "喜剧", "动作", "剧情", "动漫", "纪录片"],
    "movie_geek": ["科幻", "悬疑", "动作", "独立电影", "导演研究", "电影技术"],
    "anime_fan": ["动漫", "二次元", "cosplay", "漫画", "轻小说", "游戏"],
    "casual_viewer": ["剧情", "纪录片", "喜剧", "历史", "综艺", "生活"],
}

_AGES = {
    "general": (18, 60),
    "movie_geek": (20, 35),
    "anime_fan": (16, 30),
    "casual_viewer": (25, 55),
}


class AgentManager:
    """Manages a pool of simulated agents.

    Thread-safe: the simulation runs in a background daemon thread while the
    GUI polls for log output via ``get_logs()``.
    """

    def __init__(self, api_client: AgentApiClient,
                 deepseek_client: DeepSeekClient):
        self.api_client = api_client
        self.deepseek_client = deepseek_client
        self._log_queue: deque[str] = deque(maxlen=500)
        self._running = False
        self._thread: Optional[threading.Thread] = None
        self._lock = threading.Lock()

    # ── Logging ───────────────────────────────────────────────────────

    def log(self, message: str) -> None:
        """Append a timestamped message to the internal log queue."""
        with self._lock:
            self._log_queue.append(message)

    def get_logs(self) -> list[str]:
        """Drain and return all queued log messages."""
        with self._lock:
            items = list(self._log_queue)
            self._log_queue.clear()
        return items

    # ── Agent creation ────────────────────────────────────────────────

    def create_and_register_agents(self, count: int, persona_type: str) -> int:
        """Generate *count* agents, register them on the backend, and persist locally.

        Returns the number of agents actually created (may be less than *count*
        if registration fails).
        """
        created = 0
        for i in range(count):
            try:
                agent = self._generate_agent(persona_type)
                agent_id = db.save_agent(agent)
                agent.id = agent_id

                # Register on the Java backend
                try:
                    auth_data = self.api_client.register(
                        username=agent.username,
                        password=agent.password,
                        email=agent.email,
                        nickname=agent.nickname,
                    )
                    # Parse the AuthResponse for user id and token
                    token = auth_data.get("token", "")
                    user_info = auth_data.get("user", {})
                    db_user_id = user_info.get("id") if isinstance(user_info, dict) else None

                    # Login immediately to get a valid token
                    try:
                        login_data = self.api_client.login(agent.username, agent.password)
                        token = login_data.get("token", token)
                        user_info = login_data.get("user", user_info)
                        db_user_id = (
                            user_info.get("id")
                            if isinstance(user_info, dict)
                            else (db_user_id or login_data.get("user", {}).get("id"))
                        )
                    except AgentApiError:
                        pass  # registration token is usually sufficient

                    if token:
                        db.update_agent_token(agent_id, token, db_user_id)
                        agent.token = token
                        agent.db_user_id = db_user_id

                    self.log(f"[OK] 注册成功 {agent.username} (db_user={db_user_id})")
                except AgentApiError as exc:
                    self.log(f"[WARN] 注册失败 {agent.username}: {exc}")
                    # Still record locally even if backend registration fails

                created += 1
            except Exception as exc:
                self.log(f"[ERROR] 创建代理失败 (第{i + 1}个): {exc}")

        self.log(f"[INFO] 成功创建 {created}/{count} 个代理")
        return created

    def _generate_agent(self, persona_type: str) -> Agent:
        """Create a synthetic Agent dataclass with persona-appropriate fields."""
        adj = random.choice(_USERNAME_ADJECTIVES)
        noun = random.choice(_USERNAME_NOUNS)
        suffix = random.randint(1, 999)
        username = f"{adj}_{noun}_{suffix}"

        # Nickname
        nick_templates = _NICKNAME_TEMPLATES.get(persona_type, _NICKNAME_TEMPLATES["general"])
        nickname = random.choice(nick_templates).format(suffix)

        # Age
        age_lo, age_hi = _AGES.get(persona_type, (18, 60))
        age = random.randint(age_lo, age_hi)

        # Sex
        sex = random.choice([0, 1, 2])

        # Occupation
        occupations = _OCCUPATIONS.get(persona_type, _OCCUPATIONS["general"])
        occupation = random.choice(occupations)

        # Interests
        interests_list = _INTERESTS.get(persona_type, _INTERESTS["general"])
        interests = ", ".join(random.sample(interests_list, k=min(3, len(interests_list))))

        password = f"Agent@{suffix}pass"
        email = f"{username}@agent-sim.local"

        return Agent(
            username=username,
            password=password,
            nickname=nickname,
            email=email,
            age=age,
            sex=sex,
            occupation=occupation,
            interests=interests,
            persona_type=persona_type,
        )

    # ── Simulation cycle ─────────────────────────────────────────────

    def run_simulation_cycle(self, agent_ids: list[int],
                             movie_ids: list[int],
                             actor_ids: list[int],
                             char_ids: list[int],
                             movie_titles: Optional[dict[int, str]] = None,
                             actor_titles: Optional[dict[int, str]] = None,
                             char_titles: Optional[dict[int, str]] = None) -> None:
        """Start the simulation loop in a background thread.

        Each agent will:
          1. Log in (if not already logged in)
          2. Review a random subset of movies, actors, and characters
          3. Favorite a random subset of movies

        Args:
            agent_ids: Local DB IDs of the agents to simulate.
            movie_ids: Movie content IDs to choose from.
            actor_ids: Actor content IDs to choose from.
            char_ids: Anime character content IDs to choose from.
            movie_titles: Optional mapping {id: title} for meaningful review content.
            actor_titles: Optional mapping {id: name} for meaningful review content.
            char_titles: Optional mapping {id: name} for meaningful review content.
        """
        if self._running:
            self.log("[WARN] 模拟已在运行中")
            return

        self._running = True
        self._thread = threading.Thread(
            target=self._simulation_worker,
            args=(agent_ids, movie_ids, actor_ids, char_ids,
                  movie_titles or {}, actor_titles or {}, char_titles or {}),
            daemon=True,
        )
        self._thread.start()

    def _simulation_worker(self, agent_ids: list[int],
                           movie_ids: list[int],
                           actor_ids: list[int],
                           char_ids: list[int],
                           movie_titles: dict[int, str],
                           actor_titles: dict[int, str],
                           char_titles: dict[int, str]) -> None:
        """Background worker that drives each agent through the simulation steps."""
        self.log(f"[START] 模拟开始 — {len(agent_ids)} 个代理, "
                 f"{len(movie_ids)} 电影, {len(actor_ids)} 演员, {len(char_ids)} 角色")

        for idx, agent_id in enumerate(agent_ids):
            if not self._running:
                break

            try:
                agent = db.get_agent(agent_id)
            except Exception as exc:
                self.log(f"[ERROR] 查询代理 (id={agent_id}) 失败: {exc}")
                continue
            if not agent:
                continue

            log_prefix = f"[{idx + 1}/{len(agent_ids)}] {agent.username}"
            self.log(f"[INFO] {log_prefix} 正在处理...")

            # 1. Ensure logged in
            if not agent.token or not agent.is_logged_in:
                try:
                    login_data = self.api_client.login(agent.username, agent.password)
                    token = login_data.get("token", "")

                    user_info = login_data.get("user", {})
                    db_user_id = user_info.get("id") if isinstance(user_info, dict) else None

                    if token:
                        db.update_agent_token(agent.id, token, db_user_id)
                        agent.token = token
                        agent.db_user_id = db_user_id
                        agent.is_logged_in = True
                        self.log(f"[LOGIN] {log_prefix} 登录成功")
                except AgentApiError as exc:
                    self.log(f"[LOGIN_FAIL] {log_prefix} 登录失败: {exc}")
                    continue

            # 2. Submit reviews
            persona_type = agent.persona_type
            self._do_reviews(agent, persona_type, "movie", movie_ids, movie_titles, log_prefix)
            self._do_reviews(agent, persona_type, "actor", actor_ids, actor_titles, log_prefix)
            self._do_reviews(agent, persona_type, "character", char_ids, char_titles, log_prefix)

            # 3. Favorites — pick a few movies to favorite
            if movie_ids and agent.token:
                fav_count = min(3, len(movie_ids))
                fav_ids = random.sample(movie_ids, fav_count)
                try:
                    self.api_client.favorite_movie(agent.token, fav_ids)
                    for fid in fav_ids:
                        db.save_favorite(agent.id, "movie", fid, f"movie_{fid}")
                    self.log(f"[FAV] {log_prefix} 收藏了 {fav_count} 部电影")
                except AgentApiError as exc:
                    self.log(f"[FAV_FAIL] {log_prefix} 收藏失败: {exc}")

            # Small delay between agents to avoid overwhelming the backend
            time.sleep(0.3)

        self.log("[DONE] 模拟循环完成")

    def _do_reviews(self, agent: Agent, persona_type: str,
                    content_type: str, content_ids: list[int],
                    titles: dict[int, str],
                    log_prefix: str) -> None:
        """Submit reviews for a random subset of the given content ids."""
        if not content_ids:
            return

        # Each agent reviews 2-5 items per content type
        review_count = min(random.randint(2, 5), len(content_ids))
        selected = random.sample(content_ids, review_count)

        type_label = {"movie": "电影", "actor": "演员", "character": "角色"}.get(content_type, content_type)

        for cid in selected:
            if not self._running:
                return

            # Skip if already reviewed
            if db.has_reviewed(agent.id, content_type, cid):
                continue

            # Use real content title when available, fall back to generic label
            content_title = titles.get(cid, f"{type_label}_{cid}")
            rating, rationale = self.deepseek_client.generate_review(
                persona_type, content_title, content_type,
            )

            # Try to submit via API
            api_ok = False
            try:
                if content_type == "movie":
                    self.api_client.submit_movie_review(cid, rating, rationale)
                elif content_type == "actor":
                    self.api_client.submit_actor_review(cid, rating, rationale)
                elif content_type == "character":
                    self.api_client.submit_character_review(cid, rating, rationale)
                api_ok = True
            except AgentApiError:
                pass  # Backend may not support review endpoints

            # Record locally regardless of API success
            review = ReviewRecord(
                agent_id=agent.id,
                content_type=content_type,
                content_id=cid,
                content_title=content_title,
                rating=rating,
                rationale=rationale,
            )
            db.save_review(review)

            # Also record in memory
            memory = MemoryItem(
                agent_id=agent.id,
                content_type=content_type,
                content_id=cid,
                content_title=content_title,
                memory_type="reviewed",
                detail=rationale[:100],
            )
            db.save_memory(memory)

            status = "OK" if api_ok else "LOCAL"
            self.log(f"[REVIEW] {log_prefix} {status}: 评价{type_label} #{cid} — {rating}分")

            time.sleep(0.1)  # Throttle

    # ── Lifecycle ─────────────────────────────────────────────────────

    def shutdown(self) -> None:
        """Signal the background thread to stop and wait for it."""
        self._running = False
        if self._thread and self._thread.is_alive():
            self._thread.join(timeout=5)
            self._thread = None
        self.log("[STOP] 模拟已停止")

"""Agent lifecycle manager with ThreadPoolExecutor for parallel simulation."""

from __future__ import annotations

import random
import time
from concurrent.futures import Future, ThreadPoolExecutor
from queue import Empty, Queue
from typing import Callable, Optional


class AgentManager:
    """Manages agent lifecycle: creation, simulation, logging."""

    def __init__(self, api_client, deepseek_client, max_workers: int = 50):
        """
        Args:
            api_client: AgentApiClient instance
            deepseek_client: DeepSeekClient instance
            max_workers: Max concurrent agent threads
        """
        self.api_client = api_client
        self.deepseek = deepseek_client
        self.executor: Optional[ThreadPoolExecutor] = None
        self.max_workers = max_workers
        self.log_queue = Queue()
        self._running = False
        self._futures: list[Future] = []
        self._stop_requested = False
        self.movie_cache = {}

    # ---- Persona Templates ----

    PERSONAS = {
        "general": {
            "label": "普通用户",
            "description": "年龄18-60，各种职业，各类题材",
            "age_range": (18, 60),
            "occupations": ["学生", "上班族", "自由职业", "教师", "工程师", "设计师"],
            "interests": ["电影", "电视剧", "纪录片", "综艺"],
            "favorite_genres": "电影、电视剧",
        },
        "movie_geek": {
            "label": "电影发烧友",
            "description": "年龄20-35，科技/创意职业，科幻悬疑动作",
            "age_range": (20, 35),
            "occupations": ["程序员", "设计师", "学生", "影评人"],
            "interests": ["科幻", "悬疑", "动作", "惊悚", "犯罪"],
            "favorite_genres": "科幻、悬疑、动作",
        },
        "anime_fan": {
            "label": "动漫爱好者",
            "description": "年龄16-30，学生/创作者，动漫二次元",
            "age_range": (16, 30),
            "occupations": ["学生", "画师", "自由职业", "UP主"],
            "interests": ["动漫", "二次元", "奇幻", "冒险", "喜剧"],
            "favorite_genres": "动漫、二次元、奇幻",
        },
        "casual_viewer": {
            "label": "休闲观众",
            "description": "年龄25-55，稳定职业，剧情纪录片喜剧",
            "age_range": (25, 55),
            "occupations": ["教师", "医生", "公务员", "工程师", "会计"],
            "interests": ["剧情", "纪录片", "喜剧", "爱情", "家庭"],
            "favorite_genres": "剧情、纪录片、喜剧",
        },
    }

    def load_custom_personas(self) -> dict:
        """Load custom persona templates from DB and merge into a lookup dict."""
        import db as database
        try:
            rows = database.get_all_custom_personas()
        except Exception:
            return {}
        custom = {}
        import json
        for row in rows:
            name = row.get("name", "")
            if not name:
                continue
            try:
                occupations = json.loads(row.get("occupations_json", "[]"))
                interests = json.loads(row.get("interests_json", "[]"))
            except (json.JSONDecodeError, TypeError):
                occupations = []
                interests = []
            gender_ratio = row.get("gender_ratio", "equal")
            custom[name] = {
                "label": row.get("label", name),
                "description": row.get("description", ""),
                "age_range": (row.get("age_min", 18), row.get("age_max", 60)),
                "occupations": occupations,
                "interests": interests,
                "gender_ratio": gender_ratio,
                "is_custom": True,
            }
        return custom

    def get_all_personas(self) -> dict:
        """Return merged built-in + custom personas."""
        merged = dict(self.PERSONAS)
        merged.update(self.load_custom_personas())
        return merged

    # ---- Agent Creation ----

    def generate_persona(self, persona_type: str = "general") -> dict:
        """Generate a random agent persona from built-in or custom template."""
        import json
        import uuid

        # Try built-in first, then custom personas
        all_personas = self.get_all_personas()
        preset = all_personas.get(persona_type, all_personas.get("general", self.PERSONAS["general"]))
        age = random.randint(*preset["age_range"])
        occupation = random.choice(preset["occupations"]) if preset.get("occupations") else "观众"

        # Support gender_ratio for custom personas
        gender_ratio = preset.get("gender_ratio", "equal")
        if gender_ratio == "male":
            gender = 1
        elif gender_ratio == "female":
            gender = 2
        else:
            gender = random.choice([1, 2])

        interests = random.sample(
            preset["interests"],
            k=min(3, len(preset["interests"]))
        ) if preset.get("interests") else ["电影"]

        short_id = uuid.uuid4().hex[:8]
        favorite_genres = preset.get("favorite_genres", "、".join(interests))

        username = f"agent_{short_id}"
        return {
            "username": username,
            "password": f"pass_{uuid.uuid4().hex[:12]}",
            "nickname": self.random_nickname(),
            "age": age,
            "gender": gender,
            "occupation": occupation,
            "interests_json": json.dumps(interests, ensure_ascii=False),
            "interests": interests,
            "favorite_genres": favorite_genres,
            "email": f"{username}@example.com",
        }

    def create_agent_with_attrs(self, username: str, nickname: str,
                                 password: str, age: int, gender: int,
                                 occupation: str, interests_json: str,
                                 favorite_genres: str = "",
                                 email: str = None,
                                 disliked_genres: str = "") -> int:
        """Create a single agent with exact custom attributes.

        Registers on the backend and saves to local DB.
        Returns the local agent_id, or raises on failure.
        """
        import db as database

        # Register on backend
        result = self.api_client.register(
            username=username,
            password=password,
            nickname=nickname,
            age=age,
            gender=gender,
            occupation=occupation,
            interests_json=interests_json,
        )
        token = result.get("token", "")

        # Save to local DB
        agent_id = database.save_agent(
            username=username,
            password_hash=password,
            nickname=nickname,
            age=age,
            gender=gender,
            occupation=occupation,
            interests_json=interests_json,
            token=token,
            favorite_genres=favorite_genres,
            email=email or f"{username}@example.com",
            disliked_genres=disliked_genres,
        )
        msg = f"[OK] Custom agent #{agent_id}: {username} ({nickname})"
        self.log_queue.put(msg)
        return agent_id

    @staticmethod
    def random_nickname() -> str:
        """Pick a display name for generated and manually configured agents."""
        nicknames = [
            "电影迷", "剧荒患者", "追剧达人", "影评小白", "深夜看片人",
            "动画宅", "剧情控", "特效粉", "老片爱好者", "新片猎人",
            "文艺青年", "爆米花观众", "纪录片爱好者", "动漫迷", "科幻迷",
        ]
        return random.choice(nicknames)

    def create_and_register_agents(self, count: int, persona_type: str = "general",
                                   on_log: Optional[Callable] = None) -> list[int]:
        """Create N agents, register them on the backend, and save to local DB."""
        import db as database
        agent_ids = []

        for i in range(count):
            persona = self.generate_persona(persona_type)
            try:
                # Register on backend
                result = self.api_client.register(
                    username=persona["username"],
                    password=persona["password"],
                    nickname=persona["nickname"],
                    age=persona["age"],
                    gender=persona["gender"],
                    occupation=persona["occupation"],
                    interests_json=persona["interests_json"],
                )
                token = result.get("token", "")

                # Save to local DB
                agent_id = database.save_agent(
                    username=persona["username"],
                    password_hash=persona["password"],  # store the actual password for re-login
                    nickname=persona["nickname"],
                    age=persona["age"],
                    gender=persona["gender"],
                    occupation=persona["occupation"],
                    interests_json=persona["interests_json"],
                    token=token,
                    favorite_genres=persona.get("favorite_genres", ""),
                    email=persona.get("email", f"{persona['username']}@example.com"),
                )
                agent_ids.append(agent_id)
                msg = f"[OK] Registered agent #{agent_id}: {persona['username']} ({persona['nickname']})"
                self.log_queue.put(msg)
                if on_log:
                    on_log(msg)
            except Exception as e:
                msg = f"[FAIL] Failed to register agent {persona['username']}: {e}"
                self.log_queue.put(msg)
                if on_log:
                    on_log(msg)

        return agent_ids

    def update_local_agent(self, agent_id: int, nickname: str = None,
                            age: int = None, gender: int = None,
                            occupation: str = None,
                            interests_json: str = None) -> bool:
        """Update an agent's profile in the local DB."""
        import db as database
        return database.update_agent(agent_id, nickname=nickname, age=age,
                                     gender=gender, occupation=occupation,
                                     interests_json=interests_json)

    def sync_agent_to_backend(self, agent_id: int) -> bool:
        """Sync a local agent's profile to the JavaBackend.

        Logs in the agent, then calls PUT /api/agent/profile with all fields.
        Returns True on success.
        """
        import db as database

        agent = database.get_agent(agent_id)
        if not agent:
            self.log_queue.put(f"[SYNC] Agent #{agent_id} not found in local DB")
            return False

        # Login to get fresh token
        try:
            auth = self.api_client.login(
                username=agent["username"],
                password=agent.get("password_hash", "backend_managed"),
            )
            token = auth.get("token", agent.get("token", ""))
            if token:
                database.update_agent_token(agent_id, token)
        except Exception:
            token = agent.get("token", "")
            if not token:
                self.log_queue.put(f"[SYNC] Agent #{agent_id}: cannot obtain token")
                return False

        # Push profile to backend
        try:
            # 若 favorite_genres 为空，从 interests_json 自动转换为 、 分隔格式
            fg = agent.get("favorite_genres") or ""
            if not fg.strip():
                import json
                try:
                    interests = json.loads(agent.get("interests_json", "[]"))
                    fg = '、'.join(interests)
                except (json.JSONDecodeError, TypeError):
                    pass

            self.api_client.update_agent_profile(
                token=token,
                nickname=agent.get("nickname"),
                age=agent.get("age"),
                gender=agent.get("gender"),
                occupation=agent.get("occupation"),
                interests_json=agent.get("interests_json"),
                favorite_genres=fg,
                disliked_genres=agent.get("disliked_genres"),
                email=agent.get("email"),
            )
            self.log_queue.put(
                f"[SYNC] Agent #{agent_id} ({agent.get('nickname', '?')}) "
                f"profile synced to backend"
            )
            return True
        except Exception as e:
            self.log_queue.put(f"[SYNC] Agent #{agent_id} sync failed: {e}")
            return False

    def clear_agent_reviews(self, agent_id: int) -> dict:
        """Clear all reviews for an agent from both JavaBackend and local DB.

        Backend is cleared first, then local DB.
        Returns a dict with counts from both sides.
        """
        import db as database

        # Count local before clearing
        conn = database.get_connection()
        cursor = conn.cursor()
        cursor.execute("SELECT COUNT(*) as cnt FROM agent_memory_reviews WHERE agent_id = ?", (agent_id,))
        row = cursor.fetchone()
        local_count = row["cnt"] if row else 0
        conn.close()

        result = {"local_removed": local_count, "backend_removed": 0}

        agent = database.get_agent(agent_id)
        if not agent:
            self.log_queue.put(f"[CLEAR] Agent #{agent_id} not found in local DB")
            return result

        # 1. Clear backend first
        token = None
        try:
            auth = self.api_client.login(
                username=agent["username"],
                password=agent.get("password_hash", "backend_managed"),
            )
            token = auth.get("token", agent.get("token", ""))
            if token:
                database.update_agent_token(agent_id, token)
        except Exception:
            token = agent.get("token", "")

        if token:
            try:
                backend_result = self.api_client.clear_agent_reviews(token)
                result["backend_removed"] = backend_result.get("total", 0)
                self.log_queue.put(
                    f"[CLEAR] Agent #{agent_id}: backend {result['backend_removed']} records removed"
                )
            except Exception as e:
                self.log_queue.put(f"[CLEAR] Backend clear failed for Agent #{agent_id}: {e}")
        else:
            self.log_queue.put(f"[CLEAR] Agent #{agent_id}: no token, skipping backend")

        # 2. Then clear local DB
        conn = database.get_connection()
        cursor = conn.cursor()
        cursor.execute("DELETE FROM agent_memory_reviews WHERE agent_id = ?", (agent_id,))
        cursor.execute("DELETE FROM agent_memory_items WHERE agent_id = ?", (agent_id,))
        conn.commit()
        conn.close()

        if local_count > 0:
            self.log_queue.put(
                f"[CLEAR] Agent #{agent_id}: removed {local_count} local + "
                f"{result['backend_removed']} backend records"
            )

        return result

    # ---- Simulation ----

    def run_simulation_cycle(self, agent_ids: list[int],
                             movie_ids: list[int],
                             actor_ids: list[int],
                             char_ids: list[int],
                             on_agent_done: Optional[Callable] = None):
        """Run one simulation cycle for all agents in parallel via ThreadPoolExecutor."""
        if self._running:
            self.log_queue.put("[WARN] Simulation already running")
            return

        self._running = True
        self._stop_requested = False
        self.executor = ThreadPoolExecutor(max_workers=self.max_workers)
        self._futures = []

        # Shuffle to avoid all agents hitting the same endpoint simultaneously
        random.shuffle(agent_ids)

        for agent_id in agent_ids:
            future = self.executor.submit(
                self._run_agent_task,
                agent_id,
                movie_ids,
                actor_ids,
                char_ids,
                on_agent_done,
            )
            self._futures.append(future)

        self.log_queue.put(f"[INFO] Started {len(agent_ids)} agent tasks with max_workers={self.max_workers}")

    def _run_agent_task(self, agent_id: int,
                        movie_ids: list[int],
                        actor_ids: list[int],
                        char_ids: list[int],
                        on_done: Optional[Callable] = None) -> dict:
        """Single agent simulation task — runs in its own thread."""
        import db as database

        stats = {"agent_id": agent_id, "reviews": 0, "favorites": 0, "errors": 0}

        try:
            # Load agent from local DB
            agent = database.get_agent(agent_id)
            if not agent:
                self.log_queue.put(f"[SKIP] Agent #{agent_id} not found in local DB")
                return stats

            # Login to get fresh token
            try:
                auth = self.api_client.login(
                    username=agent["username"],
                    password=agent.get("password_hash", "backend_managed"),
                )
                token = auth.get("token", agent.get("token", ""))
                if token:
                    database.update_agent_token(agent_id, token)
            except Exception:
                # Try using stored token
                token = agent.get("token", "")
                if not token:
                    self.log_queue.put(f"[SKIP] Agent #{agent_id}: no token available")
                    return stats

            self.log_queue.put(f"[LOGIN] Agent #{agent_id} ({agent['nickname']}) logged in")

            # Parse interests from DB
            interests = []
            try:
                import json
                interests = json.loads(agent.get("interests_json", "[]"))
            except (json.JSONDecodeError, TypeError):
                pass

            persona = {
                "username": agent["username"],
                "nickname": agent["nickname"],
                "age": agent["age"],
                "gender": agent["gender"],
                "occupation": agent["occupation"],
                "interests": interests,
            }

            # Pick content for this agent to review
            # Select movies the agent hasn't reviewed yet
            targets = self._pick_targets(agent_id, movie_ids, actor_ids, char_ids)

            for target_type, target_id in targets:
                if self._stop_requested:
                    break

                if database.has_reviewed(agent_id, target_type, target_id):
                    continue

                # Get target info from backend
                target_info = self._fetch_target_info(target_type, target_id)

                # Generate review via DeepSeek
                review_text = self.deepseek.generate_review(persona, target_type, target_info)

                # Submit review to backend
                try:
                    if target_type == "movie":
                        self.api_client.submit_movie_review(token, target_id, review_text)
                        # Also favorite the movie
                        try:
                            self.api_client.favorite_movie(token, target_id)
                        except Exception:
                            pass  # Favorite is best-effort

                    # Record in local memory
                    database.save_review(agent_id, target_type, target_id, review_text)

                    stats["reviews"] += 1
                    if target_type == "movie":
                        stats["favorites"] += 1

                    name = target_info.get("title") or target_info.get("name") or f"#{target_id}"
                    self.log_queue.put(
                        f"[REVIEW] Agent #{agent_id} reviewed {target_type} '{name}': {review_text[:50]}..."
                    )
                except Exception as e:
                    self.log_queue.put(
                        f"[ERROR] Agent #{agent_id} failed to submit {target_type} review #{target_id}: {e}"
                    )
                    stats["errors"] += 1

                # Small delay between actions
                time.sleep(random.uniform(0.5, 2.0))

        except Exception as e:
            self.log_queue.put(f"[ERROR] Agent #{agent_id} task failed: {e}")
            stats["errors"] += 1
        finally:
            self.log_queue.put(
                f"[DONE] Agent #{agent_id}: {stats['reviews']} reviews, "
                f"{stats['favorites']} favorites, {stats['errors']} errors"
            )
            if on_done:
                on_done(agent_id, stats)

        return stats

    def _pick_targets(self, agent_id: int, movie_ids: list[int],
                      actor_ids: list[int], char_ids: list[int]) -> list[tuple]:
        """修改：让 Agent 只挑选未评论的电影，不挑选演员和角色，避免触发未建表的 500 错误"""
        import db as database

        targets = []

        # 挑选未评论的电影（最多3部）
        unviewed_movies = [
            mid for mid in movie_ids
            if not database.has_reviewed(agent_id, "movie", mid)
        ]
        random.shuffle(unviewed_movies)
        for mid in unviewed_movies[:3]:
            targets.append(("movie", mid))

        # 👈 删掉（或注释掉）原先挑选 actors 和 characters 的代码

        random.shuffle(targets)
        return targets

    def _fetch_target_info(self, target_type: str, target_id: int) -> dict:
        """获取目标的基础信息"""
        # 核心优化：优先从本地高速缓存中匹配电影详情，100% 避免跨页拉取失败
        if target_type == "movie" and hasattr(self, "movie_cache") and target_id in self.movie_cache:
            item = self.movie_cache[target_id]
            return {
                "title": item.get("title", ""),
                "genre": item.get("genre", ""),
                "language": item.get("language", ""),
                "type": item.get("mainType", ""),
                "director": item.get("director", ""),
                "summary": item.get("synopsis", ""),
            }

        # 降级：如果缓存未命中（或针对演员/角色），继续执行原有的网络拉取
        try:
            if target_type == "movie":
                movies = self.api_client.get_movies(page=1, size=200)
                items = movies.get("items", [])
                for item in items:
                    if item.get("id") == target_id:
                        return {
                            "title": item.get("title", ""),
                            "genre": item.get("genre", ""),
                            "language": item.get("language", ""),
                            "type": item.get("mainType", ""),
                            "director": item.get("director", ""),
                            "summary": item.get("synopsis", ""),
                        }
            elif target_type == "actor":
                actors = self.api_client.get_actors(page=1, size=200)
                items = actors.get("items", [])
                for item in items:
                    if item.get("id") == target_id:
                        return {
                            "name": item.get("name", ""),
                            "introduction": item.get("introduction", ""),
                        }
            elif target_type == "character":
                chars = self.api_client.get_characters(page=1, size=200)
                items = chars.get("items", [])
                for item in items:
                    if item.get("id") == target_id:
                        return {
                            "name": item.get("name", ""),
                            "attributes": item.get("attributes", ""),
                            "content": item.get("content", ""),
                        }
        except Exception:
            pass

        return {"title": f"#{target_id}", "name": f"#{target_id}"}

    # ---- Control ----

    def shutdown(self):
        """Gracefully stop all running agent tasks."""
        self._stop_requested = True
        self._running = False

        if self.executor:
            self.executor.shutdown(wait=False, cancel_futures=True)
            self.executor = None

        self.log_queue.put("[INFO] Simulation stopped")

    def is_running(self) -> bool:
        return self._running
    
    def are_all_tasks_done(self) -> bool:
        """检查所有并行的 Agent 线程是否已全部执行完毕"""
        if not self._running:
            return True
        if not self._futures:
            return True
        # 利用 Future 对象的 .done() 状态进行并发判断
        return all(f.done() for f in self._futures)

    def finish_completed_cycle(self) -> bool:
        """Release a completed pool once, without requesting a stop."""
        if not self._running or not self.are_all_tasks_done():
            return False
        self._running = False
        if self.executor:
            self.executor.shutdown(wait=False)
            self.executor = None
        self._futures.clear()
        return True

    def get_logs(self) -> list[str]:
        """Drain all pending log messages."""
        logs = []
        while not self.log_queue.empty():
            try:
                logs.append(self.log_queue.get_nowait())
            except Empty:
                break
        return logs

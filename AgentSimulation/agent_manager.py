"""Agent lifecycle manager with ThreadPoolExecutor for parallel simulation."""

from __future__ import annotations

import time
import random
import logging
from queue import Queue
from concurrent.futures import ThreadPoolExecutor, Future
from typing import Optional, Callable

# These will be imported from sibling modules
# from api_client import AgentApiClient
# from deepseek_client import DeepSeekClient
# import db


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

    # ---- Persona Templates ----

    PERSONAS = {
        "general": {
            "age_range": (18, 60),
            "occupations": ["学生", "上班族", "自由职业", "教师", "工程师", "设计师"],
            "interests": ["电影", "电视剧", "纪录片", "综艺"],
        },
        "movie_geek": {
            "age_range": (20, 35),
            "occupations": ["程序员", "设计师", "学生", "影评人"],
            "interests": ["科幻", "悬疑", "动作", "惊悚", "犯罪"],
        },
        "anime_fan": {
            "age_range": (16, 30),
            "occupations": ["学生", "画师", "自由职业", "UP主"],
            "interests": ["动漫", "二次元", "奇幻", "冒险", "喜剧"],
        },
        "casual_viewer": {
            "age_range": (25, 55),
            "occupations": ["教师", "医生", "公务员", "工程师", "会计"],
            "interests": ["剧情", "纪录片", "喜剧", "爱情", "家庭"],
        },
    }

    # ---- Agent Creation ----

    def generate_persona(self, persona_type: str = "general") -> dict:
        """Generate a random agent persona."""
        import json
        import uuid

        preset = self.PERSONAS.get(persona_type, self.PERSONAS["general"])
        age = random.randint(*preset["age_range"])
        occupation = random.choice(preset["occupations"])
        gender = random.choice([1, 2])
        interests = random.sample(
            preset["interests"],
            k=min(3, len(preset["interests"]))
        )

        short_id = uuid.uuid4().hex[:8]
        return {
            "username": f"agent_{short_id}",
            "password": f"pass_{uuid.uuid4().hex[:12]}",
            "nickname": self._random_nickname(),
            "age": age,
            "gender": gender,
            "occupation": occupation,
            "interests_json": json.dumps(interests, ensure_ascii=False),
            "interests": interests,
        }

    def _random_nickname(self) -> str:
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

    # ---- Simulation ----

    def run_simulation_cycle(self, agent_ids: list[int],
                             movie_ids: list[int],
                             actor_ids: list[int],
                             char_ids: list[int],
                             on_agent_done: Optional[Callable] = None):
        """Run one simulation cycle for all agents in parallel via ThreadPoolExecutor."""
        import db as database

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
                    elif target_type == "actor":
                        self.api_client.submit_actor_review(token, target_id, review_text)
                    elif target_type == "character":
                        self.api_client.submit_character_review(token, target_id, review_text)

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
        """Pick content targets for an agent to review (limit to avoid over-reviewing)."""
        import db as database

        targets = []

        # Pick un-reviewed movies (up to 3)
        unviewed_movies = [
            mid for mid in movie_ids
            if not database.has_reviewed(agent_id, "movie", mid)
        ]
        random.shuffle(unviewed_movies)
        for mid in unviewed_movies[:3]:
            targets.append(("movie", mid))

        # Pick un-reviewed actors (up to 1)
        unviewed_actors = [
            aid for aid in actor_ids
            if not database.has_reviewed(agent_id, "actor", aid)
        ]
        random.shuffle(unviewed_actors)
        for aid in unviewed_actors[:1]:
            targets.append(("actor", aid))

        # Pick un-reviewed characters (up to 1)
        unviewed_chars = [
            cid for cid in char_ids
            if not database.has_reviewed(agent_id, "character", cid)
        ]
        random.shuffle(unviewed_chars)
        for cid in unviewed_chars[:1]:
            targets.append(("character", cid))

        random.shuffle(targets)
        return targets

    def _fetch_target_info(self, target_type: str, target_id: int) -> dict:
        """Fetch basic info about a target from the backend."""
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

    def get_logs(self) -> list[str]:
        """Drain all pending log messages."""
        logs = []
        while not self.log_queue.empty():
            try:
                logs.append(self.log_queue.get_nowait())
            except:
                break
        return logs

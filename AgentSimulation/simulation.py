"""Movie-page loading and Qt orchestration for repeated simulation cycles."""

import random
from threading import Thread
from typing import Callable

from PySide6.QtCore import QObject, QTimer, Signal, Slot

import db
from agent_manager import AgentManager
from api_client import AgentApiClient

PAGE_SIZE = 100
DEFAULT_MOVIE_COUNT = 1500


def _items(response) -> list[dict]:
    if isinstance(response, dict):
        return response.get("items", [])
    return response if isinstance(response, list) else []


def load_movie_page(
    client: AgentApiClient, log: Callable[[str], None]
) -> tuple[list[int], dict[int, dict]]:
    """Sample one page. On failure fetch page one without populating the cache."""
    try:
        info = client.get_movies(page=1, size=1)
        total = DEFAULT_MOVIE_COUNT
        if isinstance(info, dict):
            total = info.get("total", info.get("totalElements", DEFAULT_MOVIE_COUNT))
        pages = max(1, (total + PAGE_SIZE - 1) // PAGE_SIZE)
        page = random.randint(1, pages)
        log(f"[SYSTEM] 探测到库中电影总数: {total}，本次随机拉取第 {page}/{pages} 页...")
        movies = _items(client.get_movies(page=page, size=PAGE_SIZE))
        cache = {movie["id"]: movie for movie in movies if "id" in movie}
    except Exception as error:
        log(f"[WARN] 动态随机分页失败: {error}，将降级拉取第 1 页。")
        movies = _items(client.get_movies(page=1, size=PAGE_SIZE))
        cache = {}

    return [movie["id"] for movie in movies if "id" in movie], cache


class SimulationLoop(QObject):
    """Sequence page loads, agent tasks, and pauses on the Qt event loop."""

    log = Signal(str)
    state_changed = Signal()
    no_agents = Signal()
    _loaded = Signal(int, object, object)
    _failed = Signal(int, str)

    def __init__(self, manager: AgentManager, parent=None):
        super().__init__(parent)
        self.manager = manager
        self.active = False
        self._generation = 0
        self._pause = QTimer(self)
        self._pause.setSingleShot(True)
        self._pause.timeout.connect(self._begin_cycle)
        self._loaded.connect(self._submit)
        self._failed.connect(self._fail)

    def start(self):
        """Start one loop, including the pauses between cycles."""
        if not self.active:
            self.active = True
            self._generation += 1
            self.state_changed.emit()
            self._begin_cycle()

    def stop(self):
        """Cancel the pending timer and ignore outstanding HTTP results."""
        self.active = False
        self._pause.stop()
        self.manager.shutdown()
        self.state_changed.emit()

    def _begin_cycle(self):
        if not self.active:
            return
        try:
            agent_ids = [agent["agent_id"] for agent in db.get_all_agents()]
        except Exception as error:
            self._fail(self._generation, str(error))
            return
        if not agent_ids:
            self.active = False
            self.state_changed.emit()
            self.no_agents.emit()
            return

        self.log.emit("[SYSTEM] 正在向后端拉取电影信息...")
        Thread(
            target=self._load,
            args=(self._generation, agent_ids),
            daemon=True,
        ).start()

    def _load(self, generation: int, agent_ids: list[int]):
        try:
            page = load_movie_page(self.manager.api_client, self.log.emit)
        except Exception as error:
            self._failed.emit(generation, str(error))
            return
        self._loaded.emit(generation, agent_ids, page)

    @Slot(int, str)
    def _fail(self, generation: int, message: str):
        if self.active and generation == self._generation:
            self.active = False
            self.log.emit(f"[ERROR] 开启仿真模拟失败: {message}")
            self.state_changed.emit()

    @Slot(int, object, object)
    def _submit(self, generation: int, agent_ids: list[int], page):
        # A previous request can finish after a stop and a new start.
        if not self.active or generation != self._generation:
            return
        movie_ids, self.manager.movie_cache = page
        if not movie_ids:
            self.log.emit("[ERROR] 本页无任何可用影视数据。")
            self.active = False
            self.state_changed.emit()
            return

        self.log.emit("[SYSTEM] 成功获取并过滤电影。启动多线程模拟评论...")
        try:
            self.manager.run_simulation_cycle(
                agent_ids=agent_ids,
                movie_ids=movie_ids,
                actor_ids=[],
                char_ids=[],
                on_agent_done=self._agent_done,
            )
        except Exception as error:
            self._fail(generation, str(error))

    def _agent_done(self, agent_id: int, stats: dict):
        self.log.emit(f"[INFO] 代理 #{agent_id} 模拟完成: 提交短评 {stats['reviews']} 条。")

    def poll(self):
        """Drain worker messages and schedule the next cycle exactly once."""
        for message in self.manager.get_logs():
            self.log.emit(message)
        if self.active and self.manager.finish_completed_cycle():
            self.log.emit("[SYSTEM] 本轮模拟已全部结束。即将自动开启下一轮评论模拟（等待 5 秒）...")
            self._pause.start(5000)

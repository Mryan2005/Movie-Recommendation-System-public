#!/usr/bin/env python3
"""Agent Simulation System — Fully Integrated PySide6 GUI.

Orchestrates AgentApiClient, DeepSeekClient, local SQLite DB, and AgentManager
into a complete virtual-user simulation workbench.
"""

from __future__ import annotations

import os
import sys
import threading
import time
from datetime import datetime
from typing import Optional

from PySide6.QtCore import Qt, QTimer
from PySide6.QtGui import QAction, QColor, QFont
from PySide6.QtWidgets import (
    QApplication,
    QComboBox,
    QFrame,
    QGroupBox,
    QHBoxLayout,
    QLabel,
    QListWidget,
    QListWidgetItem,
    QMainWindow,
    QMessageBox,
    QProgressBar,
    QPushButton,
    QSizePolicy,
    QSpinBox,
    QSplitter,
    QTextEdit,
    QVBoxLayout,
    QWidget,
)

# Import project modules
import db
from api_client import AgentApiClient, AgentApiError
from deepseek_client import DeepSeekClient
from agent_manager import AgentManager

# ---- Constants ----

PERSONA_PRESETS: dict[str, str] = {
    "general": "普通用户",
    "movie_geek": "电影发烧友",
    "anime_fan": "动漫爱好者",
    "casual_viewer": "休闲观众",
}

PERSONA_DESCRIPTIONS: dict[str, str] = {
    "general": "年龄18-60，各种职业，各类题材",
    "movie_geek": "年龄20-35，科技/创意职业，科幻悬疑动作",
    "anime_fan": "年龄16-30，学生/创作者，动漫二次元",
    "casual_viewer": "年龄25-55，稳定职业，剧情纪录片喜剧",
}

APP_STYLESHEET = """
QMainWindow {
    background-color: #f5f5f5;
}
QGroupBox {
    font-weight: bold;
    border: 1px solid #cccccc;
    border-radius: 6px;
    margin-top: 10px;
    padding-top: 10px;
}
QGroupBox::title {
    subcontrol-origin: margin;
    left: 10px;
    padding: 0 5px 0 5px;
}
QPushButton#btnStart {
    background-color: #27ae60;
    color: white;
    font-weight: bold;
    padding: 8px 20px;
    border-radius: 4px;
}
QPushButton#btnStart:hover {
    background-color: #2ecc71;
}
QPushButton#btnStart:disabled {
    background-color: #95a5a6;
}
QPushButton#btnStop {
    background-color: #e74c3c;
    color: white;
    font-weight: bold;
    padding: 8px 20px;
    border-radius: 4px;
}
QPushButton#btnStop:hover {
    background-color: #c0392b;
}
QPushButton#btnStop:disabled {
    background-color: #95a5a6;
}
QListWidget {
    border: 1px solid #ddd;
    border-radius: 4px;
    background: white;
}
QTextEdit {
    border: 1px solid #ddd;
    border-radius: 4px;
    background: white;
}
QPushButton {
    padding: 6px 14px;
    border-radius: 4px;
}
QLabel#statusLabel {
    padding: 4px 8px;
    border-radius: 4px;
}
"""


class SimulationWindow(QMainWindow):
    """Main application window for the Agent Simulation System."""

    def __init__(self) -> None:
        super().__init__()
        self.setWindowTitle("影视社区虚拟用户评论模拟系统 (Agent Simulation)")
        self.resize(1280, 820)
        self.setMinimumSize(900, 600)

        # Component instances (populated by _init_components)
        self.api_client: Optional[AgentApiClient] = None
        self.deepseek_client: Optional[DeepSeekClient] = None
        self.agent_manager: Optional[AgentManager] = None

        # State
        self.simulation_running = False
        self.content_cache: dict[str, list[dict]] = {
            "movies": [],
            "actors": [],
            "characters": [],
        }

        # UI references (created in _setup_ui)
        self.agent_list: Optional[QListWidget] = None
        self.detail_text: Optional[QTextEdit] = None
        self.log_text: Optional[QTextEdit] = None
        self.agent_count_spin: Optional[QSpinBox] = None
        self.persona_combo: Optional[QComboBox] = None
        self.btn_start: Optional[QPushButton] = None
        self.btn_stop: Optional[QPushButton] = None
        self.btn_add_agents: Optional[QPushButton] = None
        self.btn_clear_agents: Optional[QPushButton] = None
        self.status_label: Optional[QLabel] = None
        self.agent_count_label: Optional[QLabel] = None
        self.progress_bar: Optional[QProgressBar] = None

        # Timers
        self.log_poll_timer: Optional[QTimer] = None
        self.refresh_timer: Optional[QTimer] = None

        # Setup
        self._setup_menubar()
        self._setup_ui()
        self._setup_timers()
        self._init_components()
        self._apply_styles()
        self._refresh_agent_list()

        self._append_log("[SYSTEM] 影视社区虚拟用户评论模拟系统已启动")

    # ── Initialization ────────────────────────────────────────────────

    def _init_components(self) -> None:
        """Read environment variables and create API / DB / DeepSeek clients."""
        api_base_url = os.environ.get("API_BASE_URL", "http://localhost:8081")
        deepseek_key = os.environ.get("DEEPSEEK_API_KEY", "")

        # API client
        try:
            self.api_client = AgentApiClient(api_base_url)
            self._append_log(f"[OK] AgentApiClient 已初始化 (base={api_base_url})")
        except Exception as exc:
            self._append_log(f"[ERROR] AgentApiClient 初始化失败: {exc}")
            self.api_client = AgentApiClient(api_base_url)

        # DeepSeek client
        try:
            self.deepseek_client = DeepSeekClient(api_key=deepseek_key)
            if self.deepseek_client.is_available:
                self._append_log("[OK] DeepSeekClient 已初始化 (API Key 已配置)")
            else:
                self._append_log("[INFO] DeepSeekClient 已初始化 (使用本地模板，未配置 API Key)")
        except Exception as exc:
            self._append_log(f"[ERROR] DeepSeekClient 初始化失败: {exc}")
            self.deepseek_client = DeepSeekClient()

        # Database
        try:
            db.init_db()
            self._append_log(f"[OK] 本地数据库已初始化 (path={db.DB_PATH})")
        except Exception as exc:
            self._append_log(f"[ERROR] 数据库初始化失败: {exc}")

    def _setup_menubar(self) -> None:
        """Build the menu bar with File and Help menus."""
        menubar = self.menuBar()

        # File menu
        file_menu = menubar.addMenu("文件(&F)")

        refresh_action = QAction("刷新列表(&R)", self)
        refresh_action.triggered.connect(self._refresh_agent_list)
        file_menu.addAction(refresh_action)

        clear_log_action = QAction("清空日志(&L)", self)
        clear_log_action.triggered.connect(lambda: self.log_text.clear() if self.log_text else None)
        file_menu.addAction(clear_log_action)

        file_menu.addSeparator()

        exit_action = QAction("退出(&Q)", self)
        exit_action.triggered.connect(self.close)
        file_menu.addAction(exit_action)

        # Help menu
        help_menu = menubar.addMenu("帮助(&H)")

        about_action = QAction("关于(&A)", self)
        about_action.triggered.connect(self._show_about)
        help_menu.addAction(about_action)

    def _setup_ui(self) -> None:
        """Build the complete widget layout."""
        central = QWidget()
        self.setCentralWidget(central)

        main_layout = QVBoxLayout(central)
        main_layout.setContentsMargins(10, 10, 10, 10)
        main_layout.setSpacing(8)

        # ── Top: splitter (agent list | detail) ────────────────────────
        top_splitter = QSplitter(Qt.Horizontal)

        # -- Left panel: agent list --
        left_widget = QWidget()
        left_layout = QVBoxLayout(left_widget)
        left_layout.setContentsMargins(0, 0, 0, 0)
        left_layout.setSpacing(4)

        agent_list_label = QLabel("虚拟代理列表")
        agent_list_label.setFont(QFont("", 10, QFont.Weight.Bold))
        left_layout.addWidget(agent_list_label)

        self.agent_list = QListWidget()
        self.agent_list.setAlternatingRowColors(True)
        self.agent_list.currentRowChanged.connect(self._on_agent_selection_changed)
        left_layout.addWidget(self.agent_list)

        # Agent list buttons
        list_btn_layout = QHBoxLayout()
        self.btn_add_agents = QPushButton("+ 添加代理")
        self.btn_add_agents.clicked.connect(self._on_add_agents)
        list_btn_layout.addWidget(self.btn_add_agents)

        self.btn_clear_agents = QPushButton("清空代理")
        self.btn_clear_agents.clicked.connect(self._on_clear_agents)
        self.btn_clear_agents.setEnabled(False)
        list_btn_layout.addWidget(self.btn_clear_agents)
        left_layout.addLayout(list_btn_layout)

        self.agent_count_label = QLabel("代理数量: 0")
        left_layout.addWidget(self.agent_count_label)

        top_splitter.addWidget(left_widget)

        # -- Right panel: agent detail --
        right_widget = QWidget()
        right_layout = QVBoxLayout(right_widget)
        right_layout.setContentsMargins(0, 0, 0, 0)
        right_layout.setSpacing(4)

        detail_label = QLabel("代理详情")
        detail_label.setFont(QFont("", 10, QFont.Weight.Bold))
        right_layout.addWidget(detail_label)

        self.detail_text = QTextEdit()
        self.detail_text.setReadOnly(True)
        self.detail_text.setMaximumBlockCount(200)
        right_layout.addWidget(self.detail_text)

        top_splitter.addWidget(right_widget)
        top_splitter.setSizes([400, 500])

        main_layout.addWidget(top_splitter, stretch=3)

        # ── Middle: control panel ──────────────────────────────────────
        control_group = QGroupBox("模拟控制")
        control_layout = QVBoxLayout(control_group)
        control_layout.setSpacing(6)

        # Row 1: creation controls
        create_row = QHBoxLayout()
        create_row.addWidget(QLabel("新增数量:"))

        self.agent_count_spin = QSpinBox()
        self.agent_count_spin.setRange(1, 200)
        self.agent_count_spin.setValue(10)
        self.agent_count_spin.setSuffix(" 个")
        create_row.addWidget(self.agent_count_spin)

        create_row.addWidget(QLabel("人格类型:"))

        self.persona_combo = QComboBox()
        for key, label in PERSONA_PRESETS.items():
            desc = PERSONA_DESCRIPTIONS.get(key, "")
            self.persona_combo.addItem(f"{label} — {desc}", key)
        create_row.addWidget(self.persona_combo, stretch=1)

        control_layout.addLayout(create_row)

        # Row 2: simulation start / stop
        sim_row = QHBoxLayout()

        self.btn_start = QPushButton("▶ 开始模拟")
        self.btn_start.setObjectName("btnStart")
        self.btn_start.clicked.connect(self._on_start_simulation)
        self.btn_start.setEnabled(False)
        sim_row.addWidget(self.btn_start)

        self.btn_stop = QPushButton("⏹ 停止模拟")
        self.btn_stop.setObjectName("btnStop")
        self.btn_stop.clicked.connect(self._on_stop_simulation)
        self.btn_stop.setEnabled(False)
        sim_row.addWidget(self.btn_stop)

        sim_row.addStretch()

        self.status_label = QLabel("就绪")
        self.status_label.setObjectName("statusLabel")
        self.status_label.setStyleSheet(
            "background-color: #ecf0f1; padding: 4px 10px; border-radius: 4px;"
        )
        sim_row.addWidget(self.status_label)

        control_layout.addLayout(sim_row)

        # Row 3: progress bar
        self.progress_bar = QProgressBar()
        self.progress_bar.setRange(0, 100)
        self.progress_bar.setValue(0)
        self.progress_bar.setTextVisible(True)
        self.progress_bar.hide()
        control_layout.addWidget(self.progress_bar)

        main_layout.addWidget(control_group, stretch=0)

        # ── Bottom: log panel ──────────────────────────────────────────
        log_group = QGroupBox("运行日志")
        log_layout = QVBoxLayout(log_group)
        log_layout.setContentsMargins(4, 12, 4, 4)

        self.log_text = QTextEdit()
        self.log_text.setReadOnly(True)
        self.log_text.setFont(QFont("Consolas", 9))
        self.log_text.setMaximumBlockCount(1000)
        log_layout.addWidget(self.log_text)

        main_layout.addWidget(log_group, stretch=2)

    def _setup_timers(self) -> None:
        """Start polling timers for logs and agent list refresh."""
        self.log_poll_timer = QTimer(self)
        self.log_poll_timer.setInterval(500)
        self.log_poll_timer.timeout.connect(self._poll_logs)
        self.log_poll_timer.start()

        self.refresh_timer = QTimer(self)
        self.refresh_timer.setInterval(3000)
        self.refresh_timer.timeout.connect(self._on_refresh_timer)
        self.refresh_timer.start()

    def _apply_styles(self) -> None:
        """Set the application-wide stylesheet."""
        self.setStyleSheet(APP_STYLESHEET)

    # ── Component interaction helpers ─────────────────────────────────

    def _load_content(self) -> tuple[list[int], list[int], list[int],
                                       dict[int, str], dict[int, str], dict[int, str]]:
        """Fetch movies, actors, and characters from the backend.

        Caches full items in ``self.content_cache`` and returns the extracted
        integer ids along with title/name mappings for review generation.

        Returns:
            (movie_ids, actor_ids, char_ids,
             movie_titles, actor_titles, char_titles)
        """
        if not self.api_client:
            return [], [], [], {}, {}, {}

        try:
            movies = self.api_client.get_movies(page=1, size=20)
            self.content_cache["movies"] = movies if isinstance(movies, list) else []
        except AgentApiError as exc:
            self._append_log(f"[WARN] 获取电影列表失败: {exc}")
            self.content_cache["movies"] = []
        except Exception as exc:
            self._append_log(f"[ERROR] 获取电影列表异常: {exc}")
            self.content_cache["movies"] = []

        try:
            actors = self.api_client.get_actors(page=1, size=20)
            self.content_cache["actors"] = actors if isinstance(actors, list) else []
        except AgentApiError as exc:
            self._append_log(f"[WARN] 获取演员列表失败: {exc}")
            self.content_cache["actors"] = []
        except Exception as exc:
            self._append_log(f"[ERROR] 获取演员列表异常: {exc}")
            self.content_cache["actors"] = []

        try:
            chars = self.api_client.get_characters(page=1, size=20)
            self.content_cache["characters"] = chars if isinstance(chars, list) else []
        except AgentApiError as exc:
            self._append_log(f"[WARN] 获取角色列表失败: {exc}")
            self.content_cache["characters"] = []
        except Exception as exc:
            self._append_log(f"[ERROR] 获取角色列表异常: {exc}")
            self.content_cache["characters"] = []

        # Build title maps for meaningful review content
        movie_titles: dict[int, str] = {}
        for m in self.content_cache["movies"]:
            if isinstance(m, dict):
                mid = m.get("id")
                if mid:
                    movie_titles[mid] = m.get("title", f"电影_{mid}")

        actor_titles: dict[int, str] = {}
        for a in self.content_cache["actors"]:
            if isinstance(a, dict):
                aid = a.get("id")
                if aid:
                    actor_titles[aid] = a.get("name", f"演员_{aid}")

        char_titles: dict[int, str] = {}
        for c in self.content_cache["characters"]:
            if isinstance(c, dict):
                cid = c.get("id")
                if cid:
                    char_titles[cid] = c.get("name", f"角色_{cid}")

        movie_ids = list(movie_titles.keys())
        actor_ids = list(actor_titles.keys())
        char_ids = list(char_titles.keys())

        self._append_log(
            f"[INFO] 已加载内容: {len(movie_ids)} 电影, "
            f"{len(actor_ids)} 演员, {len(char_ids)} 角色"
        )

        return movie_ids, actor_ids, char_ids, movie_titles, actor_titles, char_titles

    def _refresh_agent_list(self) -> None:
        """Query the local DB and rebuild the agent list widget."""
        if not self.agent_list:
            return

        try:
            agents = db.get_all_agents()
        except Exception as exc:
            self._append_log(f"[ERROR] 查询代理列表失败: {exc}")
            return

        # Block signals while rebuilding
        self.agent_list.blockSignals(True)

        current_row = self.agent_list.currentRow()
        self.agent_list.clear()

        for agent in agents:
            review_count = db.get_review_count(agent.id)
            fav_count = db.get_favorite_count(agent.id)

            persona_label = PERSONA_PRESETS.get(agent.persona_type, agent.persona_type)
            if agent.is_logged_in:
                text = f"{agent.username} ({persona_label}) [{review_count}评/{fav_count}藏]"
            else:
                text = f"{agent.username} ({persona_label}) ⚠待登录"

            item = QListWidgetItem(text)
            item.setData(Qt.ItemDataRole.UserRole, agent.id)
            item.setToolTip(
                f"用户名: {agent.username}\n"
                f"昵称: {agent.nickname}\n"
                f"年龄: {agent.age}\n"
                f"人格: {persona_label}\n"
                f"评价: {review_count} | 收藏: {fav_count}\n"
                f"登录: {'是' if agent.is_logged_in else '否'}"
            )

            if agent.is_logged_in:
                item.setForeground(QColor("#2c3e50"))
            else:
                item.setForeground(QColor("#95a5a6"))

            self.agent_list.addItem(item)

        # Restore selection
        if 0 <= current_row < self.agent_list.count():
            self.agent_list.setCurrentRow(current_row)

        self.agent_list.blockSignals(False)

        # Update count and button states
        count = len(agents)
        self.agent_count_label.setText(f"代理数量: {count}")
        self.btn_clear_agents.setEnabled(count > 0)
        self.btn_start.setEnabled(count > 0 and not self.simulation_running)

    def _poll_logs(self) -> None:
        """Drain the AgentManager log queue into the log widget (called by QTimer)."""
        if not self.agent_manager or not self.log_text:
            return
        try:
            logs = self.agent_manager.get_logs()
        except Exception:
            return

        for line in logs:
            self._append_log(line)

    # ── Slot handlers ─────────────────────────────────────────────────

    def _on_add_agents(self) -> None:
        """Create and register new agents based on the current UI settings."""
        if not self.api_client:
            QMessageBox.warning(self, "警告", "API 客户端未初始化，无法注册代理")
            return

        count = self.agent_count_spin.value() if self.agent_count_spin else 10
        persona_key = self.persona_combo.currentData() if self.persona_combo else "general"

        if self.agent_manager is None:
            self.agent_manager = AgentManager(self.api_client, self.deepseek_client)

        self._append_log(f"[INFO] 开始创建 {count} 个 {PERSONA_PRESETS.get(persona_key, persona_key)} 类型代理...")

        # Show progress bar
        if self.progress_bar:
            self.progress_bar.setRange(0, 0)  # Indeterminate
            self.progress_bar.show()

        self.btn_add_agents.setEnabled(False)
        self.btn_clear_agents.setEnabled(False)

        def worker() -> None:
            try:
                created = self.agent_manager.create_and_register_agents(count, persona_key)
                self._append_log(f"[INFO] 创建完成: 成功 {created}/{count} 个")
            except Exception as exc:
                self._append_log(f"[ERROR] 创建代理过程异常: {exc}")
            finally:
                # Schedule UI update back on the main thread
                QTimer.singleShot(0, self._on_add_agents_done)

        threading.Thread(target=worker, daemon=True).start()

    def _on_add_agents_done(self) -> None:
        """Called after agent creation completes (on the main thread)."""
        if self.progress_bar:
            self.progress_bar.hide()
        if self.btn_add_agents:
            self.btn_add_agents.setEnabled(True)
        self._refresh_agent_list()

    def _on_clear_agents(self) -> None:
        """Delete all agents after confirmation."""
        reply = QMessageBox.question(
            self,
            "确认清空",
            "确定要清空所有虚拟代理吗？\n此操作不可撤销！",
            QMessageBox.StandardButton.Yes | QMessageBox.StandardButton.No,
            QMessageBox.StandardButton.No,
        )
        if reply != QMessageBox.StandardButton.Yes:
            return

        try:
            db.clear_all_agents()
            self._append_log("[INFO] 已清空所有代理")
            self._refresh_agent_list()
            if self.detail_text:
                self.detail_text.clear()
        except Exception as exc:
            self._append_log(f"[ERROR] 清空代理失败: {exc}")

    def _on_start_simulation(self) -> None:
        """Start the simulation: load content, create manager, run cycle."""
        if not self.api_client:
            QMessageBox.warning(self, "警告", "API 客户端未初始化")
            return

        # Check backend connectivity
        try:
            self.api_client.get_movies(page=1, size=1)
        except AgentApiError as exc:
            self._append_log(f"[WARN] 后端连接测试失败: {exc}")
            QMessageBox.warning(
                self,
                "后端未响应",
                f"无法连接到后端 API ({self.api_client.base_url})。\n\n"
                f"错误: {exc}\n\n"
                "请确认 Java 后端已启动。模拟将继续但可能部分功能不可用。",
            )
        except Exception as exc:
            self._append_log(f"[WARN] 后端连接异常: {exc}")

        # Load content
        self._append_log("[INFO] 正在加载内容列表...")
        movie_ids, actor_ids, char_ids, movie_titles, actor_titles, char_titles = self._load_content()

        total_items = len(movie_ids) + len(actor_ids) + len(char_ids)
        if total_items == 0:
            self._append_log("[WARN] 未加载到任何内容，模拟可能没有可操作的对象")
            reply = QMessageBox.question(
                self,
                "无内容数据",
                "未加载到电影/演员/角色数据，是否继续？",
                QMessageBox.StandardButton.Yes | QMessageBox.StandardButton.No,
                QMessageBox.StandardButton.No,
            )
            if reply != QMessageBox.StandardButton.Yes:
                return

        # Get agent IDs from the list or all agents from DB
        selected_ids: list[int] = []
        if self.agent_list:
            current_item = self.agent_list.currentItem()
            if current_item:
                agent_id = current_item.data(Qt.ItemDataRole.UserRole)
                if agent_id:
                    selected_ids = [agent_id]

        if not selected_ids:
            agents = db.get_all_agents()
            selected_ids = [a.id for a in agents if a.id]

        if not selected_ids:
            self._append_log("[WARN] 没有可用的代理")
            return

        # Create AgentManager if needed
        if self.agent_manager is None:
            self.agent_manager = AgentManager(self.api_client, self.deepseek_client)

        # Update UI state
        self.simulation_running = True
        if self.btn_start:
            self.btn_start.setEnabled(False)
        if self.btn_stop:
            self.btn_stop.setEnabled(True)
        if self.status_label:
            self.status_label.setText("模拟运行中...")
            self.status_label.setStyleSheet(
                "background-color: #27ae60; color: white; padding: 4px 10px; border-radius: 4px;"
            )

        # Start the simulation in a background thread
        self._append_log(
            f"[START] 模拟开始 — {len(selected_ids)} 个代理, "
            f"{len(movie_ids)} 电影, {len(actor_ids)} 演员, {len(char_ids)} 角色"
        )

        def worker() -> None:
            try:
                self.agent_manager.run_simulation_cycle(
                    selected_ids, movie_ids, actor_ids, char_ids,
                    movie_titles=movie_titles,
                    actor_titles=actor_titles,
                    char_titles=char_titles,
                )
            except Exception as exc:
                self._append_log(f"[ERROR] 模拟运行异常: {exc}")
            finally:
                QTimer.singleShot(0, self._on_simulation_done)

        threading.Thread(target=worker, daemon=True).start()

    def _on_simulation_done(self) -> None:
        """Called on the main thread when the simulation cycle finishes."""
        self.simulation_running = False
        if self.btn_start:
            self.btn_start.setEnabled(True)
        if self.btn_stop:
            self.btn_stop.setEnabled(False)
        if self.status_label:
            self.status_label.setText("模拟已完成")
            self.status_label.setStyleSheet(
                "background-color: #3498db; color: white; padding: 4px 10px; border-radius: 4px;"
            )
        self._append_log("[DONE] 模拟循环已结束")
        self._refresh_agent_list()

    def _on_stop_simulation(self) -> None:
        """Stop the running simulation."""
        if self.agent_manager:
            self.agent_manager.shutdown()

        self.simulation_running = False
        if self.btn_start:
            self.btn_start.setEnabled(True)
        if self.btn_stop:
            self.btn_stop.setEnabled(False)
        if self.status_label:
            self.status_label.setText("已停止")
            self.status_label.setStyleSheet(
                "background-color: #e74c3c; color: white; padding: 4px 10px; border-radius: 4px;"
            )

        self._append_log("[STOP] 模拟已停止")

    def _on_agent_selection_changed(self, row: int) -> None:
        """Display agent details when the user selects an agent in the list."""
        if row < 0 or not self.agent_list:
            return

        item = self.agent_list.item(row)
        if not item:
            return

        agent_id = item.data(Qt.ItemDataRole.UserRole)
        if agent_id:
            self._show_agent_detail(agent_id)

    def _show_agent_detail(self, agent_id: int) -> None:
        """Populate the detail panel with comprehensive agent info and stats."""
        try:
            agent = db.get_agent(agent_id)
        except Exception:
            return

        if not agent or not self.detail_text:
            return

        # Gather statistics
        review_counts = db.get_reviews_by_type_count(agent.id)
        total_reviews = db.get_review_count(agent.id)
        fav_count = db.get_favorite_count(agent.id)

        movie_reviews = review_counts.get("movie", 0)
        actor_reviews = review_counts.get("actor", 0)
        char_reviews = review_counts.get("character", 0)

        sex_label = {0: "未指定", 1: "男", 2: "女"}.get(agent.sex, "未知")
        persona_label = PERSONA_PRESETS.get(agent.persona_type, agent.persona_type)

        html = f"""
        <h3>代理详情</h3>
        <table>
        <tr><td><b>用户名:</b></td><td>{agent.username}</td></tr>
        <tr><td><b>昵称:</b></td><td>{agent.nickname}</td></tr>
        <tr><td><b>邮箱:</b></td><td>{agent.email}</td></tr>
        <tr><td><b>年龄:</b></td><td>{agent.age}</td></tr>
        <tr><td><b>性别:</b></td><td>{sex_label}</td></tr>
        <tr><td><b>职业:</b></td><td>{agent.occupation}</td></tr>
        <tr><td><b>兴趣:</b></td><td>{agent.interests}</td></tr>
        <tr><td><b>人格类型:</b></td><td>{persona_label}</td></tr>
        <tr><td><b>登录状态:</b></td><td>{'已登录' if agent.is_logged_in else '未登录'}</td></tr>
        <tr><td><b>后端用户ID:</b></td><td>{agent.db_user_id or 'N/A'}</td></tr>
        </table>
        <hr>
        <h4>统计</h4>
        <table>
        <tr><td><b>电影评价:</b></td><td>{movie_reviews}</td></tr>
        <tr><td><b>演员评价:</b></td><td>{actor_reviews}</td></tr>
        <tr><td><b>角色评价:</b></td><td>{char_reviews}</td></tr>
        <tr><td><b>评价总数:</b></td><td>{total_reviews}</td></tr>
        <tr><td><b>收藏数量:</b></td><td>{fav_count}</td></tr>
        </table>
        """

        # Add recent reviews if any
        if total_reviews > 0:
            html += "<hr><h4>最近评价</h4><ul>"
            try:
                rows = db.get_recent_reviews(agent.id, limit=5)
                for r in rows:
                    ct = {"movie": "电影", "actor": "演员", "character": "角色"}.get(
                        r["content_type"], r["content_type"]
                    )
                    html += (
                        f"<li><b>{ct}</b> 《{r['content_title']}》"
                        f" — {r['rating']}分<br>"
                        f"<small>{r['rationale'][:80]}...</small></li>"
                    )
                html += "</ul>"
            except Exception:
                pass

        self.detail_text.setHtml(html)

    def _on_refresh_timer(self) -> None:
        """Called by the 3-second refresh timer to update agent list."""
        self._refresh_agent_list()

    def _append_log(self, message: str) -> None:
        """Add a timestamped log line to the log widget."""
        if not self.log_text:
            return

        timestamp = datetime.now().strftime("%H:%M:%S")
        formatted = f"[{timestamp}] {message}"

        self.log_text.append(formatted)

        # Auto-scroll to bottom
        scrollbar = self.log_text.verticalScrollBar()
        if scrollbar:
            scrollbar.setValue(scrollbar.maximum())

    def _show_about(self) -> None:
        """Display the About dialog."""
        QMessageBox.about(
            self,
            "关于",
            "影视社区虚拟用户评论模拟系统 (Agent Simulation)\n\n"
            "版本: 1.0.0\n\n"
            "使用 PySide6 构建，集成 DeepSeek AI 评论生成。\n"
            "可创建虚拟用户并自动生成电影社区评价内容。",
        )

    # ── Close event ───────────────────────────────────────────────────

    def closeEvent(self, event) -> None:  # type: ignore[no-untyped-def]
        """Ensure the agent manager is shut down before closing."""
        if self.agent_manager:
            self._append_log("[SYSTEM] 正在关闭 AgentManager...")
            self.agent_manager.shutdown()

        if self.log_poll_timer:
            self.log_poll_timer.stop()
        if self.refresh_timer:
            self.refresh_timer.stop()

        self._append_log("[SYSTEM] 程序退出")
        event.accept()


# ── Entry point ──────────────────────────────────────────────────────

def main() -> None:
    """Application entry point."""
    app = QApplication(sys.argv)
    app.setApplicationName("AgentSimulation")
    app.setOrganizationName("MovieRecSys")

    window = SimulationWindow()
    window.show()

    sys.exit(app.exec())


if __name__ == "__main__":
    main()

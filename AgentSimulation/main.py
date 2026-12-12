"""Qt entry point for the movie recommendation simulator."""

import json
import os
import sys
import threading
from datetime import datetime

from PySide6.QtCore import QSignalBlocker, Qt, QTimer, Signal, Slot
from PySide6.QtGui import QAction, QFont
from PySide6.QtWidgets import (
    QApplication,
    QComboBox,
    QDialog,
    QFrame,
    QHBoxLayout,
    QLabel,
    QListWidget,
    QListWidgetItem,
    QMainWindow,
    QMenu,
    QMessageBox,
    QPushButton,
    QSpinBox,
    QSplitter,
    QTextEdit,
    QVBoxLayout,
    QWidget,
)

import db
from agent_manager import AgentManager
from api_client import AgentApiClient
from deepseek_client import DeepSeekClient
from dialogs import CustomAgentDialog, PersonaManagerDialog
from simulation import SimulationLoop


class SimulationWindow(QMainWindow):
    """Display agents, route management actions, and show simulation progress."""

    log_message = Signal(str)
    refresh_requested = Signal()
    deletion_failed = Signal(str)

    def __init__(self):
        super().__init__()
        self.setWindowTitle("影视社区虚拟用户评论模拟系统 (Agent Simulation)")
        self.resize(1280, 820)
        self.setMinimumSize(900, 600)

        self.log_message.connect(self._append_log)
        self.refresh_requested.connect(self._refresh_agent_list)
        self.deletion_failed.connect(self._show_deletion_error)

        self._setup_menubar()
        self._setup_ui()
        self._init_database()
        self._init_components()
        self._setup_timers()
        self._apply_styles()

    def _init_components(self):
        api_key = os.environ.get("DEEPSEEK_API_KEY", "")
        if not api_key:
            self._log("[WARN] 未检测到 DEEPSEEK_API_KEY 环境变量，系统将使用本地预设的简单评语。")

        self.api_client = AgentApiClient("http://localhost:8081")
        self.deepseek_client = DeepSeekClient(api_key=api_key)
        self.agent_manager = AgentManager(self.api_client, self.deepseek_client, max_workers=20)
        self.simulation = SimulationLoop(self.agent_manager, self)
        self.simulation.log.connect(self._append_log)
        self.simulation.state_changed.connect(self._update_ui_states)
        self.simulation.no_agents.connect(self._warn_no_agents)
        self.start_btn.clicked.connect(self.simulation.start)
        self._log("[SYSTEM] API 客户端与代理生命周期管理器实例化成功。")
        self._refresh_agent_list()
        self._refresh_persona_combo()

    def _init_database(self):
        try:
            db.init_db()
            self.db_initialized = True
            self._log("[SYSTEM] 本地数据库加载成功。")
        except Exception as e:
            self._log(f"[ERROR] 数据库初始化失败: {e}")

    def _setup_menubar(self):
        menubar = self.menuBar()
        file_menu = menubar.addMenu("文件(&F)")
        exit_action = QAction("退出(&Q)", self)
        exit_action.setShortcut("Ctrl+Q")
        exit_action.triggered.connect(self.close)
        file_menu.addAction(exit_action)

        help_menu = menubar.addMenu("帮助(&H)")
        about_action = QAction("关于(&A)", self)
        about_action.triggered.connect(self._show_about)
        help_menu.addAction(about_action)

    def _show_about(self):
        QMessageBox.about(
            self,
            "关于 Agent Simulation",
            "影视社区虚拟用户评论模拟系统\n\n使用 DeepSeek API 生成自然语言评论\n通过 Agent API 与后端交互\n\n版本 1.0.0",
        )

    def _setup_ui(self):
        central = QWidget()
        self.setCentralWidget(central)
        root_layout = QHBoxLayout(central)
        root_layout.setContentsMargins(8, 8, 8, 8)

        main_splitter = QSplitter(Qt.Horizontal)
        root_layout.addWidget(main_splitter)

        left_panel = self._build_left_panel()
        main_splitter.addWidget(left_panel)

        right_splitter = QSplitter(Qt.Vertical)
        main_splitter.addWidget(right_splitter)

        detail_panel = self._build_detail_panel()
        right_splitter.addWidget(detail_panel)

        control_panel = self._build_control_panel()
        right_splitter.addWidget(control_panel)

        log_panel = self._build_log_panel()
        right_splitter.addWidget(log_panel)

        main_splitter.setSizes([280, 1000])
        right_splitter.setSizes([200, 180, 400])

    def _build_left_panel(self) -> QWidget:
        panel = QWidget()
        layout = QVBoxLayout(panel)
        layout.setContentsMargins(4, 4, 4, 4)

        header = QLabel("🤖 Agent 列表")
        header.setFont(QFont("", 13, QFont.Bold))
        layout.addWidget(header)

        self.agent_list = QListWidget()
        self.agent_list.setAlternatingRowColors(True)
        self.agent_list.setContextMenuPolicy(Qt.CustomContextMenu)
        self.agent_list.customContextMenuRequested.connect(self._on_agent_context_menu)
        self.agent_list.currentRowChanged.connect(self._on_agent_selected)
        layout.addWidget(self.agent_list, 1)

        # Row 1: Add / Custom buttons
        btn_layout = QHBoxLayout()
        self.add_btn = QPushButton("➕ 添加 Agent")
        self.add_btn.clicked.connect(self._on_add_agents)
        btn_layout.addWidget(self.add_btn)

        self.custom_agent_btn = QPushButton("✏️ 自定义")
        self.custom_agent_btn.clicked.connect(self._on_custom_agent)
        btn_layout.addWidget(self.custom_agent_btn)
        layout.addLayout(btn_layout)

        # Row 2: Manage personas / Delete / Clear
        btn_layout2 = QHBoxLayout()
        self.manage_persona_btn = QPushButton("🗂 模板管理")
        self.manage_persona_btn.clicked.connect(self._on_manage_personas)
        btn_layout2.addWidget(self.manage_persona_btn)

        self.delete_agent_btn = QPushButton("🗑 删除")
        self.delete_agent_btn.clicked.connect(self._on_delete_selected_agent)
        self.delete_agent_btn.setEnabled(False)
        btn_layout2.addWidget(self.delete_agent_btn)

        self.clear_btn = QPushButton("🗑 清空")
        self.clear_btn.clicked.connect(self._on_clear_agents)
        self.clear_btn.setEnabled(False)
        btn_layout2.addWidget(self.clear_btn)
        layout.addLayout(btn_layout2)

        self.agent_count_label = QLabel("共 0 个 Agent")
        self.agent_count_label.setStyleSheet("color: #94a3b8; font-size: 12px;")
        layout.addWidget(self.agent_count_label)
        return panel

    def _build_detail_panel(self) -> QWidget:
        panel = QWidget()
        layout = QVBoxLayout(panel)
        layout.setContentsMargins(4, 4, 4, 4)

        header = QLabel("📋 Agent 详情")
        header.setFont(QFont("", 13, QFont.Bold))
        layout.addWidget(header)

        self.detail_text = QTextEdit()
        self.detail_text.setReadOnly(True)
        self.detail_text.setPlaceholderText("选择左侧 Agent 查看详情")
        layout.addWidget(self.detail_text, 1)
        return panel

    def _build_control_panel(self) -> QWidget:
        panel = QWidget()
        layout = QVBoxLayout(panel)
        layout.setContentsMargins(4, 4, 4, 4)

        header = QLabel("🎮 控制面板")
        header.setFont(QFont("", 13, QFont.Bold))
        layout.addWidget(header)

        count_layout = QHBoxLayout()
        count_layout.addWidget(QLabel("Agent 数量:"))
        self.agent_count_spin = QSpinBox()
        self.agent_count_spin.setRange(1, 100)
        self.agent_count_spin.setValue(5)
        count_layout.addWidget(self.agent_count_spin)
        count_layout.addStretch()
        layout.addLayout(count_layout)

        persona_layout = QHBoxLayout()
        persona_layout.addWidget(QLabel("人设模板:"))
        self.persona_combo = QComboBox()
        persona_layout.addWidget(self.persona_combo, 1)
        layout.addLayout(persona_layout)

        sep = QFrame()
        sep.setFrameShape(QFrame.HLine)
        sep.setFrameShadow(QFrame.Sunken)
        layout.addWidget(sep)

        self.start_btn = QPushButton("▶ 开始运行")
        self.start_btn.setFont(QFont("", 11, QFont.Bold))
        self.start_btn.setMinimumHeight(36)
        self.start_btn.setEnabled(False)
        layout.addWidget(self.start_btn)

        self.stop_btn = QPushButton("⏹ 停止")
        self.stop_btn.setMinimumHeight(32)
        self.stop_btn.clicked.connect(self._on_stop_simulation)
        self.stop_btn.setEnabled(False)
        layout.addWidget(self.stop_btn)

        self.status_label = QLabel("状态: 就绪")
        self.status_label.setStyleSheet("color: #64748b; font-size: 12px; margin-top: 4px;")
        layout.addWidget(self.status_label)

        layout.addStretch()
        return panel

    def _build_log_panel(self) -> QWidget:
        panel = QWidget()
        layout = QVBoxLayout(panel)
        layout.setContentsMargins(4, 4, 4, 4)

        header_layout = QHBoxLayout()
        header = QLabel("📜 运行日志")
        header.setFont(QFont("", 13, QFont.Bold))
        header_layout.addWidget(header)
        header_layout.addStretch()

        clear_log_btn = QPushButton("清空")
        clear_log_btn.setFixedWidth(60)
        clear_log_btn.clicked.connect(self._on_clear_logs)
        header_layout.addWidget(clear_log_btn)
        layout.addLayout(header_layout)

        self.log_text = QTextEdit()
        self.log_text.setReadOnly(True)
        self.log_text.setFont(QFont("Consolas", 10))
        self.log_text.setPlaceholderText("运行日志将显示在这里...")
        layout.addWidget(self.log_text, 1)
        return panel

    def _setup_timers(self):
        self.log_timer = QTimer(self)
        self.log_timer.timeout.connect(self.simulation.poll)
        self.log_timer.start(500)

        self.refresh_timer = QTimer(self)
        self.refresh_timer.timeout.connect(self._refresh_agent_list)
        self.refresh_timer.start(3000)

    def _warn_no_agents(self):
        QMessageBox.warning(self, "警告", "本地没有可用的 Agent，请先添加 Agent！")

    def _update_ui_states(self):
        """Keep controls locked during both worker execution and the pause."""
        active = self.simulation.active
        can_run = not active and self.agent_list.count() > 0
        self.start_btn.setEnabled(can_run)
        self.stop_btn.setEnabled(active)
        self.clear_btn.setEnabled(can_run)
        self.delete_agent_btn.setEnabled(can_run and self.agent_list.currentRow() >= 0)
        for widget in (
            self.add_btn,
            self.custom_agent_btn,
            self.agent_count_spin,
            self.persona_combo,
        ):
            widget.setEnabled(not active)
        self.status_label.setText("状态: 模拟循环运行中..." if active else "状态: 就绪")

    def _on_add_agents(self):
        count = self.agent_count_spin.value()
        persona_type = self.persona_combo.currentData()
        self._log(f"[ACTION] 启动后台线程注册 {count} 个人设为 '{persona_type}' 的 Agent...")

        # 异步注册，防止主线程 UI 卡死
        def worker():
            try:
                agent_ids = self.agent_manager.create_and_register_agents(count, persona_type)
                self._log(f"[SUCCESS] 成功在后端注册并存储了 {len(agent_ids)} 个 Agents。")
                self.refresh_requested.emit()
            except Exception as e:
                self._log(f"[ERROR] 注册代理失败: {e}")

        threading.Thread(target=worker, daemon=True).start()

    def _on_clear_agents(self):
        reply = QMessageBox.question(
            self,
            "确认清空",
            "确定要清空本地所有 Agent 及历史记录吗？",
            QMessageBox.Yes | QMessageBox.No,
            QMessageBox.No,
        )
        if reply == QMessageBox.Yes:
            try:
                db.clear_all_agents()
                self._log("[SYSTEM] 已成功清空本地所有 Agent 数据。")
                self._refresh_agent_list()
            except Exception as e:
                self._log(f"[ERROR] 清空失败: {e}")

    def _on_custom_agent(self):
        """Open dialog to create a single custom Agent."""
        if self.simulation.active:
            return
        self._open_agent_dialog()

    def _open_agent_dialog(self, agent: dict | None = None):
        dialog = CustomAgentDialog(self.agent_manager, self, agent_data=agent)
        if dialog.exec() == QDialog.Accepted:
            QTimer.singleShot(100, self._refresh_agent_list)
            QTimer.singleShot(100, self._refresh_persona_combo)

    def _on_manage_personas(self):
        """Open dialog to manage custom persona templates."""
        dialog = PersonaManagerDialog(self)
        if dialog.exec() == QDialog.Accepted:
            QTimer.singleShot(100, self._refresh_persona_combo)

    def _on_delete_selected_agent(self):
        """Delete the currently selected agent. Remote first, then local."""
        item = self.agent_list.currentItem()
        if not item:
            return
        agent_id = item.data(Qt.UserRole)
        agent_info = db.get_agent(agent_id)
        label = (
            f"{agent_info.get('username', '?')} ({agent_info.get('nickname', '?')})"
            if agent_info
            else f"#{agent_id}"
        )

        reply = QMessageBox.question(
            self,
            "确认删除",
            f"确定要删除 Agent「{label}」吗？\n\n该操作将先在远端删除，确认成功后再删除本地记录。",
            QMessageBox.Yes | QMessageBox.No,
            QMessageBox.No,
        )
        if reply != QMessageBox.Yes:
            return

        def worker():
            token = agent_info.get("token", "") if agent_info else ""
            if token:
                try:
                    self.api_client.delete_user(token)
                    self._log(f"[DELETE] Agent #{agent_id} 远端账号已注销")
                except Exception as error:
                    self._log(f"[ERROR] Agent #{agent_id} 远端删除失败: {error}")
                    self.deletion_failed.emit(str(error))
                    return
            else:
                self._log(f"[DELETE] Agent #{agent_id} 无 token，跳过远端删除")

            try:
                db.delete_agent(agent_id)
                self._log(f"[SYSTEM] 已删除本地 Agent: {label}")
                self.refresh_requested.emit()
            except Exception as error:
                self._log(f"[ERROR] 删除 Agent 失败: {error}")

        threading.Thread(target=worker, daemon=True).start()

    @Slot(str)
    def _show_deletion_error(self, error: str):
        QMessageBox.critical(self, "删除失败", f"远端删除失败，本地未做任何更改：\n{error}")

    def _on_edit_agent(self):
        """Open edit dialog for selected agent."""
        item = self.agent_list.currentItem()
        if not item:
            QMessageBox.warning(self, "提示", "请先选择要编辑的 Agent。")
            return
        agent_id = item.data(Qt.UserRole)
        agent = db.get_agent(agent_id)
        if not agent:
            QMessageBox.warning(self, "提示", f"Agent #{agent_id} 未找到。")
            return

        self._open_agent_dialog(agent)

    def _on_sync_agent(self):
        """Sync selected agent's profile to the JavaBackend."""
        item = self.agent_list.currentItem()
        if not item:
            QMessageBox.warning(self, "提示", "请先选择要同步的 Agent。")
            return
        agent_id = item.data(Qt.UserRole)

        def worker():
            try:
                ok = self.agent_manager.sync_agent_to_backend(agent_id)
                if ok:
                    self._log(f"[SYNC] Agent #{agent_id} 信息同步成功！")
                else:
                    self._log(f"[SYNC] Agent #{agent_id} 同步失败，查看日志了解详情。")
                self.refresh_requested.emit()
            except Exception as e:
                self._log(f"[SYNC] Agent #{agent_id} 同步异常: {e}")

        self._log(f"[SYNC] 开始同步 Agent #{agent_id} 到后端...")
        threading.Thread(target=worker, daemon=True).start()

    def _on_clear_agent_reviews(self):
        """Clear all reviews for selected agent (local + backend)."""
        item = self.agent_list.currentItem()
        if not item:
            QMessageBox.warning(self, "提示", "请先选择 Agent。")
            return
        agent_id = item.data(Qt.UserRole)
        agent_info = db.get_agent(agent_id)
        label = (
            f"{agent_info.get('username', '?')} ({agent_info.get('nickname', '?')})"
            if agent_info
            else f"#{agent_id}"
        )

        reply = QMessageBox.question(
            self,
            "确认清空评论",
            f"确定要清空 Agent「{label}」的所有评论和收藏吗？\n\n"
            f"该操作将同时清除本地记录和后端数据库中的评论数据，不可恢复！",
            QMessageBox.Yes | QMessageBox.No,
            QMessageBox.No,
        )
        if reply != QMessageBox.Yes:
            return

        def worker():
            try:
                result = self.agent_manager.clear_agent_reviews(agent_id)
                self._log(
                    f"[CLEAR] Agent #{agent_id} 评论已清空: "
                    f"本地 {result.get('local_removed', 0)} 条, "
                    f"后端 {result.get('backend_removed', 0)} 条"
                )
                self.refresh_requested.emit()
            except Exception as e:
                self._log(f"[CLEAR] Agent #{agent_id} 清空评论失败: {e}")

        self._log(f"[CLEAR] 开始清空 Agent #{agent_id} 的评论...")
        threading.Thread(target=worker, daemon=True).start()

    def _on_agent_context_menu(self, pos):
        """Right-click context menu on agent list."""
        item = self.agent_list.itemAt(pos)
        if not item:
            return

        menu = QMenu(self)
        detail_action = menu.addAction("📋 查看详情")
        menu.addSeparator()
        edit_action = menu.addAction("✏️ 编辑信息")
        sync_action = menu.addAction("🔄 同步到后端")
        menu.addSeparator()
        clear_reviews_action = menu.addAction("🧹 清空评论")
        menu.addSeparator()
        delete_action = menu.addAction("🗑 删除此 Agent")

        action = menu.exec(self.agent_list.mapToGlobal(pos))
        if action == detail_action:
            self._on_agent_selected(self.agent_list.row(item))
            return
        handlers = {
            delete_action: self._on_delete_selected_agent,
            edit_action: self._on_edit_agent,
            sync_action: self._on_sync_agent,
            clear_reviews_action: self._on_clear_agent_reviews,
        }
        if action in handlers:
            self.agent_list.setCurrentItem(item)
            handlers[action]()

    def _refresh_persona_combo(self):
        """Reload persona combo: built-in presets + separator + custom templates."""
        with QSignalBlocker(self.persona_combo):
            self.persona_combo.clear()
            for key, preset in AgentManager.PERSONAS.items():
                self.persona_combo.addItem(f"📦 {preset['label']} — {preset['description']}", key)

            try:
                customs = db.get_all_custom_personas()
            except Exception as error:
                self._log(f"[ERROR] 加载自定义模板失败: {error}")
                return
            if customs:
                self.persona_combo.insertSeparator(self.persona_combo.count())
            for persona in customs:
                name = persona.get("name", "")
                label = persona.get("label", name)
                desc = persona.get("description", "")
                display = f"✏️ {label}"
                if desc:
                    display += f" — {desc}"
                self.persona_combo.addItem(display, name)

    def _on_stop_simulation(self):
        self.simulation.stop()
        self._log("[SYSTEM] 已向模拟线程池发送强制停止指令。")

    def _on_agent_selected(self, row: int):
        item = self.agent_list.item(row)
        if item:
            agent_id = item.data(Qt.UserRole)
            self._show_agent_detail(agent_id)
        self._update_ui_states()

    def _on_clear_logs(self):
        self.log_text.clear()

    def _show_agent_detail(self, agent_id: int):
        try:
            agent = db.get_agent(agent_id)
            if not agent:
                self.detail_text.setPlainText(f"Agent #{agent_id} 未找到")
                return

            interests = []
            try:
                interests = json.loads(agent.get("interests_json", "[]"))
            except (json.JSONDecodeError, TypeError):
                pass

            review_count = db.get_review_count(agent_id)
            gender_str = {1: "男", 2: "女"}.get(agent.get("gender"), "保密")

            info = f"""🤖 Agent #{agent.get("agent_id", agent_id)}

📛 用户名: {agent.get("username", "—")}
📧 邮箱: {agent.get("email", "—") or "—"}
👤 昵称: {agent.get("nickname", "—")}
🎂 年龄: {agent.get("age", 0)} 岁
🚻 性别: {gender_str}
💼 职业: {agent.get("occupation", "—")}

⭐ 兴趣标签: {", ".join(interests) if interests else "—"}
🎬 喜欢的电影题材: {agent.get("favorite_genres", "—") or "—"}
🚫 不喜欢的电影题材: {agent.get("disliked_genres", "—") or "—"}

📊 统计:
  • 已提交评论: {review_count} 条
  • 状态: {"✅ 在线" if agent.get("token") else "⚫ 离线"}
"""
            self.detail_text.setPlainText(info)
        except Exception as e:
            self.detail_text.setPlainText(f"加载失败: {e}")

    @Slot()
    def _refresh_agent_list(self):
        """Refresh the contents without reacting to intermediate selection changes."""
        try:
            agents = db.get_all_agents()
            current_row = self.agent_list.currentRow()
            with QSignalBlocker(self.agent_list):
                self.agent_list.clear()
                for agent in agents:
                    agent_id = agent["agent_id"]
                    username = agent.get("username", f"agent_{agent_id}")
                    nickname = agent.get("nickname", "")
                    review_count = db.get_review_count(agent_id)
                    item = QListWidgetItem(f"{username}  ({nickname})  [{review_count}评]")
                    item.setData(Qt.UserRole, agent_id)
                    self.agent_list.addItem(item)

            if 0 <= current_row < self.agent_list.count():
                self.agent_list.setCurrentRow(current_row)
            self.agent_count_label.setText(f"共 {len(agents)} 个 Agent")
            self._update_ui_states()
        except Exception as error:
            self._log(f"[ERROR] 刷新 Agent 列表失败: {error}")

    def _log(self, message: str):
        self.log_message.emit(message)

    @Slot(str)
    def _append_log(self, message: str):
        timestamp = datetime.now().strftime("%H:%M:%S")
        self.log_text.append(f"[{timestamp}] {message}")

    def _apply_styles(self):
        self.setStyleSheet("""
            QMainWindow { background-color: #f8fafc; }
            QListWidget { border: 1px solid #e2e8f0; border-radius: 8px; background: #ffffff; padding: 4px; }
            QListWidget::item { padding: 6px 10px; border-radius: 4px; }
            QListWidget::item:selected { background: #3b82f6; color: white; }
            QListWidget::item:alternate { background: #f1f5f9; }
            QTextEdit { border: 1px solid #e2e8f0; border-radius: 8px; background: #ffffff; padding: 8px; }
            QPushButton { border: 1px solid #cbd5e1; border-radius: 6px; padding: 6px 14px; background: #ffffff; }
            QPushButton:hover { background: #f1f5f9; }
            QPushButton:pressed { background: #e2e8f0; }
            QPushButton:disabled { color: #94a3b8; background: #f8fafc; }
            QSpinBox, QComboBox { border: 1px solid #e2e8f0; border-radius: 6px; padding: 4px 8px; background: #ffffff; }
        """)

    def closeEvent(self, event):
        if self.agent_manager and self.agent_manager.is_running():
            reply = QMessageBox.question(
                self,
                "确认退出",
                "模拟正在运行中，确定要退出吗？",
                QMessageBox.Yes | QMessageBox.No,
                QMessageBox.No,
            )
            if reply == QMessageBox.No:
                event.ignore()
                return
        if self.simulation.active:
            self.simulation.stop()

        self.log_timer.stop()
        self.refresh_timer.stop()
        event.accept()


def main():
    """Launch the simulator as a desktop application."""
    app = QApplication(sys.argv)
    app.setApplicationName("AgentSimulation")
    window = SimulationWindow()
    window.show()
    sys.exit(app.exec())


if __name__ == "__main__":
    main()

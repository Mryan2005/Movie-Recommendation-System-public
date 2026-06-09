#!/usr/bin/env python3
"""Agent Simulation System — PySide6 GUI for managing virtual user agents."""

import sys
import json
from datetime import datetime

from PySide6.QtWidgets import (
    QApplication, QMainWindow, QWidget, QSplitter,
    QVBoxLayout, QHBoxLayout, QLabel, QPushButton,
    QListWidget, QListWidgetItem, QTextEdit,
    QSpinBox, QComboBox, QMenuBar, QMenu,
    QMessageBox, QFrame,
)
from PySide6.QtCore import Qt, QTimer, Signal, QObject
from PySide6.QtGui import QFont, QAction


# ---- Log Signal Bridge ----
class LogBridge(QObject):
    """Thread-safe signal bridge for log messages."""
    new_log = Signal(str)


# ---- Persona Presets ----
PERSONA_PRESETS = {
    "general": "普通用户",
    "movie_geek": "电影发烧友",
    "anime_fan": "动漫爱好者",
    "casual_viewer": "休闲观众",
}

PERSONA_DESCRIPTIONS = {
    "general": "年龄18-60，各种职业，各类题材",
    "movie_geek": "年龄20-35，科技/创意职业，科幻悬疑动作",
    "anime_fan": "年龄16-30，学生/创作者，动漫二次元",
    "casual_viewer": "年龄25-55，稳定职业，剧情纪录片喜剧",
}


class SimulationWindow(QMainWindow):
    """Main GUI window for the Agent Simulation System."""

    def __init__(self):
        super().__init__()
        self.setWindowTitle("影视社区虚拟用户评论模拟系统 (Agent Simulation)")
        self.resize(1280, 820)
        self.setMinimumSize(900, 600)

        # Component references (set up in PY-5 full integration)
        self.api_client = None
        self.deepseek_client = None
        self.agent_manager = None
        self.db_initialized = False

        # Log bridge for thread-safe GUI updates
        self.log_bridge = LogBridge()
        self.log_bridge.new_log.connect(self._append_log)

        # Setup UI
        self._setup_menubar()
        self._setup_ui()
        self._setup_timers()

        # Initialize DB
        self._init_database()

        # Apply styles
        self._apply_styles()

    # ---- Database Init ----

    def _init_database(self):
        """Initialize local SQLite database."""
        try:
            import db
            db.init_db()
            self.db_initialized = True
            self._log("[SYSTEM] Local database initialized")
        except Exception as e:
            self._log(f"[ERROR] Failed to init database: {e}")

    # ---- Menu Bar ----

    def _setup_menubar(self):
        menubar = self.menuBar()

        # File menu
        file_menu = menubar.addMenu("文件(&F)")
        exit_action = QAction("退出(&Q)", self)
        exit_action.setShortcut("Ctrl+Q")
        exit_action.triggered.connect(self.close)
        file_menu.addAction(exit_action)

        # Help menu
        help_menu = menubar.addMenu("帮助(&H)")
        about_action = QAction("关于(&A)", self)
        about_action.triggered.connect(self._show_about)
        help_menu.addAction(about_action)

    def _show_about(self):
        QMessageBox.about(
            self,
            "关于 Agent Simulation",
            "影视社区虚拟用户评论模拟系统\n\n"
            "使用 DeepSeek API 生成自然语言评论\n"
            "通过 Agent API 与后端交互\n\n"
            "版本 1.0.0"
        )

    # ---- Main UI Layout ----

    def _setup_ui(self):
        central = QWidget()
        self.setCentralWidget(central)
        root_layout = QHBoxLayout(central)
        root_layout.setContentsMargins(8, 8, 8, 8)

        # Main horizontal splitter: left panel | right panel
        main_splitter = QSplitter(Qt.Horizontal)
        root_layout.addWidget(main_splitter)

        # ---- LEFT: Agent List ----
        left_panel = self._build_left_panel()
        main_splitter.addWidget(left_panel)

        # ---- RIGHT: Detail + Control + Logs ----
        right_splitter = QSplitter(Qt.Vertical)
        main_splitter.addWidget(right_splitter)

        # Agent Detail Panel
        detail_panel = self._build_detail_panel()
        right_splitter.addWidget(detail_panel)

        # Control Panel
        control_panel = self._build_control_panel()
        right_splitter.addWidget(control_panel)

        # Log Panel
        log_panel = self._build_log_panel()
        right_splitter.addWidget(log_panel)

        # Set splitter proportions
        main_splitter.setSizes([280, 1000])
        right_splitter.setSizes([200, 180, 400])

    # ---- Left Panel: Agent List ----

    def _build_left_panel(self) -> QWidget:
        panel = QWidget()
        layout = QVBoxLayout(panel)
        layout.setContentsMargins(4, 4, 4, 4)

        # Header
        header = QLabel("🤖 Agent 列表")
        header.setFont(QFont("", 13, QFont.Bold))
        layout.addWidget(header)

        # Agent list widget
        self.agent_list = QListWidget()
        self.agent_list.setAlternatingRowColors(True)
        self.agent_list.currentRowChanged.connect(self._on_agent_selected)
        layout.addWidget(self.agent_list, 1)

        # Buttons
        btn_layout = QHBoxLayout()

        self.add_btn = QPushButton("➕ 添加 Agent")
        self.add_btn.clicked.connect(self._on_add_agents)
        btn_layout.addWidget(self.add_btn)

        self.clear_btn = QPushButton("🗑 清空")
        self.clear_btn.clicked.connect(self._on_clear_agents)
        self.clear_btn.setEnabled(False)
        btn_layout.addWidget(self.clear_btn)

        layout.addLayout(btn_layout)

        # Status label
        self.agent_count_label = QLabel("共 0 个 Agent")
        self.agent_count_label.setStyleSheet("color: #94a3b8; font-size: 12px;")
        layout.addWidget(self.agent_count_label)

        return panel

    # ---- Right Panel: Agent Detail ----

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

    # ---- Right Panel: Control Panel ----

    def _build_control_panel(self) -> QWidget:
        panel = QWidget()
        layout = QVBoxLayout(panel)
        layout.setContentsMargins(4, 4, 4, 4)

        header = QLabel("🎮 控制面板")
        header.setFont(QFont("", 13, QFont.Bold))
        layout.addWidget(header)

        # Agent count
        count_layout = QHBoxLayout()
        count_layout.addWidget(QLabel("Agent 数量:"))
        self.agent_count_spin = QSpinBox()
        self.agent_count_spin.setRange(1, 100)
        self.agent_count_spin.setValue(10)
        self.agent_count_spin.setToolTip("要创建和运行的 Agent 数量")
        count_layout.addWidget(self.agent_count_spin)
        count_layout.addStretch()
        layout.addLayout(count_layout)

        # Persona selector
        persona_layout = QHBoxLayout()
        persona_layout.addWidget(QLabel("人设模板:"))
        self.persona_combo = QComboBox()
        for key, label in PERSONA_PRESETS.items():
            desc = PERSONA_DESCRIPTIONS.get(key, "")
            self.persona_combo.addItem(f"{label} — {desc}", key)
        persona_layout.addWidget(self.persona_combo, 1)
        layout.addLayout(persona_layout)

        # Separator
        sep = QFrame()
        sep.setFrameShape(QFrame.HLine)
        sep.setFrameShadow(QFrame.Sunken)
        layout.addWidget(sep)

        # Action buttons
        self.start_btn = QPushButton("▶ 开始运行")
        self.start_btn.setFont(QFont("", 11, QFont.Bold))
        self.start_btn.setMinimumHeight(36)
        self.start_btn.clicked.connect(self._on_start_simulation)
        self.start_btn.setEnabled(False)
        layout.addWidget(self.start_btn)

        self.stop_btn = QPushButton("⏹ 停止")
        self.stop_btn.setMinimumHeight(32)
        self.stop_btn.clicked.connect(self._on_stop_simulation)
        self.stop_btn.setEnabled(False)
        layout.addWidget(self.stop_btn)

        # Status indicator
        self.status_label = QLabel("状态: 就绪")
        self.status_label.setStyleSheet("color: #64748b; font-size: 12px; margin-top: 4px;")
        layout.addWidget(self.status_label)

        layout.addStretch()
        return panel

    # ---- Right Panel: Logs ----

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

    # ---- Timers ----

    def _setup_timers(self):
        # Poll for new logs every 500ms
        self.log_timer = QTimer(self)
        self.log_timer.timeout.connect(self._poll_logs)
        self.log_timer.start(500)

        # Refresh agent list periodically
        self.refresh_timer = QTimer(self)
        self.refresh_timer.timeout.connect(self._refresh_agent_list)
        self.refresh_timer.start(3000)  # every 3 seconds

    # ---- Event Handlers ----

    def _on_add_agents(self):
        """Placeholder — will be wired in PY-5."""
        count = self.agent_count_spin.value()
        persona_type = self.persona_combo.currentData()
        self._log(f"[ACTION] Add {count} agents with persona '{persona_type}' (not yet wired)")

    def _on_clear_agents(self):
        """Placeholder."""
        reply = QMessageBox.question(
            self, "确认清空", "确定要清空所有 Agent 吗？",
            QMessageBox.Yes | QMessageBox.No, QMessageBox.No
        )
        if reply == QMessageBox.Yes:
            self._log("[ACTION] Clear all agents (not yet wired)")

    def _on_start_simulation(self):
        """Placeholder."""
        self._log("[ACTION] Start simulation (not yet wired)")

    def _on_stop_simulation(self):
        """Placeholder."""
        self._log("[ACTION] Stop simulation (not yet wired)")

    def _on_agent_selected(self, row: int):
        """Show agent details when selected in list."""
        item = self.agent_list.item(row)
        if item:
            agent_id = item.data(Qt.UserRole)
            self._show_agent_detail(agent_id)

    def _on_clear_logs(self):
        self.log_text.clear()

    def _show_agent_detail(self, agent_id: int):
        """Display agent information in the detail panel."""
        try:
            import db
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

            gender_val = agent.get('gender', 0)
            gender_str = '保密'
            if gender_val == 1:
                gender_str = '男'
            elif gender_val == 2:
                gender_str = '女'

            info = f"""🤖 Agent #{agent.get('agent_id', agent_id)}

📛 用户名: {agent.get('username', '—')}
👤 昵称: {agent.get('nickname', '—')}
🎂 年龄: {agent.get('age', 0)} 岁
🚻 性别: {gender_str}
💼 职业: {agent.get('occupation', '—')}

⭐ 兴趣标签: {', '.join(interests) if interests else '—'}

📊 统计:
  • 已提交评论: {review_count} 条
  • 状态: {'✅ 在线' if agent.get('token') else '⚫ 离线'}
"""
            self.detail_text.setPlainText(info)
        except Exception as e:
            self.detail_text.setPlainText(f"加载失败: {e}")

    # ---- Agent List Management ----

    def _refresh_agent_list(self):
        """Refresh the agent list from local DB."""
        try:
            import db
            agents = db.get_all_agents()
            current_row = self.agent_list.currentRow()
            self.agent_list.blockSignals(True)

            self.agent_list.clear()
            for agent in agents:
                agent_id = agent["agent_id"]
                username = agent.get("username", f"agent_{agent_id}")
                nickname = agent.get("nickname", "")
                review_count = db.get_review_count(agent_id)

                text = f"{username}  ({nickname})  [{review_count}评]"
                item = QListWidgetItem(text)
                item.setData(Qt.UserRole, agent_id)
                item.setToolTip(
                    f"ID: {agent_id}\n"
                    f"Nickname: {nickname}\n"
                    f"Age: {agent.get('age', 0)}, Occupation: {agent.get('occupation', '')}\n"
                    f"Reviews: {review_count}"
                )
                self.agent_list.addItem(item)

            self.agent_list.blockSignals(False)

            # Restore selection
            if current_row >= 0 and current_row < self.agent_list.count():
                self.agent_list.setCurrentRow(current_row)

            self.agent_count_label.setText(f"共 {len(agents)} 个 Agent")
            self.clear_btn.setEnabled(len(agents) > 0)
            self.start_btn.setEnabled(len(agents) > 0)
        except Exception as e:
            pass  # DB might not be ready yet

    # ---- Logging ----

    def _log(self, message: str):
        """Thread-safe log via signal bridge."""
        self.log_bridge.new_log.emit(message)

    def _append_log(self, message: str):
        """Append a log message to the log panel (runs on main thread)."""
        timestamp = datetime.now().strftime("%H:%M:%S")
        self.log_text.append(f"[{timestamp}] {message}")

    def _poll_logs(self):
        """Poll for log messages from the agent manager queue."""
        if self.agent_manager:
            logs = self.agent_manager.get_logs()
            for msg in logs:
                timestamp = datetime.now().strftime("%H:%M:%S")
                self.log_text.append(f"[{timestamp}] {msg}")

    # ---- Styles ----

    def _apply_styles(self):
        self.setStyleSheet("""
            QMainWindow {
                background-color: #f8fafc;
            }
            QListWidget {
                border: 1px solid #e2e8f0;
                border-radius: 8px;
                background: #ffffff;
                padding: 4px;
            }
            QListWidget::item {
                padding: 6px 10px;
                border-radius: 4px;
            }
            QListWidget::item:selected {
                background: #3b82f6;
                color: white;
            }
            QListWidget::item:alternate {
                background: #f1f5f9;
            }
            QTextEdit {
                border: 1px solid #e2e8f0;
                border-radius: 8px;
                background: #ffffff;
                padding: 8px;
            }
            QPushButton {
                border: 1px solid #cbd5e1;
                border-radius: 6px;
                padding: 6px 14px;
                background: #ffffff;
            }
            QPushButton:hover {
                background: #f1f5f9;
            }
            QPushButton:pressed {
                background: #e2e8f0;
            }
            QPushButton:disabled {
                color: #94a3b8;
                background: #f8fafc;
            }
            QSpinBox, QComboBox {
                border: 1px solid #e2e8f0;
                border-radius: 6px;
                padding: 4px 8px;
                background: #ffffff;
            }
            QGroupBox {
                font-weight: bold;
                border: 1px solid #e2e8f0;
                border-radius: 8px;
                margin-top: 8px;
                padding-top: 16px;
            }
            QGroupBox::title {
                subcontrol-origin: margin;
                left: 12px;
                padding: 0 6px;
            }
        """)

    # ---- Window close ----

    def closeEvent(self, event):
        """Clean up on window close."""
        if self.agent_manager and self.agent_manager.is_running():
            reply = QMessageBox.question(
                self, "确认退出",
                "模拟正在运行中，确定要退出吗？",
                QMessageBox.Yes | QMessageBox.No, QMessageBox.No
            )
            if reply == QMessageBox.No:
                event.ignore()
                return
            self.agent_manager.shutdown()

        self.log_timer.stop()
        self.refresh_timer.stop()
        event.accept()


# ---- Entry Point ----

def main():
    app = QApplication(sys.argv)
    app.setApplicationName("AgentSimulation")
    window = SimulationWindow()
    window.show()
    sys.exit(app.exec())


if __name__ == "__main__":
    main()

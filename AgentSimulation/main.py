# main.py (完整连接且交互修复版)
import sys
import json
import os
import threading
from datetime import datetime

from PySide6.QtWidgets import (
    QApplication, QMainWindow, QWidget, QSplitter,
    QVBoxLayout, QHBoxLayout, QLabel, QPushButton,
    QListWidget, QListWidgetItem, QTextEdit,
    QSpinBox, QComboBox, QMenuBar, QMenu,
    QMessageBox, QFrame, QDialog, QDialogButtonBox,
    QLineEdit, QFormLayout, QCheckBox, QGroupBox,
    QScrollArea, QInputDialog,
)
from PySide6.QtCore import Qt, QTimer, Signal, QObject
from PySide6.QtGui import QFont, QAction

# 导入底层组件
from api_client import AgentApiClient
from deepseek_client import DeepSeekClient
from agent_manager import AgentManager
import db

class LogBridge(QObject):
    new_log = Signal(str)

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

# ---- Custom Agent Dialog ----

ALL_INTERESTS = [
    "动作", "冒险", "奇幻", "科幻", "悬疑", "推理", "恐怖", "惊悚",
    "战争", "历史", "犯罪", "校园", "青春", "职场", "日常", "音乐",
    "体育", "浪漫", "喜剧", "治愈", "爱情", "剧情", "纪录片", "动漫",
    "二次元", "家庭", "武侠", "古装", "都市",
]

COMMON_OCCUPATIONS = [
    "学生", "上班族", "自由职业", "教师", "工程师", "设计师",
    "程序员", "医生", "公务员", "会计", "影评人", "画师", "UP主",
    "作家", "律师", "护士", "销售", "个体户",
]


class CustomAgentDialog(QDialog):
    """Dialog for creating or editing a custom Agent with exact attributes.

    Pass agent_data={'agent_id':..., 'username':..., ...} for edit mode.
    """

    def __init__(self, agent_manager, parent=None, agent_data: dict = None):
        super().__init__(parent)
        self.agent_manager = agent_manager
        self.edit_mode = agent_data is not None
        self.edit_agent_id = agent_data.get("agent_id") if agent_data else None

        if self.edit_mode:
            self.setWindowTitle(f"✏️ 编辑 Agent #{self.edit_agent_id}")
        else:
            self.setWindowTitle("✏️ 自定义 Agent")
        self.resize(600, 750)
        self.setMinimumSize(480, 600)
        self._setup_ui(agent_data)
        self._apply_styles()

    def _setup_ui(self, agent_data: dict = None):
        import uuid
        layout = QVBoxLayout(self)
        layout.setSpacing(12)

        # --- Basic info ---
        basic_group = QGroupBox("基本信息")
        form = QFormLayout(basic_group)
        form.setSpacing(8)

        # Pre-fill from agent_data if editing
        if agent_data:
            default_username = agent_data.get("username", f"agent_{uuid.uuid4().hex[:8]}")
            default_nickname = agent_data.get("nickname", "")
            default_age = agent_data.get("age", 25)
            default_gender = agent_data.get("gender", 0)
            default_occupation = agent_data.get("occupation", "观众")
        else:
            default_username = f"agent_{uuid.uuid4().hex[:8]}"
            default_nickname = self._random_nickname()
            default_age = 25
            default_gender = 0
            default_occupation = "观众"

        self.username_edit = QLineEdit(default_username)
        self.username_edit.setPlaceholderText("用户名（用于登录）")
        if self.edit_mode:
            self.username_edit.setReadOnly(True)
            self.username_edit.setStyleSheet("background: #f1f5f9; color: #64748b;")
        form.addRow("用户名:", self.username_edit)

        self.nickname_edit = QLineEdit(default_nickname)
        self.nickname_edit.setPlaceholderText("显示昵称")
        form.addRow("昵称:", self.nickname_edit)

        self.age_spin = QSpinBox()
        self.age_spin.setRange(10, 100)
        self.age_spin.setValue(default_age)
        form.addRow("年龄:", self.age_spin)

        self.gender_combo = QComboBox()
        self.gender_combo.addItem("保密", 0)
        self.gender_combo.addItem("男", 1)
        self.gender_combo.addItem("女", 2)
        idx = self.gender_combo.findData(default_gender)
        self.gender_combo.setCurrentIndex(idx if idx >= 0 else 0)
        form.addRow("性别:", self.gender_combo)

        self.occupation_combo = QComboBox()
        self.occupation_combo.setEditable(True)
        self.occupation_combo.addItems(COMMON_OCCUPATIONS)
        self.occupation_combo.setCurrentText(default_occupation)
        form.addRow("职业:", self.occupation_combo)

        default_email = agent_data.get("email", "") if agent_data else ""
        if not default_email:
            default_email = f"{default_username}@example.com"
        self.email_edit = QLineEdit(default_email)
        self.email_edit.setPlaceholderText("邮箱地址")
        form.addRow("邮箱:", self.email_edit)

        layout.addWidget(basic_group)

        # --- Interests (喜欢的电影题材) ---
        interest_group = QGroupBox("喜欢的电影题材（勾选即可）")
        interest_layout = QVBoxLayout(interest_group)

        # Quick buttons for common interests
        # Parse pre-filled interests
        prefill_interests = []
        if agent_data:
            try:
                prefill_interests = json.loads(agent_data.get("interests_json", "[]"))
            except (json.JSONDecodeError, TypeError):
                prefill_interests = []

        self.interest_checks = {}
        check_grid = QVBoxLayout()
        row_widgets = []
        for i, name in enumerate(ALL_INTERESTS):
            cb = QCheckBox(name)
            if name in prefill_interests:
                cb.setChecked(True)
            cb.stateChanged.connect(self._sync_genres_from_interests)
            self.interest_checks[name] = cb
            if i % 4 == 0:
                row_layout = QHBoxLayout()
                row_widgets.append(row_layout)
            row_layout.addWidget(cb)

        for rl in row_widgets:
            rl.addStretch()
            check_grid.addLayout(rl)

        # Add any pre-filled interests not in the standard list
        for name in prefill_interests:
            if name not in self.interest_checks:
                cb = QCheckBox(name)
                cb.setChecked(True)
                self.interest_checks[name] = cb
                # Add to last row or create new
                if row_widgets:
                    last_rl = row_widgets[-1]
                    # Remove stretch, add checkbox, re-add stretch
                    last_rl.takeAt(last_rl.count() - 1)  # remove stretch
                    last_rl.addWidget(cb)
                    last_rl.addStretch()

        interest_layout.addLayout(check_grid)

        custom_interest_layout = QHBoxLayout()
        self.custom_interest_edit = QLineEdit()
        self.custom_interest_edit.setPlaceholderText("输入自定义兴趣标签...")
        custom_interest_layout.addWidget(self.custom_interest_edit)
        add_interest_btn = QPushButton("➕ 添加")
        add_interest_btn.clicked.connect(self._add_custom_interest)
        custom_interest_layout.addWidget(add_interest_btn)
        interest_layout.addLayout(custom_interest_layout)

        layout.addWidget(interest_group)

        # Hidden field to store favorite_genres value
        self.genres_edit = QLineEdit()
        self.genres_edit.setVisible(False)
        if not self.edit_mode:
            self._sync_genres_from_interests()
        elif agent_data:
            self.genres_edit.setText(agent_data.get("favorite_genres", ""))

        # --- Disliked genres ---
        disliked_group = QGroupBox("不喜欢的电影题材（勾选即可）")
        disliked_layout = QVBoxLayout(disliked_group)

        # Parse pre-filled disliked genres
        prefill_disliked = []
        if agent_data:
            raw = agent_data.get("disliked_genres", "")
            if raw:
                prefill_disliked = [g.strip() for g in raw.replace(',', '、').split('、') if g.strip()]

        self.disliked_genres_edit = QLineEdit()
        self.disliked_genres_edit.setVisible(False)  # hidden, stores the computed value

        self.dislike_checks = {}
        dcheck_grid = QVBoxLayout()
        drow_widgets = []
        for i, name in enumerate(ALL_INTERESTS):
            cb = QCheckBox(name)
            if name in prefill_disliked:
                cb.setChecked(True)
            cb.stateChanged.connect(self._sync_disliked_genres_from_checks)
            self.dislike_checks[name] = cb
            if i % 4 == 0:
                drow_layout = QHBoxLayout()
                drow_widgets.append(drow_layout)
            drow_layout.addWidget(cb)

        for rl in drow_widgets:
            rl.addStretch()
            dcheck_grid.addLayout(rl)

        # Add custom disliked items not in the standard list
        for name in prefill_disliked:
            if name not in self.dislike_checks:
                cb = QCheckBox(name)
                cb.setChecked(True)
                cb.stateChanged.connect(self._sync_disliked_genres_from_checks)
                self.dislike_checks[name] = cb
                if drow_widgets:
                    last_rl = drow_widgets[-1]
                    last_rl.takeAt(last_rl.count() - 1)
                    last_rl.addWidget(cb)
                    last_rl.addStretch()

        disliked_layout.addLayout(dcheck_grid)
        layout.addWidget(disliked_group)

        # --- Buttons ---
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()

        save_template_btn = QPushButton("💾 保存为人设模板")
        save_template_btn.clicked.connect(self._save_as_persona)
        btn_layout.addWidget(save_template_btn)

        btn_label = "✅ 更新 Agent" if self.edit_mode else "✅ 创建 Agent"
        create_btn = QPushButton(btn_label)
        create_btn.setDefault(True)
        create_btn.clicked.connect(self._create_agent)
        btn_layout.addWidget(create_btn)

        cancel_btn = QPushButton("取消")
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(cancel_btn)

        layout.addLayout(btn_layout)

    def _random_nickname(self) -> str:
        import random
        nicknames = [
            "电影迷", "剧荒患者", "追剧达人", "影评小白", "深夜看片人",
            "动画宅", "剧情控", "特效粉", "老片爱好者", "新片猎人",
            "文艺青年", "爆米花观众", "纪录片爱好者", "动漫迷", "科幻迷",
        ]
        return random.choice(nicknames)

    def _add_custom_interest(self):
        text = self.custom_interest_edit.text().strip()
        if not text:
            return
        if text in self.interest_checks:
            self.interest_checks[text].setChecked(True)
        else:
            cb = QCheckBox(text)
            cb.setChecked(True)
            cb.stateChanged.connect(self._sync_genres_from_interests)
            self.interest_checks[text] = cb
            # Append to the last row or create new one
            last_layout = self.findChild(QGroupBox, "").findChildren(QHBoxLayout)
            # Simplify: just add to dynamic tracking
        self.custom_interest_edit.clear()

    def _get_selected_interests(self) -> list[str]:
        return [name for name, cb in self.interest_checks.items() if cb.isChecked()]

    def _sync_genres_from_interests(self):
        """勾选兴趣时同步更新 favorite_genres 字段（、分隔）"""
        selected = self._get_selected_interests()
        self.genres_edit.setText('、'.join(selected))
        # 取消不喜欢的题材中已勾选为喜欢的
        for name in selected:
            if name in self.dislike_checks and self.dislike_checks[name].isChecked():
                self.dislike_checks[name].blockSignals(True)
                self.dislike_checks[name].setChecked(False)
                self.dislike_checks[name].blockSignals(False)
        self._sync_disliked_genres_from_checks()

    def _get_selected_dislikes(self) -> list[str]:
        return [name for name, cb in self.dislike_checks.items() if cb.isChecked()]

    def _sync_disliked_genres_from_checks(self):
        """勾选不喜欢的题材时同步更新 disliked_genres 字段"""
        selected = self._get_selected_dislikes()
        self.disliked_genres_edit.setText('、'.join(selected))
        # 取消喜欢的题材中已勾选为不喜欢的
        for name in selected:
            if name in self.interest_checks and self.interest_checks[name].isChecked():
                self.interest_checks[name].blockSignals(True)
                self.interest_checks[name].setChecked(False)
                self.interest_checks[name].blockSignals(False)
        self._sync_genres_from_interests_silent()

    def _sync_genres_from_interests_silent(self):
        """静默同步，不触发互斥逻辑"""
        selected = self._get_selected_interests()
        self.genres_edit.setText('、'.join(selected))

    def _get_form_data(self) -> dict:
        import json
        interests = self._get_selected_interests()
        return {
            "username": self.username_edit.text().strip(),
            "nickname": self.nickname_edit.text().strip(),
            "age": self.age_spin.value(),
            "gender": self.gender_combo.currentData(),
            "occupation": self.occupation_combo.currentText().strip(),
            "interests_json": json.dumps(interests, ensure_ascii=False),
            "interests": interests,
            "favorite_genres": self.genres_edit.text().strip(),
            "disliked_genres": self.disliked_genres_edit.text().strip(),
            "email": self.email_edit.text().strip(),
        }

    def _create_agent(self):
        import uuid
        data = self._get_form_data()
        if not data["username"] or not data["nickname"]:
            QMessageBox.warning(self, "提示", "用户名和昵称不能为空！")
            return

        if self.edit_mode:
            # Update existing agent locally
            try:
                import db as database
                updated = database.update_agent(
                    self.edit_agent_id,
                    nickname=data["nickname"],
                    age=data["age"],
                    gender=data["gender"],
                    occupation=data["occupation"],
                    interests_json=data["interests_json"],
                    favorite_genres=data["favorite_genres"],
                    disliked_genres=data.get("disliked_genres", ""),
                    email=data.get("email", ""),
                )
                if updated:
                    QMessageBox.information(
                        self, "更新成功",
                        f"Agent #{self.edit_agent_id} 信息已更新！\n"
                        f"昵称: {data['nickname']}\n"
                        f"兴趣: {', '.join(data['interests']) if data['interests'] else '—'}\n\n"
                        f"💡 提示：点击「同步到后端」可将更新推送到服务器。"
                    )
                    self.accept()
                else:
                    QMessageBox.warning(self, "提示", "未检测到任何更改。")
            except Exception as e:
                QMessageBox.critical(self, "更新失败", f"更新 Agent 失败:\n{e}")
        else:
            # Create new agent
            password = f"pass_{uuid.uuid4().hex[:12]}"
            try:
                agent_id = self.agent_manager.create_agent_with_attrs(
                    username=data["username"],
                    nickname=data["nickname"],
                    password=password,
                    age=data["age"],
                    gender=data["gender"],
                    occupation=data["occupation"],
                    interests_json=data["interests_json"],
                    favorite_genres=data["favorite_genres"],
                    email=data.get("email", ""),
                    disliked_genres=data.get("disliked_genres", ""),
                )
                QMessageBox.information(
                    self, "创建成功",
                    f"自定义 Agent 创建成功！\n\n"
                    f"Agent ID: {agent_id}\n"
                    f"用户名: {data['username']}\n"
                    f"昵称: {data['nickname']}\n"
                    f"兴趣: {', '.join(data['interests']) if data['interests'] else '—'}"
                )
                self.accept()
            except Exception as e:
                QMessageBox.critical(self, "创建失败", f"创建 Agent 失败:\n{e}")

    def _save_as_persona(self):
        data = self._get_form_data()
        name, ok = QInputDialog.getText(
            self, "保存人设模板",
            "请输入模板标识名称（英文，如 horror_fan）：",
            text="my_persona"
        )
        if not ok or not name.strip():
            return

        label, ok2 = QInputDialog.getText(
            self, "保存人设模板",
            "请输入模板显示名称（中文，如 恐怖片爱好者）：",
            text=f"自定义-{data['nickname']}"
        )
        if not ok2 or not label.strip():
            return

        import db as database
        import json
        try:
            gender_ratio = "equal"
            if data["gender"] == 1:
                gender_ratio = "male"
            elif data["gender"] == 2:
                gender_ratio = "female"

            database.save_custom_persona(
                name=name.strip(),
                label=label.strip(),
                description=f"自定义模板（基于 {data['username']}）",
                age_min=max(10, data["age"] - 10),
                age_max=min(100, data["age"] + 20),
                occupations_json=json.dumps([data["occupation"]], ensure_ascii=False),
                interests_json=data["interests_json"],
                gender_ratio=gender_ratio,
            )
            QMessageBox.information(self, "保存成功",
                                    f"人设模板「{label.strip()}」已保存！\n下次可从人设下拉框中选择使用。")
        except Exception as e:
            QMessageBox.critical(self, "保存失败", f"保存人设模板失败:\n{e}")

    def _apply_styles(self):
        self.setStyleSheet("""
            QGroupBox { font-weight: bold; border: 1px solid #e2e8f0; border-radius: 8px; margin-top: 12px; padding-top: 16px; }
            QGroupBox::title { subcontrol-origin: margin; left: 12px; padding: 0 6px; }
            QLineEdit { border: 1px solid #cbd5e1; border-radius: 4px; padding: 4px 8px; }
            QSpinBox { border: 1px solid #cbd5e1; border-radius: 4px; padding: 4px 8px; }
            QComboBox { border: 1px solid #cbd5e1; border-radius: 4px; padding: 4px 8px; }
            QCheckBox { spacing: 6px; }
        """)


class PersonaManagerDialog(QDialog):
    """Dialog for managing custom persona templates."""

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setWindowTitle("🗂 管理人设模板")
        self.resize(500, 400)
        self._setup_ui()
        self._apply_styles()

    def _setup_ui(self):
        layout = QVBoxLayout(self)

        header = QLabel("已保存的自定义人设模板")
        header.setFont(QFont("", 12, QFont.Bold))
        layout.addWidget(header)

        self.persona_list = QListWidget()
        self.persona_list.setAlternatingRowColors(True)
        self._refresh_list()
        layout.addWidget(self.persona_list, 1)

        btn_layout = QHBoxLayout()
        btn_layout.addStretch()

        delete_btn = QPushButton("🗑 删除选中")
        delete_btn.clicked.connect(self._delete_selected)
        btn_layout.addWidget(delete_btn)

        refresh_btn = QPushButton("🔄 刷新")
        refresh_btn.clicked.connect(self._refresh_list)
        btn_layout.addWidget(refresh_btn)

        close_btn = QPushButton("关闭")
        close_btn.clicked.connect(self.accept)
        btn_layout.addWidget(close_btn)

        layout.addLayout(btn_layout)

    def _refresh_list(self):
        import db as database
        import json
        self.persona_list.clear()
        try:
            personas = database.get_all_custom_personas()
        except Exception:
            return
        for p in personas:
            try:
                occs = json.loads(p.get("occupations_json", "[]"))
                interests = json.loads(p.get("interests_json", "[]"))
            except (json.JSONDecodeError, TypeError):
                occs = []
                interests = []
            text = (
                f"{p.get('label', '?')}  [{p.get('name', '?')}]\n"
                f"  年龄: {p.get('age_min',18)}-{p.get('age_max',60)} | "
                f"职业: {', '.join(occs) if occs else '—'} | "
                f"兴趣: {', '.join(interests) if interests else '—'}"
            )
            item = QListWidgetItem(text)
            item.setData(Qt.UserRole, p.get("id"))
            self.persona_list.addItem(item)

    def _delete_selected(self):
        item = self.persona_list.currentItem()
        if not item:
            QMessageBox.warning(self, "提示", "请先选择要删除的模板。")
            return
        persona_id = item.data(Qt.UserRole)
        reply = QMessageBox.question(
            self, "确认删除", "确定要删除这个人设模板吗？\n已有 Agent 不受影响。",
            QMessageBox.Yes | QMessageBox.No, QMessageBox.No
        )
        if reply == QMessageBox.Yes:
            import db as database
            try:
                database.delete_custom_persona(persona_id)
                self._refresh_list()
            except Exception as e:
                QMessageBox.critical(self, "错误", f"删除失败: {e}")

    def _apply_styles(self):
        self.setStyleSheet("""
            QListWidget { border: 1px solid #e2e8f0; border-radius: 8px; background: #ffffff; padding: 4px; }
            QListWidget::item { padding: 8px; border-radius: 4px; }
            QListWidget::item:selected { background: #3b82f6; color: white; }
            QListWidget::item:alternate { background: #f1f5f9; }
            QPushButton { border: 1px solid #cbd5e1; border-radius: 6px; padding: 6px 14px; background: #ffffff; }
            QPushButton:hover { background: #f1f5f9; }
        """)

class SimulationWindow(QMainWindow):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("影视社区虚拟用户评论模拟系统 (Agent Simulation)")
        self.resize(1280, 820)
        self.setMinimumSize(900, 600)

        # 核心状态：标示仿真循环（包含5秒等待期）是否处于激活状态
        self.loop_active = False

        # Log bridge for thread-safe GUI updates
        self.log_bridge = LogBridge()
        self.log_bridge.new_log.connect(self._append_log)

        # Setup UI
        self._setup_menubar()
        self._setup_ui()
        self._setup_timers()

        # Initialize DB
        self._init_database()

        # 初始化底层组件并打通逻辑
        self._init_components()

        # Apply styles
        self._apply_styles()

    def _init_components(self):
        """在这里实例化 API 客户端和管理器"""
        api_key = os.environ.get("DEEPSEEK_API_KEY", "")
        if not api_key:
            self._log("[WARN] 未检测到 DEEPSEEK_API_KEY 环境变量，系统将使用本地预设的简单评语。")

        self.api_client = AgentApiClient("http://localhost:8081") # 你的 Java 接口地址
        self.deepseek_client = DeepSeekClient(api_key=api_key)
        self.agent_manager = AgentManager(self.api_client, self.deepseek_client, max_workers=20)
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
            self, "关于 Agent Simulation",
            "影视社区虚拟用户评论模拟系统\n\n使用 DeepSeek API 生成自然语言评论\n通过 Agent API 与后端交互\n\n版本 1.0.0"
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
        for key, label in PERSONA_PRESETS.items():
            desc = PERSONA_DESCRIPTIONS.get(key, "")
            self.persona_combo.addItem(f"{label} — {desc}", key)
        persona_layout.addWidget(self.persona_combo, 1)
        layout.addLayout(persona_layout)

        sep = QFrame()
        sep.setFrameShape(QFrame.HLine)
        sep.setFrameShadow(QFrame.Sunken)
        layout.addWidget(sep)

        self.start_btn = QPushButton("▶ 开始运行")
        self.start_btn.setFont(QFont("", 11, QFont.Bold))
        self.start_btn.setMinimumHeight(36)
        self.start_btn.clicked.connect(self._start_simulation_loop) # 修改为连接启动状态机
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
        self.log_timer.timeout.connect(self._poll_logs)
        self.log_timer.start(500)

        self.refresh_timer = QTimer(self)
        self.refresh_timer.timeout.connect(self._refresh_agent_list)
        self.refresh_timer.start(3000)

    # ---- 按钮与状态交互核心控制（状态机） ----

    def _update_ui_states(self):
        """统一管理全界面所有输入框和按钮的启用/禁用状态，防止状态冲突"""
        try:
            agents = db.get_all_agents()
            has_agents = len(agents) > 0
        except Exception:
            has_agents = False

        # Check if an agent is selected for delete button
        has_selection = self.agent_list.currentRow() >= 0

        if self.loop_active:
            # 仿真循环运行中（无论是在跑线程，还是处于5秒过渡期）
            self.start_btn.setEnabled(False)
            self.stop_btn.setEnabled(True)      # 核心：停止键必须高亮可用！
            self.clear_btn.setEnabled(False)
            self.delete_agent_btn.setEnabled(False)
            self.add_btn.setEnabled(False)
            self.custom_agent_btn.setEnabled(False)
            self.agent_count_spin.setEnabled(False)
            self.persona_combo.setEnabled(False)
            self.status_label.setText("状态: 模拟循环运行中...")
        else:
            # 彻底停止或就绪状态
            self.start_btn.setEnabled(has_agents)
            self.stop_btn.setEnabled(False)     # 核心：停止状态下禁用停止键
            self.clear_btn.setEnabled(has_agents)
            self.delete_agent_btn.setEnabled(has_agents and has_selection)
            self.add_btn.setEnabled(True)
            self.custom_agent_btn.setEnabled(True)
            self.agent_count_spin.setEnabled(True)
            self.persona_combo.setEnabled(True)
            self.status_label.setText("状态: 就绪")

    def _start_simulation_loop(self):
        """点击开始运行按钮时的初始触发器"""
        self.loop_active = True
        if self.agent_manager:
            self.agent_manager._stop_requested = False
        self._update_ui_states()
        self._on_start_simulation()

    # ----  事件处理器核心补全 ----

    def _on_add_agents(self):
        count = self.agent_count_spin.value()
        persona_type = self.persona_combo.currentData()
        self._log(f"[ACTION] 启动后台线程注册 {count} 个人设为 '{persona_type}' 的 Agent...")

        # 异步注册，防止主线程 UI 卡死
        def worker():
            try:
                agent_ids = self.agent_manager.create_and_register_agents(count, persona_type)
                self._log(f"[SUCCESS] 成功在后端注册并存储了 {len(agent_ids)} 个 Agents。")
                QTimer.singleShot(0, self._refresh_agent_list)
            except Exception as e:
                self._log(f"[ERROR] 注册代理失败: {e}")

        threading.Thread(target=worker, daemon=True).start()

    def _on_clear_agents(self):
        reply = QMessageBox.question(
            self, "确认清空", "确定要清空本地所有 Agent 及历史记录吗？",
            QMessageBox.Yes | QMessageBox.No, QMessageBox.No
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
        if self.loop_active:
            return
        dialog = CustomAgentDialog(self.agent_manager, self)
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
        label = f"{agent_info.get('username', '?')} ({agent_info.get('nickname', '?')})" if agent_info else f"#{agent_id}"

        reply = QMessageBox.question(
            self, "确认删除", f"确定要删除 Agent「{label}」吗？\n\n"
                           f"该操作将先在远端删除，确认成功后再删除本地记录。",
            QMessageBox.Yes | QMessageBox.No, QMessageBox.No
        )
        if reply != QMessageBox.Yes:
            return

        def worker():
            try:
                # 1. 先尝试远端删除
                remote_ok = False
                try:
                    token = agent_info.get("token", "") if agent_info else ""
                    if token:
                        self.api_client.delete_user(token)
                        remote_ok = True
                        self._log(f"[DELETE] Agent #{agent_id} 远端账号已注销")
                    else:
                        self._log(f"[DELETE] Agent #{agent_id} 无 token，跳过远端删除")
                        remote_ok = True  # 无 token 视为可删除
                except Exception as e:
                    self._log(f"[ERROR] Agent #{agent_id} 远端删除失败: {e}")
                    QTimer.singleShot(0, lambda: QMessageBox.critical(
                        self, "删除失败", f"远端删除失败，本地未做任何更改：\n{e}"
                    ))
                    return

                # 2. 远端确认成功后才删除本地
                if remote_ok:
                    db.delete_agent(agent_id)
                    self._log(f"[SYSTEM] 已删除本地 Agent: {label}")
                    QTimer.singleShot(0, self._refresh_agent_list)
                    QTimer.singleShot(0, self._update_ui_states)
            except Exception as e:
                self._log(f"[ERROR] 删除 Agent 失败: {e}")

        threading.Thread(target=worker, daemon=True).start()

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

        dialog = CustomAgentDialog(self.agent_manager, self, agent_data=agent)
        if dialog.exec() == QDialog.Accepted:
            QTimer.singleShot(100, self._refresh_agent_list)
            QTimer.singleShot(100, self._refresh_persona_combo)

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
                QTimer.singleShot(0, self._refresh_agent_list)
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
        label = f"{agent_info.get('username', '?')} ({agent_info.get('nickname', '?')})" if agent_info else f"#{agent_id}"

        reply = QMessageBox.question(
            self, "确认清空评论",
            f"确定要清空 Agent「{label}」的所有评论和收藏吗？\n\n"
            f"该操作将同时清除本地记录和后端数据库中的评论数据，不可恢复！",
            QMessageBox.Yes | QMessageBox.No, QMessageBox.No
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
                QTimer.singleShot(0, self._refresh_agent_list)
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
        if action == delete_action:
            self.agent_list.setCurrentItem(item)
            self._on_delete_selected_agent()
        elif action == detail_action:
            self._on_agent_selected(self.agent_list.row(item))
        elif action == edit_action:
            self.agent_list.setCurrentItem(item)
            self._on_edit_agent()
        elif action == sync_action:
            self.agent_list.setCurrentItem(item)
            self._on_sync_agent()
        elif action == clear_reviews_action:
            self.agent_list.setCurrentItem(item)
            self._on_clear_agent_reviews()

    def _refresh_persona_combo(self):
        """Reload persona combo: built-in presets + separator + custom templates."""
        self.persona_combo.blockSignals(True)
        self.persona_combo.clear()

        # Built-in presets
        for key, label in PERSONA_PRESETS.items():
            desc = PERSONA_DESCRIPTIONS.get(key, "")
            self.persona_combo.addItem(f"📦 {label} — {desc}", key)

        # Load custom personas from DB
        try:
            customs = db.get_all_custom_personas()
            if customs:
                self.persona_combo.insertSeparator(self.persona_combo.count())
                for cp in customs:
                    name = cp.get("name", "")
                    label = cp.get("label", name)
                    desc = cp.get("description", "")
                    display = f"✏️ {label}"
                    if desc:
                        display += f" — {desc}"
                    self.persona_combo.addItem(display, name)
        except Exception:
            pass

        self.persona_combo.blockSignals(False)

    def _on_start_simulation(self):
        # 核心安全检查：如果用户已经点击了停止，或者循环已经关闭，坚决不启动新一轮
        if not self.loop_active or (self.agent_manager and self.agent_manager._stop_requested):
            return

        import db
        import random  # 1. 确保导入了 random 模块
        agents = db.get_all_agents()
        if not agents:
            QMessageBox.warning(self, "警告", "本地没有可用的 Agent，请先添加 Agent！")
            self.loop_active = False
            self._update_ui_states()
            return

        self._log("[SYSTEM] 正在向后端拉取电影信息...")
        
        def run_cycle():
            try:
                # 2. 核心优化：动态探测电影总数，计算总页数并执行随机分页拉取
                try:
                    # 先做一次极轻量级的查询（size=1），获取数据库里的真实电影总数
                    info_res = self.api_client.get_movies(page=1, size=1)
                    total_movies = 1500  # 兜底默认值
                    if isinstance(info_res, dict):
                        # 兼容不同的分页返回 JSON 格式
                        total_movies = info_res.get("total", info_res.get("totalElements", 1500))
                    
                    page_size = 100
                    # 计算一共有多少页
                    max_pages = max(1, (total_movies + page_size - 1) // page_size)
                    # 随机抽取一页
                    random_page = random.randint(1, max_pages)
                    
                    self._log(f"[SYSTEM] 探测到库中电影总数: {total_movies}，本次随机拉取第 {random_page}/{max_pages} 页...")
                    movies = self.api_client.get_movies(page=random_page, size=page_size)

                    # 核心修复：将本页拿到的高保真电影数据存入管理器缓存中，供线程安全读取
                    movies_list = movies.get("items", []) if isinstance(movies, dict) else movies
                    self.agent_manager.movie_cache = {m["id"]: m for m in movies_list if "id" in m}
                except Exception as page_err:
                    self._log(f"[WARN] 动态随机分页失败: {page_err}，将降级拉取第 1 页。")
                    movies = self.api_client.get_movies(page=1, size=100)
                    self.agent_manager.movie_cache = {} # 降级清空

                # ---- 以下逻辑保持不变 ----
                def extract(res):
                    if isinstance(res, dict):
                        return [i["id"] for i in res.get("items", []) if "id" in i]
                    elif isinstance(res, list):
                        return [i["id"] for i in res if "id" in i]
                    return []

                m_ids = extract(movies)

                if not m_ids:
                    self._log("[ERROR] 本页无任何可用影视数据。")
                    self.loop_active = False
                    QTimer.singleShot(0, self._update_ui_states)
                    return

                self._log(f"[SYSTEM] 成功获取并过滤电影。启动多线程模拟评论...")
                
                # 在启动新一轮之前，重置停止请求状态
                self.agent_manager._stop_requested = False
                
                agent_ids = [a["agent_id"] for a in agents]
                self.agent_manager.run_simulation_cycle(
                    agent_ids=agent_ids,
                    movie_ids=m_ids,
                    actor_ids=[],
                    char_ids=[],
                    on_agent_done=lambda aid, stats: self._log(f"[INFO] 代理 #{aid} 模拟完成: 提交短评 {stats['reviews']} 条。")
                )
                
                # 重新应用界面状态约束
                QTimer.singleShot(0, self._update_ui_states)
            except Exception as e:
                self._log(f"[ERROR] 开启仿真模拟失败: {e}")
                self.loop_active = False
                QTimer.singleShot(0, self._update_ui_states)

        threading.Thread(target=run_cycle, daemon=True).start()

    def _on_stop_simulation(self):
        self.loop_active = False # 1. 核心：标志着循环被彻底中止
        if self.agent_manager:
            self.agent_manager.shutdown()
            self._log("[SYSTEM] 已向模拟线程池发送强制停止指令。")
        self._update_ui_states() # 2. 核心：立即更新按钮可用性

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
            gender_str = '保密'
            if agent.get('gender') == 1: gender_str = '男'
            elif agent.get('gender') == 2: gender_str = '女'

            info = f"""🤖 Agent #{agent.get('agent_id', agent_id)}

📛 用户名: {agent.get('username', '—')}
📧 邮箱: {agent.get('email', '—') or '—'}
👤 昵称: {agent.get('nickname', '—')}
🎂 年龄: {agent.get('age', 0)} 岁
🚻 性别: {gender_str}
💼 职业: {agent.get('occupation', '—')}

⭐ 兴趣标签: {', '.join(interests) if interests else '—'}
🎬 喜欢的电影题材: {agent.get('favorite_genres', '—') or '—'}
🚫 不喜欢的电影题材: {agent.get('disliked_genres', '—') or '—'}

📊 统计:
  • 已提交评论: {review_count} 条
  • 状态: {'✅ 在线' if agent.get('token') else '⚫ 离线'}
"""
            self.detail_text.setPlainText(info)
        except Exception as e:
            self.detail_text.setPlainText(f"加载失败: {e}")

    def _refresh_agent_list(self):
        """定期刷新代理列表的方法。里面所有散乱的按钮控制逻辑现在已被统一移交。"""
        try:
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
                self.agent_list.addItem(item)

            self.agent_list.blockSignals(False)
            if current_row >= 0 and current_row < self.agent_list.count():
                self.agent_list.setCurrentRow(current_row)

            self.agent_count_label.setText(f"共 {len(agents)} 个 Agent")
            
            # 核心：使用统一状态机更新按钮，防止 3 秒刷新定时器破坏运行时按钮状态
            self._update_ui_states() 
        except Exception:
            pass

    def _log(self, message: str):
        self.log_bridge.new_log.emit(message)

    def _append_log(self, message: str):
        timestamp = datetime.now().strftime("%H:%M:%S")
        self.log_text.append(f"[{timestamp}] {message}")

    def _poll_logs(self):
        """轮询并智能监控底层仿真线程结束点"""
        if self.agent_manager:
            logs = self.agent_manager.get_logs()
            for msg in logs:
                timestamp = datetime.now().strftime("%H:%M:%S")
                self.log_text.append(f"[{timestamp}] {msg}")

            # 核心：只有在循环未关闭的前提下，一轮执行完毕后自动触发等待
            if self.loop_active and self.agent_manager.is_running() and self.agent_manager.are_all_tasks_done():
                self.agent_manager._running = False # 重置底层，准备承接下一轮运行
                
                if self.loop_active: # 再次安全检测
                    self._log("[SYSTEM] 本轮模拟已全部结束。即将自动开启下一轮评论模拟（等待 5 秒）...")
                    QTimer.singleShot(5000, self._on_start_simulation)
                else:
                    self._update_ui_states()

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
                self, "确认退出", "模拟正在运行中，确定要退出吗？",
                QMessageBox.Yes | QMessageBox.No, QMessageBox.No
            )
            if reply == QMessageBox.No:
                event.ignore()
                return
            self.agent_manager.shutdown()

        self.log_timer.stop()
        self.refresh_timer.stop()
        event.accept()

def main():
    app = QApplication(sys.argv)
    app.setApplicationName("AgentSimulation")
    window = SimulationWindow()
    window.show()
    sys.exit(app.exec())

if __name__ == "__main__":
    main()
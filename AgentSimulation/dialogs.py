"""Agent profile and persona-template dialogs."""

import json
import uuid

from PySide6.QtCore import QSignalBlocker, Qt
from PySide6.QtGui import QFont
from PySide6.QtWidgets import (
    QCheckBox,
    QComboBox,
    QDialog,
    QFormLayout,
    QGridLayout,
    QGroupBox,
    QHBoxLayout,
    QInputDialog,
    QLabel,
    QLineEdit,
    QListWidget,
    QListWidgetItem,
    QMessageBox,
    QPushButton,
    QSpinBox,
    QVBoxLayout,
)

import db
from agent_manager import AgentManager

ALL_INTERESTS = (
    "动作 冒险 奇幻 科幻 悬疑 推理 恐怖 惊悚 战争 历史 犯罪 校园 青春 职场 日常 音乐 "
    "体育 浪漫 喜剧 治愈 爱情 剧情 纪录片 动漫 二次元 家庭 武侠 古装 都市"
).split()

COMMON_OCCUPATIONS = (
    "学生 上班族 自由职业 教师 工程师 设计师 程序员 医生 公务员 会计 影评人 画师 "
    "UP主 作家 律师 护士 销售 个体户"
).split()


class GenreChoices(QGroupBox):
    """Four-column checklist retaining the preset order and any custom tags."""

    def __init__(self, title: str, selected: list[str]):
        super().__init__(title)
        self.checks: dict[str, QCheckBox] = {}
        self.rows = QGridLayout()
        self.content = QVBoxLayout(self)
        self.content.addLayout(self.rows)
        for name in dict.fromkeys([*ALL_INTERESTS, *selected]):
            self.add_choice(name).setChecked(name in selected)

    def add_choice(self, name: str) -> QCheckBox:
        """Append a choice once and return the corresponding checkbox."""
        if name in self.checks:
            return self.checks[name]
        check = QCheckBox(name)
        row, column = divmod(len(self.checks), 4)
        self.rows.addWidget(check, row, column)
        self.checks[name] = check
        return check

    def selected(self) -> list[str]:
        """Return checked values in display order."""
        return [name for name, check in self.checks.items() if check.isChecked()]


class CustomAgentDialog(QDialog):
    """Dialog for creating or editing a custom Agent with exact attributes.

    Pass agent_data={'agent_id':..., 'username':..., ...} for edit mode.
    """

    def __init__(self, agent_manager: AgentManager, parent=None, agent_data: dict | None = None):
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

    def _setup_ui(self, agent_data: dict | None):
        layout = QVBoxLayout(self)
        layout.setSpacing(12)
        layout.addWidget(self._basic_info(agent_data or {}))
        self._setup_genres(layout, agent_data or {})
        layout.addLayout(self._buttons())

    def _basic_info(self, agent_data: dict) -> QGroupBox:
        basic_group = QGroupBox("基本信息")
        form = QFormLayout(basic_group)
        form.setSpacing(8)

        default_username = agent_data.get("username", f"agent_{uuid.uuid4().hex[:8]}")
        default_nickname = (
            agent_data.get("nickname", "") if agent_data else AgentManager.random_nickname()
        )
        default_age = agent_data.get("age", 25)
        default_gender = agent_data.get("gender", 0)
        default_occupation = agent_data.get("occupation", "观众")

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

        default_email = agent_data.get("email", "")
        if not default_email:
            default_email = f"{default_username}@example.com"
        self.email_edit = QLineEdit(default_email)
        self.email_edit.setPlaceholderText("邮箱地址")
        form.addRow("邮箱:", self.email_edit)

        return basic_group

    def _setup_genres(self, layout: QVBoxLayout, agent_data: dict):
        try:
            interests = json.loads(agent_data.get("interests_json", "[]"))
        except (json.JSONDecodeError, TypeError):
            interests = []
        if not isinstance(interests, list) or not all(isinstance(name, str) for name in interests):
            interests = []
        self.likes = GenreChoices("喜欢的电影题材（勾选即可）", interests)
        raw = agent_data.get("disliked_genres") or ""
        dislikes = [s.strip() for s in raw.replace(",", "、").split("、") if s.strip()]
        self.dislikes = GenreChoices("不喜欢的电影题材（勾选即可）", dislikes)

        # Stored favorite_genres can differ from interests_json. Keep both original
        # strings on an unrelated profile edit until the selection actually changes.
        self.favorite_genres = agent_data.get("favorite_genres") or ""
        self.disliked_genres = raw
        for check in self.likes.checks.values():
            check.toggled.connect(self._likes_changed)
        for check in self.dislikes.checks.values():
            check.toggled.connect(self._dislikes_changed)

        custom_interest_layout = QHBoxLayout()
        self.custom_interest_edit = QLineEdit()
        self.custom_interest_edit.setPlaceholderText("输入自定义兴趣标签...")
        custom_interest_layout.addWidget(self.custom_interest_edit)
        add_interest_btn = QPushButton("➕ 添加")
        add_interest_btn.clicked.connect(self._add_custom_interest)
        custom_interest_layout.addWidget(add_interest_btn)
        self.likes.content.addLayout(custom_interest_layout)
        layout.addWidget(self.likes)
        layout.addWidget(self.dislikes)

    def _buttons(self) -> QHBoxLayout:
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

        return btn_layout

    def _add_custom_interest(self):
        text = self.custom_interest_edit.text().strip()
        if not text:
            return
        if text not in self.likes.checks:
            self.likes.add_choice(text).toggled.connect(self._likes_changed)
        self.likes.checks[text].setChecked(True)
        self.custom_interest_edit.clear()

    def _likes_changed(self):
        self._sync_genres(self.likes, self.dislikes)

    def _dislikes_changed(self):
        self._sync_genres(self.dislikes, self.likes)

    def _sync_genres(self, changed: GenreChoices, opposite: GenreChoices):
        """Resolve conflicts in favor of the group the user just changed."""
        for name in changed.selected():
            check = opposite.checks.get(name)
            if check and check.isChecked():
                with QSignalBlocker(check):
                    check.setChecked(False)
        self.favorite_genres = "、".join(self.likes.selected())
        self.disliked_genres = "、".join(self.dislikes.selected())

    def _get_form_data(self) -> dict:
        interests = self.likes.selected()
        return {
            "username": self.username_edit.text().strip(),
            "nickname": self.nickname_edit.text().strip(),
            "age": self.age_spin.value(),
            "gender": self.gender_combo.currentData(),
            "occupation": self.occupation_combo.currentText().strip(),
            "interests_json": json.dumps(interests, ensure_ascii=False),
            "interests": interests,
            "favorite_genres": self.favorite_genres.strip(),
            "disliked_genres": self.disliked_genres.strip(),
            "email": self.email_edit.text().strip(),
        }

    def _create_agent(self):
        data = self._get_form_data()
        if not data["username"] or not data["nickname"]:
            QMessageBox.warning(self, "提示", "用户名和昵称不能为空！")
            return

        fields = {key: value for key, value in data.items() if key not in {"username", "interests"}}
        interests = ", ".join(data["interests"]) or "—"
        if self.edit_mode:
            try:
                updated = db.update_agent(self.edit_agent_id, **fields)
                if updated:
                    QMessageBox.information(
                        self,
                        "更新成功",
                        f"Agent #{self.edit_agent_id} 信息已更新！\n"
                        f"昵称: {data['nickname']}\n"
                        f"兴趣: {interests}\n\n"
                        f"💡 提示：点击「同步到后端」可将更新推送到服务器。",
                    )
                    self.accept()
                else:
                    QMessageBox.warning(self, "提示", "未检测到任何更改。")
            except Exception as e:
                QMessageBox.critical(self, "更新失败", f"更新 Agent 失败:\n{e}")
        else:
            try:
                agent_id = self.agent_manager.create_agent_with_attrs(
                    username=data["username"],
                    password=f"pass_{uuid.uuid4().hex[:12]}",
                    **fields,
                )
                QMessageBox.information(
                    self,
                    "创建成功",
                    f"自定义 Agent 创建成功！\n\n"
                    f"Agent ID: {agent_id}\n"
                    f"用户名: {data['username']}\n"
                    f"昵称: {data['nickname']}\n"
                    f"兴趣: {interests}",
                )
                self.accept()
            except Exception as e:
                QMessageBox.critical(self, "创建失败", f"创建 Agent 失败:\n{e}")

    def _save_as_persona(self):
        data = self._get_form_data()
        name, ok = QInputDialog.getText(
            self, "保存人设模板", "请输入模板标识名称（英文，如 horror_fan）：", text="my_persona"
        )
        if not ok or not name.strip():
            return

        label, ok2 = QInputDialog.getText(
            self,
            "保存人设模板",
            "请输入模板显示名称（中文，如 恐怖片爱好者）：",
            text=f"自定义-{data['nickname']}",
        )
        if not ok2 or not label.strip():
            return

        try:
            gender_ratio = "equal"
            if data["gender"] == 1:
                gender_ratio = "male"
            elif data["gender"] == 2:
                gender_ratio = "female"

            db.save_custom_persona(
                name=name.strip(),
                label=label.strip(),
                description=f"自定义模板（基于 {data['username']}）",
                age_min=max(10, data["age"] - 10),
                age_max=min(100, data["age"] + 20),
                occupations_json=json.dumps([data["occupation"]], ensure_ascii=False),
                interests_json=data["interests_json"],
                gender_ratio=gender_ratio,
            )
            QMessageBox.information(
                self,
                "保存成功",
                f"人设模板「{label.strip()}」已保存！\n下次可从人设下拉框中选择使用。",
            )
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
        self.persona_list.clear()
        try:
            personas = db.get_all_custom_personas()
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
                f"  年龄: {p.get('age_min', 18)}-{p.get('age_max', 60)} | "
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
            self,
            "确认删除",
            "确定要删除这个人设模板吗？\n已有 Agent 不受影响。",
            QMessageBox.Yes | QMessageBox.No,
            QMessageBox.No,
        )
        if reply == QMessageBox.Yes:
            try:
                db.delete_custom_persona(persona_id)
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

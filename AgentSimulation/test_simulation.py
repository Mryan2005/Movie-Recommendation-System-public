"""Offscreen regression checks. Run with python -m pytest in AgentSimulation."""

import os
from unittest.mock import Mock, call

import pytest
from PySide6.QtCore import QEventLoop, QThread, QTimer
from PySide6.QtWidgets import QApplication, QDialog, QMessageBox

import db
import simulation
from agent_manager import AgentManager
from dialogs import CustomAgentDialog, PersonaManagerDialog
from main import SimulationWindow
from simulation import SimulationLoop, load_movie_page


@pytest.fixture(scope="module", autouse=True)
def app():
    """Use Qt's built-in headless platform, with no display or pytest-qt plugin."""
    os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
    return QApplication.instance() or QApplication([])


@pytest.fixture
def local_agents(monkeypatch):
    agent = {"agent_id": 12, "username": "sample", "nickname": "影迷", "token": "fake"}
    monkeypatch.setattr(db, "init_db", Mock())
    monkeypatch.setattr(db, "get_all_agents", Mock(return_value=[agent]))
    monkeypatch.setattr(db, "get_agent", Mock(return_value=agent))
    monkeypatch.setattr(db, "get_all_custom_personas", Mock(return_value=[]))
    monkeypatch.setattr(db, "get_review_count", Mock(return_value=0))
    return agent


@pytest.mark.parametrize("field", ["total", "totalElements"])
def test_probe_and_partial_last_page(monkeypatch, field):
    client = Mock()
    last_page = Mock(return_value=3)
    monkeypatch.setattr(simulation.random, "randint", last_page)
    film = {"id": 5, "title": "电影"}
    client.get_movies.side_effect = [{field: 201}, {"items": [film, {"title": "无编号"}]}]
    assert load_movie_page(client, Mock()) == ([5], {5: film})
    last_page.assert_called_once_with(1, 3)
    assert client.get_movies.call_args_list == [call(page=1, size=1), call(page=3, size=100)]


def test_failed_probe_uses_first_page_without_caching():
    client = Mock()
    client.get_movies.side_effect = [TimeoutError(), [{"id": 8}]]
    assert load_movie_page(client, Mock()) == ([8], {})
    client.get_movies.assert_called_with(page=1, size=100)


def test_custom_genres_are_visible_unique_and_exclusive(monkeypatch):
    manager = Mock()
    dialog = CustomAgentDialog(manager)
    assert dialog._get_form_data()["interests"] == []
    dialog.likes.checks["科幻"].click()
    dialog.dislikes.checks["科幻"].click()
    for _ in range(2):
        dialog.custom_interest_edit.setText(" 公路电影 ")
        dialog._add_custom_interest()
    assert dialog.likes.checks["公路电影"].parentWidget() is dialog.likes
    monkeypatch.setattr(QMessageBox, "information", Mock())
    dialog._create_agent()
    payload = manager.create_agent_with_attrs.call_args.kwargs
    assert payload["interests_json"] == '["公路电影"]'
    assert payload["favorite_genres"] == "公路电影"
    assert payload["disliked_genres"] == "科幻"
    assert "interests" not in payload
    assert dialog.result() == QDialog.DialogCode.Accepted


def test_editing_nickname_does_not_clear_genres(monkeypatch, local_agents):
    local_agents.update(
        interests_json='["纪录片"]', favorite_genres="电影", disliked_genres="恐怖,其他"
    )
    update = Mock(return_value=True)
    monkeypatch.setattr(db, "update_agent", update)
    monkeypatch.setattr(QMessageBox, "information", Mock())
    dialog = CustomAgentDialog(Mock(), agent_data=local_agents)
    assert dialog.username_edit.isReadOnly()
    assert dialog.dislikes.selected() == ["恐怖", "其他"]
    dialog.nickname_edit.setText("新名字")
    dialog._create_agent()
    assert update.call_args.args == (12,)
    fields = update.call_args.kwargs
    assert fields["nickname"] == "新名字"
    assert fields["favorite_genres"] == "电影"
    assert fields["disliked_genres"] == "恐怖,其他"


def test_window_starts_and_stops_without_real_services(monkeypatch, local_agents):
    monkeypatch.setattr(simulation, "Thread", Mock())
    window = SimulationWindow()
    assert window.agent_list.count() == 1
    assert window.persona_combo.count() == len(AgentManager.PERSONAS)
    assert PersonaManagerDialog(window).persona_list.count() == 0
    window.start_btn.click()
    assert window.stop_btn.isEnabled()
    assert not window.start_btn.isEnabled()
    window.stop_btn.click()
    assert not window.stop_btn.isEnabled()
    assert window.start_btn.isEnabled()
    window.close()


def test_stale_fetch_cannot_start_after_stop_and_restart(monkeypatch, local_agents):
    threads = Mock()
    monkeypatch.setattr(simulation, "Thread", threads)
    manager = Mock()
    manager.api_client.get_movies.side_effect = [{"total": 1}, [{"id": 3}], {"total": 0}, []]
    loop = SimulationLoop(manager)
    loop.start()
    stale = threads.call_args.kwargs
    loop.stop()
    loop.start()
    current = threads.call_args.kwargs
    stale["target"](*stale["args"])
    assert loop.active
    current["target"](*current["args"])
    assert not loop.active
    manager.run_simulation_cycle.assert_not_called()


def test_completed_cycle_is_released_only_once():
    manager = AgentManager(Mock(), Mock())
    manager.run_simulation_cycle([], [], [], [])
    assert manager.finish_completed_cycle()
    assert not manager.is_running()
    assert not manager.finish_completed_cycle()


def test_page_is_queued_back_to_ui_thread(app, local_agents):
    events = QEventLoop()
    manager = Mock()
    manager.api_client.get_movies.side_effect = [{"total": 1}, {"items": [{"id": 3}]}]
    manager.get_logs.return_value = []
    manager.finish_completed_cycle.return_value = True
    threads = []

    def submit(**kwargs):
        threads.append(QThread.currentThread())
        events.quit()

    manager.run_simulation_cycle.side_effect = submit
    loop = SimulationLoop(manager)
    timeout = QTimer()
    timeout.setSingleShot(True)
    timeout.timeout.connect(events.quit)
    timeout.start(3000)
    loop.start()
    events.exec()
    timeout.stop()

    assert threads == [app.thread()]
    assert manager.run_simulation_cycle.call_args.kwargs["agent_ids"] == [12]
    assert manager.run_simulation_cycle.call_args.kwargs["movie_ids"] == [3]
    assert manager.movie_cache == {3: {"id": 3}}
    loop.poll()
    assert loop._pause.isActive()
    loop.stop()
    assert not loop._pause.isActive()


def test_remote_delete_failure_leaves_local_agent(monkeypatch, local_agents):
    monkeypatch.setattr(QMessageBox, "question", Mock(return_value=QMessageBox.Yes))
    error_dialog = Mock()
    monkeypatch.setattr(QMessageBox, "critical", error_dialog)
    monkeypatch.setattr(db, "delete_agent", Mock())
    thread = Mock()
    monkeypatch.setattr("main.threading.Thread", thread)
    window = SimulationWindow()
    window.agent_list.setCurrentRow(0)
    window.api_client.delete_user = Mock(side_effect=RuntimeError("offline"))
    window.delete_agent_btn.click()
    thread.call_args.kwargs["target"]()
    assert "offline" in error_dialog.call_args.args[-1]
    db.delete_agent.assert_not_called()
    window.close()

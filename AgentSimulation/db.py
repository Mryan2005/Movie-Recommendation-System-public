#!/usr/bin/env python3
"""SQLite database layer for the Agent Simulation System.

Stores agent profiles, review records, and memory items locally so the GUI
can display simulation state without round-tripping to the Java backend.
"""

from __future__ import annotations

import sqlite3
import os
from datetime import datetime
from typing import Optional

from models import Agent, ReviewRecord, MemoryItem

DB_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "agent_simulation.db")


def _get_conn() -> sqlite3.Connection:
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    conn.execute("PRAGMA foreign_keys=ON")
    return conn


def init_db() -> None:
    """Create tables if they do not exist."""
    with _get_conn() as conn:
        conn.executescript("""
            CREATE TABLE IF NOT EXISTS agents (
                id              INTEGER PRIMARY KEY AUTOINCREMENT,
                username        TEXT NOT NULL UNIQUE,
                password        TEXT NOT NULL,
                nickname        TEXT NOT NULL DEFAULT '',
                email           TEXT NOT NULL DEFAULT '',
                age             INTEGER NOT NULL DEFAULT 25,
                sex             INTEGER NOT NULL DEFAULT 0,
                occupation      TEXT NOT NULL DEFAULT '',
                interests       TEXT NOT NULL DEFAULT '',
                persona_type    TEXT NOT NULL DEFAULT 'general',
                token           TEXT NOT NULL DEFAULT '',
                is_logged_in    INTEGER NOT NULL DEFAULT 0,
                db_user_id      INTEGER,
                created_at      TEXT NOT NULL DEFAULT '',
                updated_at      TEXT NOT NULL DEFAULT ''
            );

            CREATE TABLE IF NOT EXISTS review_records (
                id              INTEGER PRIMARY KEY AUTOINCREMENT,
                agent_id        INTEGER NOT NULL,
                content_type    TEXT NOT NULL,
                content_id      INTEGER NOT NULL,
                content_title   TEXT NOT NULL DEFAULT '',
                rating          INTEGER NOT NULL DEFAULT 0,
                rationale       TEXT NOT NULL DEFAULT '',
                is_blocked      INTEGER NOT NULL DEFAULT 0,
                created_at      TEXT NOT NULL DEFAULT '',
                FOREIGN KEY (agent_id) REFERENCES agents(id) ON DELETE CASCADE
            );

            CREATE TABLE IF NOT EXISTS memory_items (
                id              INTEGER PRIMARY KEY AUTOINCREMENT,
                agent_id        INTEGER NOT NULL,
                content_type    TEXT NOT NULL,
                content_id      INTEGER NOT NULL,
                content_title   TEXT NOT NULL DEFAULT '',
                memory_type     TEXT NOT NULL DEFAULT '',
                detail          TEXT NOT NULL DEFAULT '',
                created_at      TEXT NOT NULL DEFAULT '',
                FOREIGN KEY (agent_id) REFERENCES agents(id) ON DELETE CASCADE
            );

            CREATE TABLE IF NOT EXISTS favorite_records (
                id              INTEGER PRIMARY KEY AUTOINCREMENT,
                agent_id        INTEGER NOT NULL,
                content_type    TEXT NOT NULL,
                content_id      INTEGER NOT NULL,
                content_title   TEXT NOT NULL DEFAULT '',
                created_at      TEXT NOT NULL DEFAULT '',
                FOREIGN KEY (agent_id) REFERENCES agents(id) ON DELETE CASCADE
            );
        """)


# ── Agent CRUD ──────────────────────────────────────────────────────

def save_agent(agent: Agent) -> int:
    """Insert a new agent row and return its id."""
    now = datetime.now().isoformat(timespec="seconds")
    with _get_conn() as conn:
        cur = conn.execute(
            """INSERT INTO agents
               (username, password, nickname, email, age, sex,
                occupation, interests, persona_type, token, is_logged_in,
                db_user_id, created_at, updated_at)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
            (agent.username, agent.password, agent.nickname, agent.email,
             agent.age, agent.sex, agent.occupation, agent.interests,
             agent.persona_type, agent.token, 1 if agent.is_logged_in else 0,
             agent.db_user_id, now, now),
        )
        return cur.lastrowid  # type: ignore[return-value]


def get_agent(agent_id: int) -> Optional[Agent]:
    """Retrieve a single agent by local id."""
    with _get_conn() as conn:
        row = conn.execute(
            "SELECT * FROM agents WHERE id = ?", (agent_id,)
        ).fetchone()
    return _row_to_agent(row) if row else None


def get_agent_by_username(username: str) -> Optional[Agent]:
    """Retrieve a single agent by username."""
    with _get_conn() as conn:
        row = conn.execute(
            "SELECT * FROM agents WHERE username = ?", (username,)
        ).fetchone()
    return _row_to_agent(row) if row else None


def get_all_agents() -> list[Agent]:
    """Return every agent sorted by id."""
    with _get_conn() as conn:
        rows = conn.execute(
            "SELECT * FROM agents ORDER BY id"
        ).fetchall()
    return [_row_to_agent(r) for r in rows]


def update_agent_token(agent_id: int, token: str, db_user_id: int) -> None:
    """Persist the JWT token and backend user id after a successful login."""
    now = datetime.now().isoformat(timespec="seconds")
    with _get_conn() as conn:
        conn.execute(
            """UPDATE agents
               SET token = ?, db_user_id = ?, is_logged_in = 1, updated_at = ?
               WHERE id = ?""",
            (token, db_user_id, now, agent_id),
        )


def delete_agent(agent_id: int) -> None:
    """Remove an agent and its associated records."""
    with _get_conn() as conn:
        conn.execute("DELETE FROM review_records WHERE agent_id = ?", (agent_id,))
        conn.execute("DELETE FROM memory_items WHERE agent_id = ?", (agent_id,))
        conn.execute("DELETE FROM favorite_records WHERE agent_id = ?", (agent_id,))
        conn.execute("DELETE FROM agents WHERE id = ?", (agent_id,))


def clear_all_agents() -> None:
    """Delete every agent, review, and memory row."""
    with _get_conn() as conn:
        conn.executescript("""
            DELETE FROM review_records;
            DELETE FROM memory_items;
            DELETE FROM favorite_records;
            DELETE FROM agents;
        """)


# ── Review helpers ──────────────────────────────────────────────────

def save_review(review: ReviewRecord) -> int:
    """Persist a review record and return its id."""
    now = datetime.now().isoformat(timespec="seconds")
    with _get_conn() as conn:
        cur = conn.execute(
            """INSERT INTO review_records
               (agent_id, content_type, content_id, content_title,
                rating, rationale, is_blocked, created_at)
               VALUES (?,?,?,?,?,?,?,?)""",
            (review.agent_id, review.content_type, review.content_id,
             review.content_title, review.rating, review.rationale,
             1 if review.is_blocked else 0, now),
        )
        return cur.lastrowid  # type: ignore[return-value]


def has_reviewed(agent_id: int, content_type: str, content_id: int) -> bool:
    """Check whether an agent has already reviewed the given item."""
    with _get_conn() as conn:
        row = conn.execute(
            "SELECT 1 FROM review_records WHERE agent_id=? AND content_type=? AND content_id=?",
            (agent_id, content_type, content_id),
        ).fetchone()
    return row is not None


def get_review_count(agent_id: int) -> int:
    """Return total number of reviews submitted by an agent."""
    with _get_conn() as conn:
        row = conn.execute(
            "SELECT COUNT(*) AS cnt FROM review_records WHERE agent_id=?",
            (agent_id,),
        ).fetchone()
    return row["cnt"] if row else 0


def get_reviews_by_type_count(agent_id: int) -> dict[str, int]:
    """Return review counts broken down by content_type."""
    with _get_conn() as conn:
        rows = conn.execute(
            "SELECT content_type, COUNT(*) AS cnt FROM review_records WHERE agent_id=? GROUP BY content_type",
            (agent_id,),
        ).fetchall()
    return {r["content_type"]: r["cnt"] for r in rows}


def get_favorite_count(agent_id: int) -> int:
    """Return total number of favorite records for an agent."""
    with _get_conn() as conn:
        row = conn.execute(
            "SELECT COUNT(*) AS cnt FROM favorite_records WHERE agent_id=?",
            (agent_id,),
        ).fetchone()
    return row["cnt"] if row else 0


# ── Favorite helpers ────────────────────────────────────────────────

def save_favorite(agent_id: int, content_type: str, content_id: int, content_title: str) -> int:
    """Persist a favorite record."""
    now = datetime.now().isoformat(timespec="seconds")
    with _get_conn() as conn:
        cur = conn.execute(
            """INSERT INTO favorite_records (agent_id, content_type, content_id, content_title, created_at)
               VALUES (?,?,?,?,?)""",
            (agent_id, content_type, content_id, content_title, now),
        )
        return cur.lastrowid  # type: ignore[return-value]


# ── Memory helpers ──────────────────────────────────────────────────

def save_memory(item: MemoryItem) -> int:
    """Persist a memory item and return its id."""
    now = datetime.now().isoformat(timespec="seconds")
    with _get_conn() as conn:
        cur = conn.execute(
            """INSERT INTO memory_items
               (agent_id, content_type, content_id, content_title,
                memory_type, detail, created_at)
               VALUES (?,?,?,?,?,?,?)""",
            (item.agent_id, item.content_type, item.content_id,
             item.content_title, item.memory_type, item.detail, now),
        )
        return cur.lastrowid  # type: ignore[return-value]


def get_recent_reviews(agent_id: int, limit: int = 5) -> list[dict]:
    """Return the most recent *limit* reviews for an agent as plain dicts."""
    with _get_conn() as conn:
        rows = conn.execute(
            """SELECT content_type, content_title, rating, rationale, created_at
               FROM review_records
               WHERE agent_id = ?
               ORDER BY id DESC LIMIT ?""",
            (agent_id, limit),
        ).fetchall()
    return [dict(r) for r in rows]


# ── Internal helpers ────────────────────────────────────────────────

def _row_to_agent(row: sqlite3.Row) -> Agent:
    return Agent(
        id=row["id"],
        username=row["username"],
        password=row["password"],
        nickname=row["nickname"],
        email=row["email"],
        age=row["age"],
        sex=row["sex"],
        occupation=row["occupation"],
        interests=row["interests"],
        persona_type=row["persona_type"],
        token=row["token"],
        is_logged_in=bool(row["is_logged_in"]),
        db_user_id=row["db_user_id"],
        created_at=row["created_at"],
        updated_at=row["updated_at"],
    )

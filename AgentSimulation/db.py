"""SQLite database manager for the Agent Simulation System."""
from __future__ import annotations

import sqlite3
import os
from datetime import datetime
from typing import Optional

# Configurable DB path
DB_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "agent_simulation.db")

def get_connection():
    conn = sqlite3.connect(DB_PATH, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    return conn

def init_db():
    conn = get_connection()
    conn.executescript("""
        CREATE TABLE IF NOT EXISTS agents (agent_id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE NOT NULL, nickname TEXT DEFAULT '', age INTEGER DEFAULT 0, gender INTEGER DEFAULT 0, occupation TEXT DEFAULT '', interests_json TEXT DEFAULT '[]', password_hash TEXT NOT NULL, token TEXT, is_active INTEGER DEFAULT 1);
        CREATE TABLE IF NOT EXISTS agent_memory_reviews (id INTEGER PRIMARY KEY AUTOINCREMENT, agent_id INTEGER NOT NULL, target_type TEXT NOT NULL, target_id INTEGER NOT NULL, content TEXT NOT NULL, created_at TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS agent_memory_items (agent_id INTEGER NOT NULL, target_type TEXT NOT NULL, target_id INTEGER NOT NULL, UNIQUE(agent_id, target_type, target_id));
    """)
    conn.commit(); conn.close()

def save_agent(username, password_hash, nickname="", age=0, gender=0, occupation="", interests_json="[]", token=None):
    conn = get_connection(); c = conn.cursor()
    c.execute("INSERT INTO agents (username,nickname,age,gender,occupation,interests_json,password_hash,token,is_active) VALUES (?,?,?,?,?,?,?,?,1)", (username,nickname,age,gender,occupation,interests_json,password_hash,token))
    conn.commit(); aid = c.lastrowid; conn.close(); return aid

def get_agent(agent_id):
    conn = get_connection(); c = conn.cursor()
    c.execute("SELECT * FROM agents WHERE agent_id=?", (agent_id,)); row = c.fetchone(); conn.close()
    return dict(row) if row else None

def get_all_agents():
    conn = get_connection(); c = conn.cursor()
    c.execute("SELECT * FROM agents WHERE is_active=1 ORDER BY agent_id"); rows = c.fetchall(); conn.close()
    return [dict(r) for r in rows]

def update_agent_token(agent_id, token):
    conn = get_connection(); c = conn.cursor()
    c.execute("UPDATE agents SET token=? WHERE agent_id=?", (token, agent_id)); conn.commit(); conn.close()

def save_review(agent_id, target_type, target_id, content):
    conn = get_connection(); c = conn.cursor(); now = datetime.now().isoformat()
    c.execute("INSERT INTO agent_memory_reviews (agent_id,target_type,target_id,content,created_at) VALUES (?,?,?,?,?)", (agent_id,target_type,target_id,content,now))
    c.execute("INSERT OR IGNORE INTO agent_memory_items (agent_id,target_type,target_id) VALUES (?,?,?)", (agent_id,target_type,target_id))
    conn.commit(); conn.close()

def has_reviewed(agent_id, target_type, target_id):
    conn = get_connection(); c = conn.cursor()
    c.execute("SELECT 1 FROM agent_memory_items WHERE agent_id=? AND target_type=? AND target_id=?", (agent_id,target_type,target_id))
    r = c.fetchone(); conn.close(); return r is not None

def get_review_count(agent_id):
    conn = get_connection(); c = conn.cursor()
    c.execute("SELECT COUNT(*) as cnt FROM agent_memory_reviews WHERE agent_id=?", (agent_id,)); r = c.fetchone(); conn.close()
    return r["cnt"] if r else 0

def get_connection() -> sqlite3.Connection:
    """Get a thread-safe database connection."""
    conn = sqlite3.connect(DB_PATH, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    conn.execute("PRAGMA busy_timeout=5000")
    return conn


def init_db():
    """Create tables if they don't exist."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.executescript("""
        CREATE TABLE IF NOT EXISTS agents (
            agent_id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT UNIQUE NOT NULL,
            nickname TEXT DEFAULT '',
            age INTEGER DEFAULT 0,
            gender INTEGER DEFAULT 0,
            occupation TEXT DEFAULT '',
            interests_json TEXT DEFAULT '[]',
            password_hash TEXT NOT NULL,
            token TEXT,
            is_active INTEGER DEFAULT 1
        );

        CREATE TABLE IF NOT EXISTS agent_memory_reviews (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            agent_id INTEGER NOT NULL,
            target_type TEXT NOT NULL,
            target_id INTEGER NOT NULL,
            content TEXT NOT NULL,
            created_at TEXT NOT NULL,
            FOREIGN KEY (agent_id) REFERENCES agents(agent_id)
        );

        CREATE TABLE IF NOT EXISTS agent_memory_items (
            agent_id INTEGER NOT NULL,
            target_type TEXT NOT NULL,
            target_id INTEGER NOT NULL,
            UNIQUE(agent_id, target_type, target_id),
            FOREIGN KEY (agent_id) REFERENCES agents(agent_id)
        );
    """)

    conn.commit()
    conn.close()


# ---- Agent CRUD ----

def save_agent(username: str, password_hash: str, nickname: str = "",
               age: int = 0, gender: int = 0, occupation: str = "",
               interests_json: str = "[]", token: Optional[str] = None) -> int:
    """Insert a new agent and return its ID."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("""
        INSERT INTO agents (username, nickname, age, gender, occupation,
                           interests_json, password_hash, token, is_active)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)
    """, (username, nickname, age, gender, occupation, interests_json, password_hash, token))
    conn.commit()
    agent_id = cursor.lastrowid
    conn.close()
    return agent_id


def get_agent(agent_id: int) -> Optional[dict]:
    """Get an agent by ID."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT * FROM agents WHERE agent_id = ?", (agent_id,))
    row = cursor.fetchone()
    conn.close()
    return dict(row) if row else None


def get_all_agents() -> list[dict]:
    """Get all active agents."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT * FROM agents WHERE is_active = 1 ORDER BY agent_id")
    rows = cursor.fetchall()
    conn.close()
    return [dict(row) for row in rows]


def get_agent_by_username(username: str) -> Optional[dict]:
    """Find agent by username."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT * FROM agents WHERE username = ?", (username,))
    row = cursor.fetchone()
    conn.close()
    return dict(row) if row else None


def update_agent_token(agent_id: int, token: str):
    """Update an agent's JWT token."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("UPDATE agents SET token = ? WHERE agent_id = ?", (token, agent_id))
    conn.commit()
    conn.close()


def delete_agent(agent_id: int):
    """Soft-delete an agent."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("UPDATE agents SET is_active = 0 WHERE agent_id = ?", (agent_id,))
    conn.commit()
    conn.close()


def clear_all_agents():
    """Remove all agents (for testing)."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("DELETE FROM agent_memory_items")
    cursor.execute("DELETE FROM agent_memory_reviews")
    cursor.execute("DELETE FROM agents")
    conn.commit()
    conn.close()


# ---- Memory / Dedup ----

def save_review(agent_id: int, target_type: str, target_id: int, content: str):
    """Record a submitted review and mark as reviewed."""
    conn = get_connection()
    cursor = conn.cursor()
    now = datetime.now().isoformat()
    cursor.execute("""
        INSERT INTO agent_memory_reviews (agent_id, target_type, target_id, content, created_at)
        VALUES (?, ?, ?, ?, ?)
    """, (agent_id, target_type, target_id, content, now))
    cursor.execute("""
        INSERT OR IGNORE INTO agent_memory_items (agent_id, target_type, target_id)
        VALUES (?, ?, ?)
    """, (agent_id, target_type, target_id))
    conn.commit()
    conn.close()


def has_reviewed(agent_id: int, target_type: str, target_id: int) -> bool:
    """Check if an agent has already reviewed a target."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("""
        SELECT 1 FROM agent_memory_items
        WHERE agent_id = ? AND target_type = ? AND target_id = ?
    """, (agent_id, target_type, target_id))
    result = cursor.fetchone() is not None
    conn.close()
    return result


def get_review_count(agent_id: int) -> int:
    """Get total number of reviews submitted by an agent."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT COUNT(*) as cnt FROM agent_memory_reviews WHERE agent_id = ?", (agent_id,))
    row = cursor.fetchone()
    conn.close()
    return row["cnt"] if row else 0


def get_reviews_by_type_count(agent_id: int, target_type: str) -> int:
    """Get review count for a specific type."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute(
        "SELECT COUNT(*) as cnt FROM agent_memory_reviews WHERE agent_id = ? AND target_type = ?",
        (agent_id, target_type)
    )
    row = cursor.fetchone()
    conn.close()
    return row["cnt"] if row else 0


def get_favorite_count(agent_id: int) -> int:
    """Count favorited movies for an agent."""
    conn = get_connection()
    cursor = conn.cursor()
    cursor.execute(
        "SELECT COUNT(*) as cnt FROM agent_memory_items WHERE agent_id = ? AND target_type = 'favorite'",
        (agent_id,)
    )
    row = cursor.fetchone()
    conn.close()
    return row["cnt"] if row else 0

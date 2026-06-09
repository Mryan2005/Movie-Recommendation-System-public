import sqlite3, os, json
from datetime import datetime
from typing import Optional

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

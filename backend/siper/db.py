"""SQLite storage. Table names follow the domain model (Assignment 1)."""
import csv
import sqlite3
import threading
from pathlib import Path

SCHEMA = """
CREATE TABLE IF NOT EXISTS subscriber (
    subscriber_id     INTEGER PRIMARY KEY AUTOINCREMENT,
    phone_number      TEXT NOT NULL UNIQUE,
    name              TEXT NOT NULL,
    subscription_date TEXT NOT NULL,
    setup_complete    INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS verification_code (
    phone_number TEXT PRIMARY KEY,
    code         TEXT NOT NULL,
    expires_at   REAL NOT NULL,
    attempts     INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS session (
    token         TEXT PRIMARY KEY,
    subscriber_id INTEGER NOT NULL REFERENCES subscriber(subscriber_id)
);
CREATE TABLE IF NOT EXISTS trusted_contact (
    contact_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    subscriber_id INTEGER NOT NULL REFERENCES subscriber(subscriber_id),
    name          TEXT NOT NULL,
    phone_number  TEXT NOT NULL,
    relationship  TEXT NOT NULL,
    UNIQUE (subscriber_id, phone_number)
);
CREATE TABLE IF NOT EXISTS caller (
    phone_number            TEXT PRIMARY KEY,
    country_code            TEXT NOT NULL,
    complaint_count         INTEGER NOT NULL DEFAULT 0,
    is_spoofed              INTEGER NOT NULL DEFAULT 0,
    is_verified_institution INTEGER NOT NULL DEFAULT 0,
    institution_name        TEXT
);
CREATE TABLE IF NOT EXISTS communication (
    communication_id INTEGER PRIMARY KEY AUTOINCREMENT,
    subscriber_id    INTEGER NOT NULL REFERENCES subscriber(subscriber_id),
    kind             TEXT NOT NULL CHECK (kind IN ('SMS', 'CALL')),
    caller_number    TEXT,
    content          TEXT,
    received_time    TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS risk_assessment (
    assessment_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    communication_id INTEGER NOT NULL UNIQUE REFERENCES communication(communication_id),
    risk_score       INTEGER NOT NULL,
    risk_level       TEXT NOT NULL,
    reasons          TEXT NOT NULL,
    assessment_time  TEXT NOT NULL
);
"""


class Database:
    """A small thread-safe wrapper around one SQLite connection."""

    def __init__(self, path: str | Path = ":memory:"):
        self._lock = threading.RLock()
        self.conn = sqlite3.connect(str(path), check_same_thread=False)
        self.conn.row_factory = sqlite3.Row
        self.conn.execute("PRAGMA foreign_keys = ON")
        self.conn.executescript(SCHEMA)

    def execute(self, sql: str, params: tuple = ()) -> sqlite3.Cursor:
        with self._lock:
            cur = self.conn.execute(sql, params)
            self.conn.commit()
            return cur

    def one(self, sql: str, params: tuple = ()) -> sqlite3.Row | None:
        with self._lock:
            return self.conn.execute(sql, params).fetchone()

    def all(self, sql: str, params: tuple = ()) -> list[sqlite3.Row]:
        with self._lock:
            return self.conn.execute(sql, params).fetchall()

    def load_callers(self, csv_path: Path) -> int:
        """Load caller records (complaints, spoofing, verified institutions)."""
        if not csv_path.exists():
            return 0
        count = 0
        with csv_path.open(encoding="utf-8") as f:
            for row in csv.DictReader(f):
                self.execute(
                    """INSERT OR REPLACE INTO caller
                       (phone_number, country_code, complaint_count, is_spoofed,
                        is_verified_institution, institution_name)
                       VALUES (?, ?, ?, ?, ?, ?)""",
                    (
                        row["phone_number"],
                        row["country_code"],
                        int(row["complaint_count"]),
                        int(row["is_spoofed"]),
                        int(row["is_verified_institution"]),
                        row.get("institution_name") or None,
                    ),
                )
                count += 1
        return count

"""A Sprint 1 database keeps working after the Sprint 2 update."""
import sqlite3

from siper.db import Database

SPRINT1_COMMUNICATION = """
CREATE TABLE communication (
    communication_id INTEGER PRIMARY KEY AUTOINCREMENT,
    subscriber_id    INTEGER NOT NULL,
    kind             TEXT NOT NULL,
    caller_number    TEXT,
    content          TEXT,
    received_time    TEXT NOT NULL
);
CREATE TABLE risk_assessment (
    assessment_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    communication_id INTEGER NOT NULL UNIQUE,
    risk_score       INTEGER NOT NULL,
    risk_level       TEXT NOT NULL,
    reasons          TEXT NOT NULL,
    assessment_time  TEXT NOT NULL
);
"""


def test_old_database_gets_the_new_columns(tmp_path):
    path = tmp_path / "siper.db"
    con = sqlite3.connect(path)
    con.executescript(SPRINT1_COMMUNICATION)
    con.execute("INSERT INTO communication (subscriber_id, kind, received_time) VALUES (1, 'SMS', 'x')")
    con.commit()
    con.close()

    db = Database(path)
    columns = {r["name"] for r in db.all("PRAGMA table_info(communication)")}
    assert {"transcript", "duration_seconds"} <= columns
    assert db.one("SELECT COUNT(*) AS n FROM communication")["n"] == 1  # old rows are kept
    Database(path)  # opening it again changes nothing

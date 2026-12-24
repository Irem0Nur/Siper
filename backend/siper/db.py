"""SQLite storage. Table names follow the domain model (Assignment 1)."""
import csv
import json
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
-- Sprint 2 ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS trusted_number (            -- US-04
    number_id     INTEGER PRIMARY KEY AUTOINCREMENT,
    subscriber_id INTEGER NOT NULL REFERENCES subscriber(subscriber_id),
    phone_number  TEXT NOT NULL,
    label         TEXT NOT NULL,
    added_date    TEXT NOT NULL,
    UNIQUE (subscriber_id, phone_number)
);
CREATE TABLE IF NOT EXISTS fraud_scenario (            -- US-11
    scenario_id   TEXT PRIMARY KEY,
    scenario_name TEXT NOT NULL,
    description   TEXT NOT NULL,
    key_phrases   TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS scenario_match (            -- RiskAssessment 0..* FraudScenario
    assessment_id   INTEGER NOT NULL REFERENCES risk_assessment(assessment_id),
    scenario_id     TEXT NOT NULL REFERENCES fraud_scenario(scenario_id),
    matched_phrases TEXT NOT NULL,
    PRIMARY KEY (assessment_id, scenario_id)
);
-- Sprint 3 ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS device_token (
    device_id     TEXT PRIMARY KEY,
    subscriber_id INTEGER NOT NULL REFERENCES subscriber(subscriber_id) ON DELETE CASCADE,
    fcm_token     TEXT NOT NULL UNIQUE,
    platform      TEXT NOT NULL CHECK (platform IN ('android')),
    updated_at    TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_device_subscriber
ON device_token(subscriber_id);

CREATE TABLE IF NOT EXISTS notification (              -- US-14: Communication 1 -- 0..* Notification
    notification_id  INTEGER PRIMARY KEY AUTOINCREMENT,
    communication_id INTEGER NOT NULL REFERENCES communication(communication_id),
    contact_phone    TEXT NOT NULL,
    channel          TEXT NOT NULL CHECK (channel IN ('PUSH', 'SMS', 'NONE')),
    delivered        INTEGER NOT NULL,
    detail           TEXT NOT NULL,
    sent_time        TEXT NOT NULL
);
"""

# Columns added in Sprint 2 to tables that already exist in a Sprint 1 database.
MIGRATIONS = [
    ("communication", "transcript", "TEXT"),          # Call.transcript (domain model)
    ("communication", "duration_seconds", "REAL"),    # Call.duration (domain model)
    ("risk_assessment", "category", "TEXT"),
]


class Database:
    """A small thread-safe wrapper around one SQLite connection."""

    def __init__(self, path: str | Path = ":memory:"):
        self._lock = threading.RLock()
        self.conn = sqlite3.connect(str(path), check_same_thread=False)
        self.conn.row_factory = sqlite3.Row
        self.conn.execute("PRAGMA foreign_keys = ON")
        self.conn.executescript(SCHEMA)
        self._migrate()

    def _migrate(self) -> None:
        for table, column, kind in MIGRATIONS:
            columns = {r["name"] for r in self.conn.execute(f"PRAGMA table_info({table})")}
            if column not in columns:
                self.conn.execute(f"ALTER TABLE {table} ADD COLUMN {column} {kind}")
        self.conn.commit()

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

    # ---------- named queries used by the API (they match the class diagram) ----------
    def find_caller(self, phone_number: str | None) -> dict | None:
        if not phone_number:
            return None
        row = self.one("SELECT * FROM caller WHERE phone_number = ?", (phone_number,))
        return dict(row) if row else None

    def trusted_label(self, subscriber_id: int, phone_number: str | None) -> str | None:
        """US-04/US-10: the name under which the subscriber trusts this number, or None.

        Numbers the subscriber marked as trusted and the numbers of their trusted
        contacts both count.
        """
        if not phone_number:
            return None
        row = self.one(
            "SELECT label FROM trusted_number WHERE subscriber_id = ? AND phone_number = ?",
            (subscriber_id, phone_number),
        )
        if row:
            return row["label"]
        row = self.one(
            "SELECT name FROM trusted_contact WHERE subscriber_id = ? AND phone_number = ?",
            (subscriber_id, phone_number),
        )
        return row["name"] if row else None

    def trusted_numbers(self, subscriber_id: int) -> list[sqlite3.Row]:
        return self.all(
            "SELECT * FROM trusted_number WHERE subscriber_id = ? ORDER BY number_id", (subscriber_id,)
        )

    def add_trusted_number(self, subscriber_id: int, phone_number: str, label: str, added_date: str) -> sqlite3.Row:
        cur = self.execute(
            "INSERT INTO trusted_number (subscriber_id, phone_number, label, added_date) VALUES (?, ?, ?, ?)",
            (subscriber_id, phone_number, label, added_date),
        )
        return self.one("SELECT * FROM trusted_number WHERE number_id = ?", (cur.lastrowid,))

    def delete_trusted_number(self, subscriber_id: int, number_id: int) -> bool:
        cur = self.execute(
            "DELETE FROM trusted_number WHERE number_id = ? AND subscriber_id = ?", (number_id, subscriber_id)
        )
        return cur.rowcount > 0

    def load_scenarios(self, scenarios) -> int:
        """Store the fraud scenarios (US-11) so that matches can refer to them."""
        for sc in scenarios:
            self.execute(
                """INSERT OR REPLACE INTO fraud_scenario (scenario_id, scenario_name, description, key_phrases)
                   VALUES (?, ?, ?, ?)""",
                (sc.scenario_id, sc.scenario_name, sc.description, json.dumps(list(sc.key_phrases), ensure_ascii=False)),
            )
        return len(scenarios)

    # ---------- Firebase device registration ----------

    def register_device(
        self,
        subscriber_id: int,
        device_id: str,
        fcm_token: str,
        platform: str,
        updated_at: str,
    ) -> bool:
        with self._lock:
            try:
                cur = self.conn.execute(
                    """
                    INSERT INTO device_token
                        (device_id, subscriber_id, fcm_token,
                         platform, updated_at)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT(device_id) DO UPDATE SET
                        fcm_token = excluded.fcm_token,
                        platform = excluded.platform,
                        updated_at = excluded.updated_at
                    WHERE device_token.subscriber_id =
                          excluded.subscriber_id
                    """,
                    (
                        device_id,
                        subscriber_id,
                        fcm_token,
                        platform,
                        updated_at,
                    ),
                )
                self.conn.commit()
                return cur.rowcount > 0

            except sqlite3.IntegrityError:
                self.conn.rollback()
                return False

    def delete_device(
        self,
        subscriber_id: int,
        device_id: str,
    ) -> bool:
        cur = self.execute(
            """
            DELETE FROM device_token
            WHERE device_id = ? AND subscriber_id = ?
            """,
            (device_id, subscriber_id),
        )
        return cur.rowcount > 0

    def device_tokens_for_phone(
        self,
        phone_number: str,
    ) -> list[str]:
        rows = self.all(
            """
            SELECT d.fcm_token
            FROM device_token d
            JOIN subscriber s
                ON s.subscriber_id = d.subscriber_id
            WHERE s.phone_number = ?
            """,
            (phone_number,),
        )
        return [row["fcm_token"] for row in rows]

    def delete_invalid_token(self, fcm_token: str) -> None:
        self.execute(
            "DELETE FROM device_token WHERE fcm_token = ?",
            (fcm_token,),
        )

    def trusted_contact_numbers(self, subscriber_id: int) -> list[str]:
        """US-14: the phone numbers of the subscriber's trusted contacts."""
        rows = self.all(
            "SELECT phone_number FROM trusted_contact WHERE subscriber_id = ? ORDER BY contact_id",
            (subscriber_id,),
        )
        return [r["phone_number"] for r in rows]

    def create_pending_notification(
        self,
        communication_id: int,
        contact_phone: str,
        sent_time: str,
    ) -> int:
        cur = self.execute(
            """
            INSERT INTO notification
                (communication_id, contact_phone, channel, delivered, detail, sent_time)
            VALUES (?, ?, 'NONE', 0, 'pending', ?)
            """,
            (communication_id, contact_phone, sent_time),
        )
        return cur.lastrowid

    def update_notification_delivery(
        self,
        notification_id: int,
        delivery,
        sent_time: str,
    ) -> None:
        self.execute(
            """
            UPDATE notification
            SET channel = ?, delivered = ?, detail = ?, sent_time = ?
            WHERE notification_id = ?
            """,
            (delivery.channel.upper(), int(delivery.ok), delivery.detail,
             sent_time, notification_id),
        )

    def save_notifications(self, communication_id: int, deliveries, sent_time: str) -> None:
        """US-14: one row for each trusted contact we tried to reach."""
        with self._lock:
            for d in deliveries:
                self.conn.execute(
                    """INSERT INTO notification
                       (communication_id, contact_phone, channel, delivered, detail, sent_time)
                       VALUES (?, ?, ?, ?, ?, ?)""",
                    (communication_id, d.phone_number, d.channel.upper(), int(d.ok), d.detail, sent_time),
                )
            self.conn.commit()

    def notifications(self, subscriber_id: int, limit: int = 50) -> list[sqlite3.Row]:
        """US-14: the subscriber's latest notifications, newest first."""
        return self.all(
            """SELECT n.*, c.caller_number FROM notification n
               JOIN communication c ON c.communication_id = n.communication_id
               WHERE c.subscriber_id = ?
               ORDER BY n.notification_id DESC LIMIT ?""",
            (subscriber_id, limit),
        )

    def notification_details(self, notification_id: int, subscriber_id: int, phone_number: str) -> dict | None:
        """Return only authorized, minimal notification details."""
        with self._lock:
            row = self.one(
                """SELECT n.notification_id, n.communication_id, n.channel,
                          n.delivered, n.sent_time, c.caller_number,
                          s.name AS subscriber_name, r.risk_score, r.risk_level,
                          r.assessment_id
                   FROM notification n
                   JOIN communication c ON c.communication_id = n.communication_id
                   JOIN subscriber s ON s.subscriber_id = c.subscriber_id
                   JOIN risk_assessment r ON r.communication_id = c.communication_id
                   WHERE n.notification_id = ? AND (
                       c.subscriber_id = ? OR (
                           n.contact_phone = ? AND EXISTS (
                               SELECT 1 FROM trusted_contact t
                               WHERE t.subscriber_id = c.subscriber_id
                                 AND t.phone_number = n.contact_phone
                           )
                       )
                   )""",
                (notification_id, subscriber_id, phone_number),
            )
            if row is None:
                return None
            scenarios = self.all(
                """SELECT f.scenario_id, f.scenario_name
                   FROM scenario_match m JOIN fraud_scenario f
                     ON f.scenario_id = m.scenario_id
                   WHERE m.assessment_id = ? ORDER BY f.scenario_id""",
                (row["assessment_id"],),
            )
            return {
                "notificationId": row["notification_id"],
                "communicationId": row["communication_id"],
                "subscriberName": row["subscriber_name"],
                "callerNumber": row["caller_number"],
                "riskScore": row["risk_score"],
                "riskLevel": row["risk_level"],
                "channel": row["channel"],
                "delivered": bool(row["delivered"]),
                "sentTime": row["sent_time"],
                "scenarios": [
                    {"scenarioId": sc["scenario_id"], "scenarioName": sc["scenario_name"]}
                    for sc in scenarios
                ],
            }

    def save_communication(
        self,
        subscriber_id: int,
        kind: str,
        phone_number: str | None,
        content: str | None,
        risk,
        received_time: str,
        transcript: str | None = None,
        duration_seconds: float | None = None,
        scenario_matches=(),
    ) -> int:
        """Save one SMS or call with its risk assessment and scenario matches; returns its id."""
        with self._lock:
            cur = self.conn.execute(
                """INSERT INTO communication
                   (subscriber_id, kind, caller_number, content, received_time, transcript, duration_seconds)
                   VALUES (?, ?, ?, ?, ?, ?, ?)""",
                (subscriber_id, kind, phone_number, content, received_time, transcript, duration_seconds),
            )
            communication_id = cur.lastrowid
            cur = self.conn.execute(
                """INSERT INTO risk_assessment
                   (communication_id, risk_score, risk_level, reasons, assessment_time, category)
                   VALUES (?, ?, ?, ?, ?, ?)""",
                (communication_id, risk.risk_score, risk.risk_level,
                 json.dumps(risk.reasons, ensure_ascii=False), received_time, risk.category),
            )
            assessment_id = cur.lastrowid
            for m in scenario_matches:
                self.conn.execute(
                    "INSERT OR IGNORE INTO scenario_match (assessment_id, scenario_id, matched_phrases) VALUES (?, ?, ?)",
                    (assessment_id, m.scenario.scenario_id, json.dumps(m.matched_phrases, ensure_ascii=False)),
                )
            self.conn.commit()
        return communication_id

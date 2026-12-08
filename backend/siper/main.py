"""Siper REST API (Sprint 1: US-01, US-02, US-05, US-06, US-07).

Run:  uvicorn siper.main:app --host 0.0.0.0 --port 8000
"""
import hashlib
import hmac
import json
import os
import secrets
import time
from datetime import datetime, timezone
from pathlib import Path

from fastapi import Depends, FastAPI, Header, HTTPException, Query
from pydantic import BaseModel, Field

from . import phone
from .classifier import FraudClassifier, has_commercial_markers, has_promo_words, sender_kind
from .db import Database
from .links import LinkChecker
from .risk import assess_caller, assess_sms

BASE_DIR = Path(__file__).resolve().parent.parent
DATA_DIR = BASE_DIR / "data"
CODE_TTL_SECONDS = 300
MAX_CODE_ATTEMPTS = 5
MAX_TRUSTED_CONTACTS = 3
RELATIONSHIPS = {"Anne", "Baba", "Eş", "Çocuk", "Kardeş", "Akraba", "Arkadaş", "Diğer"}


def _now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


def _hash_code(phone_number: str, code: str) -> str:
    return hashlib.sha256(f"{phone_number}:{code}".encode()).hexdigest()


# ---------- request bodies ----------
class CodeRequest(BaseModel):
    phoneNumber: str


class VerifyRequest(BaseModel):
    phoneNumber: str
    code: str
    name: str | None = None


class ContactRequest(BaseModel):
    name: str = Field(min_length=1, max_length=80)
    phoneNumber: str
    relationship: str


class SmsRequest(BaseModel):
    sender: str = Field(max_length=64)
    content: str = Field(min_length=1, max_length=5000)


def create_app(
    db_path: str | Path = ":memory:",
    model_path: Path = DATA_DIR / "model.joblib",
    phishing_path: Path = DATA_DIR / "phishing_domains.txt",
    callers_path: Path = DATA_DIR / "callers_seed.csv",
    dev_mode: bool = True,
) -> FastAPI:
    db = Database(db_path)
    db.load_callers(callers_path)
    classifier = FraudClassifier.load(model_path)
    # The USOM list is optional: scripts/update_phishing_list.py downloads it.
    link_checker = LinkChecker.from_files(phishing_path, phishing_path.with_name("phishing_domains_usom.txt"))

    app = FastAPI(title="Siper API", version="0.1.0 (Sprint 1)")

    # ---------- helpers ----------
    def subscriber_dict(row) -> dict:
        contacts = db.one(
            "SELECT COUNT(*) AS n FROM trusted_contact WHERE subscriber_id = ?", (row["subscriber_id"],)
        )["n"]
        return {
            "subscriberId": row["subscriber_id"],
            "name": row["name"],
            "phoneNumber": row["phone_number"],
            "subscriptionDate": row["subscription_date"],
            "setupComplete": bool(row["setup_complete"]),
            "trustedContactCount": contacts,
        }

    def contact_dict(row) -> dict:
        return {
            "contactId": row["contact_id"],
            "name": row["name"],
            "phoneNumber": row["phone_number"],
            "relationship": row["relationship"],
        }

    def current_subscriber(authorization: str | None = Header(default=None)):
        if not authorization or not authorization.startswith("Bearer "):
            raise HTTPException(401, "Giriş yapmanız gerekiyor.")
        row = db.one(
            """SELECT s.* FROM session x JOIN subscriber s ON s.subscriber_id = x.subscriber_id
               WHERE x.token = ?""",
            (authorization.removeprefix("Bearer ").strip(),),
        )
        if row is None:
            raise HTTPException(401, "Oturum geçersiz; tekrar giriş yapın.")
        return row

    # ---------- health ----------
    @app.get("/health")
    def health():
        return {
            "status": "ok",
            "modelLoaded": classifier.model_loaded,
            "phishingDomains": len(link_checker.phishing_domains),
            "devMode": dev_mode,
        }

    # ---------- US-01: subscribe with phone number ----------
    @app.post("/auth/request-code")
    def request_code(body: CodeRequest):
        number = phone.normalize(body.phoneNumber)
        if not phone.is_turkish_mobile(number):
            raise HTTPException(400, "Geçerli bir Türkiye cep telefonu numarası girin (05xx xxx xx xx).")
        code = f"{secrets.randbelow(10**6):06d}"
        db.execute(
            """INSERT OR REPLACE INTO verification_code (phone_number, code, expires_at, attempts)
               VALUES (?, ?, ?, 0)""",
            (number, _hash_code(number, code), time.time() + CODE_TTL_SECONDS),
        )
        # A real deployment sends the code by SMS through an operator gateway.
        # In development mode the code is returned so the app can be tested without one.
        response = {"phoneNumber": number, "expiresInSeconds": CODE_TTL_SECONDS}
        if dev_mode:
            response["devCode"] = code
        return response

    @app.post("/auth/verify")
    def verify(body: VerifyRequest):
        number = phone.normalize(body.phoneNumber)
        row = db.one("SELECT * FROM verification_code WHERE phone_number = ?", (number,))
        if row is None:
            raise HTTPException(400, "Önce doğrulama kodu isteyin.")
        if row["attempts"] >= MAX_CODE_ATTEMPTS:
            raise HTTPException(429, "Çok fazla hatalı deneme; yeni kod isteyin.")
        if time.time() > row["expires_at"]:
            raise HTTPException(400, "Kodun süresi doldu; yeni kod isteyin.")
        if not hmac.compare_digest(row["code"], _hash_code(number, body.code.strip())):
            db.execute(
                "UPDATE verification_code SET attempts = attempts + 1 WHERE phone_number = ?", (number,)
            )
            raise HTTPException(400, "Doğrulama kodu hatalı.")
        db.execute("DELETE FROM verification_code WHERE phone_number = ?", (number,))

        subscriber = db.one("SELECT * FROM subscriber WHERE phone_number = ?", (number,))
        if subscriber is None:
            name = (body.name or "").strip()
            if not name:
                raise HTTPException(400, "Yeni abonelik için adınızı girin.")
            db.execute(
                "INSERT INTO subscriber (phone_number, name, subscription_date) VALUES (?, ?, ?)",
                (number, name[:80], _now()),
            )
            subscriber = db.one("SELECT * FROM subscriber WHERE phone_number = ?", (number,))
        token = secrets.token_urlsafe(32)
        db.execute(
            "INSERT INTO session (token, subscriber_id) VALUES (?, ?)", (token, subscriber["subscriber_id"])
        )
        return {"token": token, "subscriber": subscriber_dict(subscriber)}

    @app.get("/me")
    def me(sub=Depends(current_subscriber)):
        return subscriber_dict(sub)

    # ---------- US-02: trusted contacts (1 to 3) ----------
    @app.get("/contacts")
    def list_contacts(sub=Depends(current_subscriber)):
        rows = db.all(
            "SELECT * FROM trusted_contact WHERE subscriber_id = ? ORDER BY contact_id", (sub["subscriber_id"],)
        )
        return [contact_dict(r) for r in rows]

    @app.post("/contacts", status_code=201)
    def add_contact(body: ContactRequest, sub=Depends(current_subscriber)):
        number = phone.normalize(body.phoneNumber)
        if number is None:
            raise HTTPException(400, "Telefon numarası geçersiz.")
        if number == sub["phone_number"]:
            raise HTTPException(400, "Kendinizi güvenilir kişi olarak ekleyemezsiniz.")
        if body.relationship not in RELATIONSHIPS:
            raise HTTPException(400, f"Yakınlık şunlardan biri olmalı: {', '.join(sorted(RELATIONSHIPS))}.")
        count = db.one(
            "SELECT COUNT(*) AS n FROM trusted_contact WHERE subscriber_id = ?", (sub["subscriber_id"],)
        )["n"]
        if count >= MAX_TRUSTED_CONTACTS:
            raise HTTPException(409, "En fazla 3 güvenilir kişi ekleyebilirsiniz.")
        if db.one(
            "SELECT 1 FROM trusted_contact WHERE subscriber_id = ? AND phone_number = ?",
            (sub["subscriber_id"], number),
        ):
            raise HTTPException(409, "Bu kişi zaten listede.")
        cur = db.execute(
            "INSERT INTO trusted_contact (subscriber_id, name, phone_number, relationship) VALUES (?, ?, ?, ?)",
            (sub["subscriber_id"], body.name.strip(), number, body.relationship),
        )
        return contact_dict(db.one("SELECT * FROM trusted_contact WHERE contact_id = ?", (cur.lastrowid,)))

    @app.delete("/contacts/{contact_id}", status_code=204)
    def delete_contact(contact_id: int, sub=Depends(current_subscriber)):
        row = db.one(
            "SELECT * FROM trusted_contact WHERE contact_id = ? AND subscriber_id = ?",
            (contact_id, sub["subscriber_id"]),
        )
        if row is None:
            raise HTTPException(404, "Kişi bulunamadı.")
        count = db.one(
            "SELECT COUNT(*) AS n FROM trusted_contact WHERE subscriber_id = ?", (sub["subscriber_id"],)
        )["n"]
        if sub["setup_complete"] and count <= 1:
            raise HTTPException(409, "En az bir güvenilir kişi kalmalı; önce yenisini ekleyin.")
        db.execute("DELETE FROM trusted_contact WHERE contact_id = ?", (contact_id,))

    @app.post("/setup/complete")
    def complete_setup(sub=Depends(current_subscriber)):
        count = db.one(
            "SELECT COUNT(*) AS n FROM trusted_contact WHERE subscriber_id = ?", (sub["subscriber_id"],)
        )["n"]
        if count < 1:
            raise HTTPException(409, "Kurulumu bitirmek için en az bir güvenilir kişi ekleyin.")
        db.execute("UPDATE subscriber SET setup_complete = 1 WHERE subscriber_id = ?", (sub["subscriber_id"],))
        return subscriber_dict(db.one("SELECT * FROM subscriber WHERE subscriber_id = ?", (sub["subscriber_id"],)))

    # ---------- US-05 + US-06: SMS analysis ----------
    def caller_row(e164: str | None):
        return db.one("SELECT * FROM caller WHERE phone_number = ?", (e164,)) if e164 else None

    def save(sub, kind: str, number: str | None, content: str | None, risk) -> int:
        now = _now()
        cur = db.execute(
            """INSERT INTO communication (subscriber_id, kind, caller_number, content, received_time)
               VALUES (?, ?, ?, ?, ?)""",
            (sub["subscriber_id"], kind, number, content, now),
        )
        db.execute(
            """INSERT INTO risk_assessment (communication_id, risk_score, risk_level, reasons, assessment_time)
               VALUES (?, ?, ?, ?, ?)""",
            (cur.lastrowid, risk.risk_score, risk.risk_level, json.dumps(risk.reasons, ensure_ascii=False), now),
        )
        return cur.lastrowid

    @app.post("/sms/analyze")
    def analyze_sms(body: SmsRequest, sub=Depends(current_subscriber)):
        sender_e164 = phone.normalize(body.sender)
        caller = caller_row(sender_e164)
        links = link_checker.check_text(body.content)
        if caller is not None and caller["is_verified_institution"]:
            complaints = 0
        else:
            complaints = caller["complaint_count"] if caller else 0
        risk = assess_sms(
            classifier.probabilities(body.content),
            FraudClassifier.matching_rules(body.content),
            links,
            sender_complaints=complaints,
            sender_kind=sender_kind(body.sender),
            sender=body.sender.strip(),
            commercial=has_commercial_markers(body.content),
            promo=has_promo_words(body.content),
        )
        communication_id = save(sub, "SMS", sender_e164 or body.sender, body.content, risk)
        return {
            "communicationId": communication_id,
            "isFraud": risk.is_fraud,
            "category": risk.category,
            "riskScore": risk.risk_score,
            "riskLevel": risk.risk_level,
            "reasons": risk.reasons,
            "links": [l.as_dict() for l in links],
        }

    @app.get("/sms/history")
    def sms_history(limit: int = Query(50, ge=1, le=200), sub=Depends(current_subscriber)):
        rows = db.all(
            """SELECT c.communication_id, c.caller_number, c.content, c.received_time,
                      r.risk_score, r.risk_level, r.reasons
               FROM communication c JOIN risk_assessment r ON r.communication_id = c.communication_id
               WHERE c.subscriber_id = ? AND c.kind = 'SMS'
               ORDER BY c.communication_id DESC LIMIT ?""",
            (sub["subscriber_id"], limit),
        )
        return [
            {
                "communicationId": r["communication_id"],
                "sender": r["caller_number"],
                "content": r["content"],
                "receivedTime": r["received_time"],
                "riskScore": r["risk_score"],
                "riskLevel": r["risk_level"],
                "reasons": json.loads(r["reasons"]),
            }
            for r in rows
        ]

    # ---------- US-07: caller number check ----------
    @app.get("/callers/check")
    def check_caller(number: str = Query(""), sub=Depends(current_subscriber)):
        e164 = phone.normalize(number)
        caller = caller_row(e164)
        risk = assess_caller(dict(caller) if caller else None, e164)
        save(sub, "CALL", e164 or number or None, None, risk)
        return {
            "phoneNumber": e164,
            "complaintCount": caller["complaint_count"] if caller else 0,
            "isSpoofed": bool(caller["is_spoofed"]) if caller else False,
            "isVerifiedInstitution": bool(caller["is_verified_institution"]) if caller else False,
            "riskScore": risk.risk_score,
            "riskLevel": risk.risk_level,
            "reasons": risk.reasons,
        }

    return app


app = create_app(
    db_path=os.environ.get("SIPER_DB", str(BASE_DIR / "siper.db")),
    dev_mode=os.environ.get("SIPER_DEV_MODE", "1") == "1",
)

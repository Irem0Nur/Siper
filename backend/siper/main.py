"""Siper REST API.

Sprint 1: US-01, US-02, US-05, US-06, US-07.
Sprint 2: US-04 trusted numbers, US-08 recorded call transcription,
          US-10 risk score and level, US-11 fraud scenarios, US-19 brand short links.
Sprint 3: US-14 notify trusted contacts (push, or SMS when push fails).

Run:  uvicorn siper.main:app --host 0.0.0.0 --port 8000
"""
import hashlib
import hmac
import json
import os
import secrets
import tempfile
import time
from datetime import datetime, timezone
from pathlib import Path

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, Query, UploadFile
from pydantic import BaseModel, Field

from . import phone
from .classifier import FraudClassifier, has_commercial_markers, has_promo_words, is_transactional, sender_kind
from .db import Database
from .push_sender import FirebasePushSender
from .links import LinkChecker
from .risk import RiskAssessment, apply_scenarios, assess_caller, assess_recording, assess_sms, assess_trusted
from .scenarios import ScenarioMatcher
from .sms_gateway import ConsoleSmsGateway, PushSender, RiskAlert, SmsGateway, notify_contacts
from .transcriber import Transcriber, TranscriberUnavailable, WhisperTranscriber

BASE_DIR = Path(__file__).resolve().parent.parent
DATA_DIR = BASE_DIR / "data"
CODE_TTL_SECONDS = 300
MAX_CODE_ATTEMPTS = 5
MAX_TRUSTED_CONTACTS = 3
MAX_TRUSTED_NUMBERS = 50
MAX_RECORDING_BYTES = 25 * 1024 * 1024
AUDIO_EXTENSIONS = {".m4a", ".mp3", ".wav", ".ogg", ".oga", ".opus", ".amr", ".3gp", ".aac", ".flac", ".webm"}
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


class TrustedNumberRequest(BaseModel):
    phoneNumber: str
    label: str = Field(min_length=1, max_length=40)

class DeviceRequest(BaseModel):
    deviceId: str = Field(
        min_length=1,
        max_length=128,
        pattern=r"^[a-zA-Z0-9_-]+$",
    )
    fcmToken: str = Field(
        min_length=1,
        max_length=4096,
        pattern=r"^\S+$",
    )
    platform: str = Field(
        default="android",
        pattern=r"^android$",
    )


class SmsRequest(BaseModel):
    sender: str = Field(max_length=64)
    content: str = Field(min_length=1, max_length=5000)


def create_app(
    db_path: str | Path = ":memory:",
    model_path: Path = DATA_DIR / "model.joblib",
    phishing_path: Path = DATA_DIR / "phishing_domains.txt",
    callers_path: Path = DATA_DIR / "callers_seed.csv",
    scenarios_path: Path = DATA_DIR / "fraud_scenarios.json",
    known_links_path: Path = DATA_DIR / "known_short_links.txt",
    transcriber: Transcriber | None = None,
    sms_gateway: SmsGateway | None = None,
    push_sender: PushSender | None = None,
    dev_mode: bool = True,
    firebase_enabled: bool = False,
) -> FastAPI:
    db = Database(db_path)
    if firebase_enabled and push_sender is None:
       push_sender = FirebasePushSender(
           token_lookup=db.device_tokens_for_phone,
           on_invalid_token=db.delete_invalid_token,
)
    db.load_callers(callers_path)
    classifier = FraudClassifier.load(model_path)
    # The USOM list is optional: scripts/update_phishing_list.py downloads it.
    link_checker = LinkChecker.from_files(
        phishing_path, phishing_path.with_name("phishing_domains_usom.txt"), known_short_links=known_links_path
    )
    scenario_matcher = ScenarioMatcher.load(scenarios_path)
    db.load_scenarios(scenario_matcher.scenarios)
    transcriber = transcriber or WhisperTranscriber()
    # US-14: no real SMS gateway yet (US-20), so SMS are printed in the server window.
    # İrem's PushSender (Firebase) is passed in as push_sender when it is ready.
    sms_gateway = sms_gateway or ConsoleSmsGateway()

    app = FastAPI(title="Siper API", version="0.2.0 (Sprint 2)")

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
            "fraudScenarios": len(scenario_matcher.scenarios),
            "transcriberInstalled": getattr(transcriber, "available", True),
            "pushConfigured": push_sender is not None,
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

    # ---------- Firebase device management ----------

    @app.post("/devices")
    def register_device(
        body: DeviceRequest,
        sub=Depends(current_subscriber),
    ):
        success = db.register_device(
            subscriber_id=sub["subscriber_id"],
            device_id=body.deviceId,
            fcm_token=body.fcmToken,
            platform=body.platform,
            updated_at=_now(),
        )

        if not success:
            raise HTTPException(
                409,
                "Device registration conflict.",
            )

        return {
            "success": True,
            "message": "Device registered",
        }

    @app.delete("/devices/{device_id}")
    def delete_device(
        device_id: str,
        sub=Depends(current_subscriber),
    ):
        db.delete_device(
            subscriber_id=sub["subscriber_id"],
            device_id=device_id,
        )

        return {
            "success": True,
            "message": "Device unregistered",
        }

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
    def save(sub, kind: str, number: str | None, content: str | None, risk, **extra) -> int:
        return db.save_communication(sub["subscriber_id"], kind, number, content, risk, _now(), **extra)

    @app.post("/sms/analyze")
    def analyze_sms(body: SmsRequest, sub=Depends(current_subscriber)):
        sender_e164 = phone.normalize(body.sender)
        links = link_checker.check_text(body.content, sender=body.sender.strip())
        trusted = db.trusted_label(sub["subscriber_id"], sender_e164)
        matches = []
        if trusted:
            risk = assess_trusted(trusted)
        else:
            risk, matches = sms_risk(body, sender_e164, links)
        communication_id = save(sub, "SMS", sender_e164 or body.sender, body.content, risk, scenario_matches=matches)
        return {
            "communicationId": communication_id,
            "isFraud": risk.is_fraud,
            "category": risk.category,
            "riskScore": risk.risk_score,
            "riskLevel": risk.risk_level,
            "reasons": risk.reasons,
            "links": [l.as_dict() for l in links],
            "scenarios": [m.as_dict() for m in matches],
        }

    def sms_risk(body: SmsRequest, sender_e164: str | None, links) -> tuple[RiskAssessment, list]:
        caller = db.find_caller(sender_e164)
        if caller is not None and caller["is_verified_institution"]:
            complaints = 0
        else:
            complaints = caller["complaint_count"] if caller else 0
        kind = sender_kind(body.sender)
        risk = assess_sms(
            classifier.probabilities(body.content),
            FraudClassifier.matching_rules(body.content),
            links,
            sender_complaints=complaints,
            sender_kind=kind,
            sender=body.sender.strip(),
            commercial=has_commercial_markers(body.content),
            promo=has_promo_words(body.content),
            transactional=is_transactional(body.content),
        )
        # US-11: scenarios are checked in messages from ordinary numbers. Banks, shops
        # and e-Devlet send from registered headers, and their codes and campaigns
        # would otherwise look like the "fake bank" or "prize" scenarios.
        matches = []
        if kind not in ("header", "shortcode") or risk.risk_level != "LOW":
            matches = scenario_matcher.match(body.content)
            risk = apply_scenarios(risk, matches)
        return risk, matches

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
        caller = db.find_caller(e164)
        trusted = db.trusted_label(sub["subscriber_id"], e164)
        risk = assess_trusted(trusted) if trusted else assess_caller(caller, e164)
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

    # ---------- US-04: trusted numbers ----------
    def trusted_number_dict(row) -> dict:
        return {
            "numberId": row["number_id"],
            "phoneNumber": row["phone_number"],
            "label": row["label"],
            "addedDate": row["added_date"],
        }

    @app.get("/trusted-numbers")
    def list_trusted_numbers(sub=Depends(current_subscriber)):
        return [trusted_number_dict(r) for r in db.trusted_numbers(sub["subscriber_id"])]

    @app.post("/trusted-numbers", status_code=201)
    def add_trusted_number(body: TrustedNumberRequest, sub=Depends(current_subscriber)):
        number = phone.normalize(body.phoneNumber)
        if number is None:
            raise HTTPException(400, "Telefon numarası geçersiz.")
        if number == sub["phone_number"]:
            raise HTTPException(400, "Kendi numaranızı eklemenize gerek yok.")
        existing = db.trusted_numbers(sub["subscriber_id"])
        if len(existing) >= MAX_TRUSTED_NUMBERS:
            raise HTTPException(409, f"En fazla {MAX_TRUSTED_NUMBERS} güvenilir numara ekleyebilirsiniz.")
        if any(r["phone_number"] == number for r in existing):
            raise HTTPException(409, "Bu numara zaten güvenilir numaralarınız arasında.")
        row = db.add_trusted_number(sub["subscriber_id"], number, body.label.strip(), _now())
        return trusted_number_dict(row)

    @app.delete("/trusted-numbers/{number_id}", status_code=204)
    def delete_trusted_number(number_id: int, sub=Depends(current_subscriber)):
        if not db.delete_trusted_number(sub["subscriber_id"], number_id):
            raise HTTPException(404, "Numara bulunamadı.")

    # ---------- US-11: fraud scenarios ----------
    @app.get("/scenarios")
    def list_scenarios():
        return [
            {
                "scenarioId": sc.scenario_id,
                "scenarioName": sc.scenario_name,
                "description": sc.description,
                "keyPhrases": [p.rstrip("*") for p in sc.key_phrases],
            }
            for sc in scenario_matcher.scenarios
        ]

    # ---------- US-08 (+ US-10, US-11): recorded call ----------
    @app.post("/calls/recording")
    async def analyze_recording(
        file: UploadFile = File(...),
        callerNumber: str = Form(""),
        sub=Depends(current_subscriber),
    ):
        suffix = Path(file.filename or "").suffix.lower()
        is_audio = (file.content_type or "").startswith("audio/") or suffix in AUDIO_EXTENSIONS
        if not is_audio:
            raise HTTPException(415, "Lütfen bir ses kaydı gönderin (m4a, mp3, wav, ogg, amr).")
        data = await file.read(MAX_RECORDING_BYTES + 1)
        if len(data) > MAX_RECORDING_BYTES:
            raise HTTPException(413, "Kayıt çok büyük; en fazla 25 MB gönderin.")
        if not data:
            raise HTTPException(400, "Ses dosyası boş.")
        e164 = phone.normalize(callerNumber) if callerNumber.strip() else None
        if callerNumber.strip() and e164 is None:
            raise HTTPException(400, "Arayan numara geçersiz; boş bırakabilir ya da 05xx ile yazabilirsiniz.")

        with tempfile.TemporaryDirectory() as tmp:
            audio_path = Path(tmp) / f"recording{suffix or '.audio'}"
            audio_path.write_bytes(data)
            try:
                transcript = transcriber.transcribe(audio_path)
            except TranscriberUnavailable as e:
                raise HTTPException(503, str(e))
            except ValueError as e:
                raise HTTPException(400, str(e))

        trusted = db.trusted_label(sub["subscriber_id"], e164)
        matches = []
        if trusted:
            risk = assess_trusted(trusted)
        else:
            caller_risk = (
                assess_caller(db.find_caller(e164), e164) if callerNumber.strip()
                else RiskAssessment(0, "LOW", [])
            )
            matches = scenario_matcher.match(transcript.text)
            risk = assess_recording(
                caller_risk,
                classifier.probabilities(transcript.text) if transcript.text else None,
                FraudClassifier.matching_rules(transcript.text),
                matches,
                transcript.text,
            )
        communication_id = save(
            sub, "CALL", e164 or (callerNumber.strip() or None), None, risk,
            transcript=transcript.text, duration_seconds=transcript.duration_seconds, scenario_matches=matches,
        )
        notified = notify_trusted_contacts(sub, communication_id, e164, risk, matches)
        return {
            "communicationId": communication_id,
            "phoneNumber": e164,
            "transcript": transcript.text,
            "durationSeconds": transcript.duration_seconds,
            "processingSeconds": transcript.processing_seconds,
            "riskScore": risk.risk_score,
            "riskLevel": risk.risk_level,
            "category": risk.category,
            "reasons": risk.reasons,
            "scenarios": [m.as_dict() for m in matches],
            "notified": notified,
        }

    # ---------- US-14: notify trusted contacts ----------
    def notify_trusted_contacts(
        sub,
        communication_id: int,
        caller: str | None,
        risk,
        matches,
    ) -> list[dict]:

        if risk.risk_level != "HIGH":
            return []

        contacts = db.trusted_contact_numbers(
            sub["subscriber_id"]
        )

        if not contacts:
            return []

        results = []
        seen = set()

        for raw_number in contacts:
            number = phone.normalize(raw_number)

            if number is None or number in seen:
                continue

            seen.add(number)

            notification_id = db.create_pending_notification(
                communication_id=communication_id,
                contact_phone=number,
                sent_time=_now(),
            )

            alert = RiskAlert(
                subscriber_name=sub["name"],
                caller_number=caller,
                scenario_names=tuple(
                    m.scenario.scenario_name
                    for m in matches
                ),
                risk_score=risk.risk_score,
                notification_id=notification_id,
            )

            deliveries = notify_contacts(
                [number],
                alert,
                sms_gateway,
                push_sender,
            )

            for delivery in deliveries:
                db.update_notification_delivery(
                    notification_id,
                    delivery,
                    _now(),
                )

                results.append({
                    "phoneNumber": delivery.phone_number,
                    "channel": delivery.channel.upper(),
                    "delivered": delivery.ok,
                })

        return results

    @app.get("/notifications")
    def list_notifications(limit: int = Query(50, ge=1, le=200), sub=Depends(current_subscriber)):
        return [
            {
                "notificationId": r["notification_id"],
                "communicationId": r["communication_id"],
                "callerNumber": r["caller_number"],
                "contactPhone": r["contact_phone"],
                "channel": r["channel"],
                "delivered": bool(r["delivered"]),
                "detail": r["detail"],
                "sentTime": r["sent_time"],
            }
            for r in db.notifications(sub["subscriber_id"], limit)
        ]

    @app.get("/notifications/{notification_id}")
    def get_notification(notification_id: int, sub=Depends(current_subscriber)):
        result = db.notification_details(
            notification_id, sub["subscriber_id"], sub["phone_number"]
        )
        if result is None:
            raise HTTPException(404, "Bildirim bulunamadı.")
        return result

    return app


app = create_app(
    db_path=os.environ.get(
        "SIPER_DB",
        str(BASE_DIR / "siper.db"),
    ),
    dev_mode=os.environ.get("SIPER_DEV_MODE", "1") == "1",
    firebase_enabled=os.environ.get(
        "SIPER_FCM_ENABLED", "0"
    ) == "1",
)

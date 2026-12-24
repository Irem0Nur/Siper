"""US-14: tell trusted contacts about a high-risk call, by SMS when push fails.

İrem builds the push side (PushSender). This module only needs a push sender
that answers "delivered or not"; when it says no, or there is none, or it
raises, the same alert goes out by SMS.

The real SMS gateway is not connected yet (see US-20). FakeSmsGateway keeps
the messages in memory, so tests and development mode work without one.
"""
from dataclasses import dataclass, field
from typing import Protocol

from .phone import normalize

MAX_SCENARIOS_IN_SMS = 2
MAX_SMS_LENGTH = 201  # three SMS parts with Turkish letters (3 x 67)
MAX_NAME_LENGTH = 30  # a very long name is shortened before anything else


@dataclass(frozen=True)
class RiskAlert:
    """What the trusted contact needs to know about the call."""

    subscriber_name: str
    caller_number: str | None
    scenario_names: tuple[str, ...] = ()
    risk_score: int = 0
    notification_id: int | None = None


@dataclass
class Delivery:
    """The result for one trusted contact."""

    phone_number: str
    channel: str  # "push", "sms" or "none"
    ok: bool
    detail: str = ""


class PushSender(Protocol):
    def send(self, phone_number: str, alert: RiskAlert) -> bool:
        """Return True if the push service accepted the notification for this contact.

        With Firebase Cloud Messaging this means: the contact has a registered
        device token and FCM accepted the message. FCM cannot confirm right away
        that the phone showed it, so "accepted" is the most we can know here.
        Return False when the contact has no device token or FCM refuses the
        message (for example, the token is no longer valid); then an SMS is sent.
        """


class SmsGateway(Protocol):
    def send(self, phone_number: str, text: str) -> bool:
        """Return True if the operator accepted the SMS."""


@dataclass
class FakeSmsGateway:
    """Stores SMS in memory instead of sending them."""

    sent: list[tuple[str, str]] = field(default_factory=list)
    fail_for: set[str] = field(default_factory=set)

    def send(self, phone_number: str, text: str) -> bool:
        if phone_number in self.fail_for:
            return False
        self.sent.append((phone_number, text))
        return True


class ConsoleSmsGateway(FakeSmsGateway):
    """Development mode: prints each SMS in the server window instead of sending it."""

    def send(self, phone_number: str, text: str) -> bool:
        ok = super().send(phone_number, text)
        if ok:
            print(f"[SMS -> {phone_number}] {text}", flush=True)
        return ok


def _shorten(text: str, limit: int) -> str:
    return text if len(text) <= limit else text[: limit - 1].rstrip() + "…"


def alert_text(alert: RiskAlert) -> str:
    """The Turkish SMS text. It always keeps the caller number and the first scenario.

    If the text is too long, the subscriber's name is shortened first, then the
    second scenario is dropped, then the scenario name is shortened. The caller
    number is never cut.
    """
    caller = alert.caller_number or "bilinmeyen numara"
    name = _shorten(alert.subscriber_name.strip() or "Aboneniz", MAX_NAME_LENGTH)
    names = list(alert.scenario_names[:MAX_SCENARIOS_IN_SMS])

    def build(scenarios: list[str]) -> str:
        text = f"Siper uyarısı: {name} yüksek riskli bir arama aldı. Arayan: {caller}."
        if scenarios:
            text += f" Benzeyen senaryo: {', '.join(scenarios)}."
        return text + " Lütfen hemen arayın."

    text = build(names)
    if len(text) > MAX_SMS_LENGTH and len(names) > 1:
        names = names[:1]
        text = build(names)
    if len(text) > MAX_SMS_LENGTH and names:
        room = len(names[0]) - (len(text) - MAX_SMS_LENGTH)
        text = build([_shorten(names[0], max(room, 10))])
    return text


def notify_contacts(
    contact_numbers: list[str],
    alert: RiskAlert,
    sms: SmsGateway,
    push: PushSender | None = None,
) -> list[Delivery]:
    """Try push first for each contact; send an SMS if push is missing or fails."""
    results: list[Delivery] = []
    seen: set[str] = set()
    text = alert_text(alert)
    for raw in contact_numbers:
        number = normalize(raw)
        if number is None:
            results.append(Delivery(str(raw), "none", False, "invalid number"))
            continue
        if number in seen:
            continue
        seen.add(number)

        if push is not None:
            try:
                if push.send(number, alert):
                    results.append(Delivery(number, "push", True))
                    continue
                reason = "push not delivered"
            except Exception as exc:  # a broken push service must not stop the SMS
                reason = f"push error: {exc}"
        else:
            reason = "no push service"

        try:
            ok = sms.send(number, text)
            detail = reason if ok else f"{reason}; sms failed"
        except Exception as exc:  # one failed SMS must not stop the other contacts
            ok, detail = False, f"{reason}; sms error: {exc}"
        results.append(Delivery(number, "sms", ok, detail))
    return results

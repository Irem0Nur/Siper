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


@dataclass(frozen=True)
class RiskAlert:
    """What the trusted contact needs to know about the call."""

    subscriber_name: str
    caller_number: str | None
    scenario_names: tuple[str, ...] = ()
    risk_score: int = 0


@dataclass
class Delivery:
    """The result for one trusted contact."""

    phone_number: str
    channel: str  # "push", "sms" or "none"
    ok: bool
    detail: str = ""


class PushSender(Protocol):
    def send(self, phone_number: str, alert: RiskAlert) -> bool:
        """Return True if the push notification reached the contact's phone."""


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


def alert_text(alert: RiskAlert) -> str:
    """The Turkish SMS text. It always names the caller number and the scenario."""
    caller = alert.caller_number or "bilinmeyen numara"
    text = f"Siper uyarısı: {alert.subscriber_name} yüksek riskli bir arama aldı. Arayan: {caller}."
    names = list(alert.scenario_names[:MAX_SCENARIOS_IN_SMS])
    if names:
        text += f" Benzeyen senaryo: {', '.join(names)}."
    text += " Lütfen hemen arayın."
    if len(text) > MAX_SMS_LENGTH:  # very long names: keep the caller, shorten the rest
        text = text[: MAX_SMS_LENGTH - 1] + "…"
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

        ok = sms.send(number, text)
        results.append(Delivery(number, "sms", ok, reason if ok else f"{reason}; sms failed"))
    return results

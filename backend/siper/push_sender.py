
"""Firebase Cloud Messaging for trusted-contact alerts."""

import logging
from typing import Callable, Iterable

import firebase_admin
from firebase_admin import messaging

from .sms_gateway import RiskAlert

logger = logging.getLogger(__name__)


def initialize_firebase():
    """Initialize Firebase using application credentials."""
    try:
        return firebase_admin.get_app()
    except ValueError:
        return firebase_admin.initialize_app()


class FirebasePushSender:
    """Send risk alerts to registered Android devices."""

    def __init__(
        self,
        token_lookup: Callable[[str], Iterable[str]],
        app=None,
    ):
        self.token_lookup = token_lookup
        self.app = app if app is not None else initialize_firebase()

    def send(self, phone_number: str, alert: RiskAlert) -> bool:
        """Return True if FCM accepts at least one notification."""

        tokens = list(dict.fromkeys(
            token for token in self.token_lookup(phone_number)
            if token
        ))

        if not tokens:
            return False

        accepted = False

        for token in tokens:
            message = messaging.Message(
                notification=messaging.Notification(
                    title="SİPER Güvenlik Uyarısı",
                    body=(
                        "Güvenilir kişilerinizden biri "
                        "yüksek riskli bir arama aldı."
                    ),
                ),
                data={
                    "type": "HIGH_RISK_CALL",
                    "riskLevel": "HIGH",
                },
                android=messaging.AndroidConfig(
                    priority="high",
                    notification=messaging.AndroidNotification(
                        channel_id="siper_security_alerts",
                    ),
                ),
                token=token,
            )

            try:
                messaging.send(message, app=self.app)
                accepted = True

            except messaging.UnregisteredError:
                logger.warning("FCM device token is no longer valid.")

            except Exception as exc:
                logger.warning(
                    "FCM notification failed: %s",
                    type(exc).__name__,
                )

        return accepted

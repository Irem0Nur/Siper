
"""Firebase Cloud Messaging for trusted-contact alerts."""

import logging
from typing import Callable, Iterable

import firebase_admin
from firebase_admin import messaging

from .sms_gateway import RiskAlert

logger = logging.getLogger(__name__)


def initialize_firebase():
    try:
        return firebase_admin.get_app()
    except ValueError:
        return firebase_admin.initialize_app()


class FirebasePushSender:
    def __init__(
        self,
        token_lookup: Callable[[str], Iterable[str]],
        app=None,
        on_invalid_token: Callable[[str], None] | None = None,
    ):
        self.token_lookup = token_lookup
        self.app = app if app is not None else initialize_firebase()
        self.on_invalid_token = on_invalid_token

    def send(self, phone_number: str, alert: RiskAlert) -> bool:
        """Return True if FCM accepts at least one notification."""
        tokens = list(dict.fromkeys(
            token for token in self.token_lookup(phone_number) if token
        ))

        if not tokens:
            return False

        accepted = False
        data = {"type": "HIGH_RISK_CALL", "riskLevel": "HIGH"}

        if alert.notification_id is not None:
            data["notificationId"] = str(alert.notification_id)

        for token in tokens:
            message = messaging.Message(
                data=data,
                android=messaging.AndroidConfig(priority="high"),
                token=token,
            )

            try:
                messaging.send(message, app=self.app)
                accepted = True

            except messaging.UnregisteredError:
                logger.warning("FCM device token is no longer valid.")

                if self.on_invalid_token is not None:
                    try:
                        self.on_invalid_token(token)
                    except Exception as exc:
                        logger.warning(
                            "FCM token cleanup failed: %s",
                            type(exc).__name__,
                        )

            except Exception as exc:
                logger.warning(
                    "FCM notification failed: %s",
                    type(exc).__name__,
                )

        return accepted

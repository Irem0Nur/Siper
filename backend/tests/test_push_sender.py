
from unittest.mock import Mock, patch

from firebase_admin import messaging

from siper.push_sender import FirebasePushSender
from siper.sms_gateway import RiskAlert


def make_alert():
    return RiskAlert(
        subscriber_name="Test User",
        caller_number="05550001111",
        scenario_names=("Fake police",),
        risk_score=95,
    )


def make_sender(tokens):
    return FirebasePushSender(
        token_lookup=lambda phone: tokens,
        app=Mock(),
    )


# Test 1: Successful push notification
@patch("siper.push_sender.messaging.send")
def test_push_success(mock_send):
    mock_send.return_value = "message-id"

    sender = make_sender(["token-1"])

    assert sender.send("05550002222", make_alert()) is True
    mock_send.assert_called_once()


# Test 2: No registered device
@patch("siper.push_sender.messaging.send")
def test_no_device_token(mock_send):
    sender = make_sender([])

    assert sender.send("05550002222", make_alert()) is False
    mock_send.assert_not_called()


# Test 3: Firebase service failure
@patch("siper.push_sender.messaging.send")
def test_push_failure(mock_send):
    mock_send.side_effect = RuntimeError("FCM unavailable")

    sender = make_sender(["token-1"])

    assert sender.send("05550002222", make_alert()) is False


# Test 4: Multiple registered devices
@patch("siper.push_sender.messaging.send")
def test_multiple_devices(mock_send):
    mock_send.return_value = "message-id"

    sender = make_sender(["token-1", "token-2"])

    assert sender.send("05550002222", make_alert()) is True
    assert mock_send.call_count == 2


# Test 5: Duplicate device tokens
@patch("siper.push_sender.messaging.send")
def test_duplicate_tokens(mock_send):
    mock_send.return_value = "message-id"

    sender = make_sender(["token-1", "token-1", ""])

    assert sender.send("05550002222", make_alert()) is True
    mock_send.assert_called_once()


# Test 6: Partial delivery acceptance
@patch("siper.push_sender.messaging.send")
def test_partial_success(mock_send):
    mock_send.side_effect = [
        RuntimeError("Device failure"),
        "message-id",
    ]

    sender = make_sender(["token-1", "token-2"])

    assert sender.send("05550002222", make_alert()) is True
    assert mock_send.call_count == 2


# Test 7: Invalid device token
@patch("siper.push_sender.messaging.send")
def test_unregistered_token(mock_send):
    mock_send.side_effect = messaging.UnregisteredError(
        "Token is no longer registered"
    )

    sender = make_sender(["invalid-token"])

    assert sender.send("05550002222", make_alert()) is False


# Test 8: Notification payload and privacy
@patch("siper.push_sender.messaging.send")
def test_notification_payload(mock_send):
    mock_send.return_value = "message-id"

    sender = make_sender(["token-1"])
    sender.send("05550002222", make_alert())

    message = mock_send.call_args.args[0]

    assert message.token == "token-1"
    assert message.data["type"] == "HIGH_RISK_CALL"
    assert message.data["riskLevel"] == "HIGH"
    assert message.android.priority == "high"

    assert message.android.notification.channel_id == (
        "siper_security_alerts"
    )

    payload = str(message.data) + message.notification.body

    assert "05550001111" not in payload
    assert "Test User" not in payload
    assert "Fake police" not in payload

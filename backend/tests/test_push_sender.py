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

    # No OS-rendered notification: the Android app validates the active account first.
    assert message.notification is None
    assert message.android.notification is None

    payload = str(message.data)

    assert "05550001111" not in payload
    assert "Test User" not in payload
    assert "Fake police" not in payload


@patch("siper.push_sender.messaging.send")
def test_same_notification_id_on_multiple_devices(mock_send):
    from dataclasses import replace

    mock_send.return_value = "message-id"
    alert = replace(make_alert(), notification_id=42)
    sender = make_sender(["token-1", "token-2"])
    assert sender.send("05550002222", alert) is True
    messages = [call.args[0] for call in mock_send.call_args_list]
    assert len(messages) == 2
    assert {message.token for message in messages} == {"token-1", "token-2"}
    assert all(message.data["notificationId"] == "42" for message in messages)


@patch("siper.push_sender.messaging.send")
def test_notification_id_payload_privacy(mock_send):
    from dataclasses import replace

    mock_send.return_value = "message-id"
    alert = replace(make_alert(), notification_id=123)
    assert make_sender(["token-1"]).send("05550002222", alert) is True
    message = mock_send.call_args.args[0]
    assert message.data == {
        "type": "HIGH_RISK_CALL",
        "riskLevel": "HIGH",
        "notificationId": "123",
    }
    assert message.notification is None
    assert message.android.notification is None
    payload = str(message.data)
    for private_value in ("05550001111", "05550002222", "Test User", "Fake police"):
        assert private_value not in payload


@patch("siper.push_sender.messaging.send")
def test_invalid_token_cleanup(mock_send):
    mock_send.side_effect = messaging.UnregisteredError(
        "Token expired"
    )
    cleanup = Mock()

    sender = FirebasePushSender(
        token_lookup=lambda phone: ["invalid-token"],
        app=Mock(),
        on_invalid_token=cleanup,
    )

    assert sender.send("05550002222", make_alert()) is False
    cleanup.assert_called_once_with("invalid-token")


@patch("siper.push_sender.messaging.send")
def test_temporary_failure_preserves_token(mock_send):
    mock_send.side_effect = RuntimeError("Network error")
    cleanup = Mock()

    sender = FirebasePushSender(
        token_lookup=lambda phone: ["valid-token"],
        app=Mock(),
        on_invalid_token=cleanup,
    )

    assert sender.send("05550002222", make_alert()) is False
    cleanup.assert_not_called()


@patch("siper.push_sender.messaging.send")
def test_invalid_token_does_not_block_other_devices(mock_send):
    mock_send.side_effect = [
        messaging.UnregisteredError("Token expired"),
        "message-id",
    ]
    cleanup = Mock()

    sender = FirebasePushSender(
        token_lookup=lambda phone: [
            "invalid-token",
            "valid-token",
        ],
        app=Mock(),
        on_invalid_token=cleanup,
    )

    assert sender.send("05550002222", make_alert()) is True
    cleanup.assert_called_once_with("invalid-token")
    assert mock_send.call_count == 2


@patch("siper.push_sender.messaging.send")
def test_cleanup_failure_does_not_block_delivery(mock_send):
    mock_send.side_effect = [
        messaging.UnregisteredError("Token expired"),
        "message-id",
    ]
    cleanup = Mock(
        side_effect=RuntimeError("Database unavailable")
    )

    sender = FirebasePushSender(
        token_lookup=lambda phone: [
            "invalid-token",
            "valid-token",
        ],
        app=Mock(),
        on_invalid_token=cleanup,
    )

    assert sender.send("05550002222", make_alert()) is True
    cleanup.assert_called_once_with("invalid-token")
    assert mock_send.call_count == 2

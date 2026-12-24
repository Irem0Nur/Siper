"""US-14: authorization and privacy of notification details."""
import pytest

from .conftest import sign_up
from .test_us14_notify_flow import (
    FakePush, add_contact, make_client, sms, transcriber, upload,
)


@pytest.fixture
def notification_case(transcriber, sms):
    push = FakePush(delivered_to={"+905324445566", "+905337778899"})
    client = make_client(transcriber, sms, push)
    owner = sign_up(client)
    recipient = sign_up(client, phone="0532 444 55 66", name="Zeynep")
    other = sign_up(client, phone="0535 999 00 11", name="Ali")
    second = sign_up(client, phone="0533 777 88 99", name="Mehmet")
    add_contact(client, owner, "0532 444 55 66")
    add_contact(client, owner, "0533 777 88 99", "Mehmet")
    response = upload(client, owner)
    assert response.status_code == 200
    assert response.json()["riskLevel"] == "HIGH"
    ids = {number: alert.notification_id for number, alert in push.sent}
    path = f"/notifications/{ids['+905324445566']}"
    return client, owner, recipient, other, second, path, response.json()


def test_owner_can_read_notification(notification_case):
    client, owner, _, _, _, path, call = notification_case
    response = client.get(path, headers=owner)
    assert response.status_code == 200
    assert response.json()["communicationId"] == call["communicationId"]


def test_recipient_can_read_notification(notification_case):
    client, _, recipient, _, _, path, call = notification_case
    response = client.get(path, headers=recipient)
    assert response.status_code == 200
    body = response.json()
    assert body["notificationId"] == int(path.rsplit("/", 1)[1])
    assert body["riskScore"] == call["riskScore"]
    assert body["riskLevel"] == "HIGH"
    assert body["callerNumber"] == "+908501234567"
    assert any(s["scenarioName"] == "Sahte polis veya savcı" for s in body["scenarios"])


def test_unrelated_user_cannot_read_notification(notification_case):
    client, _, _, other, _, path, _ = notification_case
    assert client.get(path, headers=other).status_code == 404


def test_other_trusted_contact_cannot_read_recipient_notification(notification_case):
    client, _, _, _, second, path, _ = notification_case
    assert client.get(path, headers=second).status_code == 404


def test_unauthenticated_notification_access(notification_case):
    client, _, _, _, _, path, _ = notification_case
    assert client.get(path).status_code == 401


def test_removed_contact_loses_access(notification_case):
    client, owner, recipient, _, _, path, _ = notification_case
    contacts = client.get("/contacts", headers=owner).json()
    contact = next(c for c in contacts if c["phoneNumber"] == "+905324445566")
    assert client.delete(f"/contacts/{contact['contactId']}", headers=owner).status_code == 204
    assert client.get(path, headers=recipient).status_code == 404
    assert client.get(path, headers=owner).status_code == 200


def test_missing_notification_returns_404(notification_case):
    client, owner, _, _, _, _, _ = notification_case
    assert client.get("/notifications/999999", headers=owner).status_code == 404


def test_notification_response_contains_only_allowed_fields(notification_case):
    client, _, recipient, _, _, path, call = notification_case
    response = client.get(path, headers=recipient)
    assert response.status_code == 200
    body = response.json()
    assert set(body) == {"notificationId", "communicationId", "subscriberName",
                         "callerNumber", "riskScore", "riskLevel", "channel",
                         "delivered", "sentTime", "scenarios"}
    assert all(set(s) == {"scenarioId", "scenarioName"} for s in body["scenarios"])
    assert call["transcript"] not in response.text

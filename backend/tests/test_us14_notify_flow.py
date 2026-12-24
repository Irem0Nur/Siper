"""US-14 Notify trusted contacts: the whole flow on the server.

As a trusted contact, I want to be notified when the subscriber gets a
high-risk call so that I can call them right away.

Acceptance criterion: push notification and SMS with the caller number and
the matched scenario. Here: a high-risk recorded call (US-08) notifies every
trusted contact (US-02), push first and SMS when push fails, and each try is
saved as a Notification.
"""
import io

import pytest
from fastapi.testclient import TestClient

from siper.main import create_app
from siper.sms_gateway import FakeSmsGateway

from .conftest import FakeTranscriber, sign_up

FRAUD_CALL = (
    "Merhaba ben Emniyet Müdürlüğü'nden komiser Ahmet. Adınız bir terör soruşturmasına karıştı. "
    "Bu görüşmeyi kimseye söylemeyin. Evdeki altınları bir poşete koyup kapıya gelecek memura teslim edin."
)
NORMAL_CALL = "Alo anne, akşam yemeğe geliyorum. Ekmek alayım mı? Tamam, görüşürüz."
CALLER = "0850 123 45 67"


class FakePush:
    def __init__(self, delivered_to=()):
        self.delivered_to = set(delivered_to)
        self.sent = []

    def send(self, phone_number, alert):
        self.sent.append((phone_number, alert))
        return phone_number in self.delivered_to


@pytest.fixture
def sms():
    return FakeSmsGateway()


@pytest.fixture
def transcriber():
    return FakeTranscriber(FRAUD_CALL)


def make_client(transcriber, sms, push=None):
    return TestClient(
        create_app(db_path=":memory:", dev_mode=True, transcriber=transcriber, sms_gateway=sms, push_sender=push)
    )


def add_contact(client, auth, phone, name="Zeynep", relationship="Çocuk"):
    resp = client.post(
        "/contacts", json={"name": name, "phoneNumber": phone, "relationship": relationship}, headers=auth
    )
    assert resp.status_code == 201, resp.text


def upload(client, auth, caller=CALLER):
    return client.post(
        "/calls/recording",
        files={"file": ("kayit.m4a", io.BytesIO(b"fake audio"), "audio/mp4")},
        data={"callerNumber": caller},
        headers=auth,
    )


def test_high_risk_call_sends_sms_to_every_trusted_contact(transcriber, sms):
    client = make_client(transcriber, sms)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66", "Zeynep")
    add_contact(client, auth, "0533 777 88 99", "Mehmet", "Eş")

    body = upload(client, auth).json()

    assert body["riskLevel"] == "HIGH"
    assert body["notified"] == [
        {"phoneNumber": "+905324445566", "channel": "SMS", "delivered": True},
        {"phoneNumber": "+905337778899", "channel": "SMS", "delivered": True},
    ]
    assert [n for n, _ in sms.sent] == ["+905324445566", "+905337778899"]
    text = sms.sent[0][1]
    assert "Ayşe Yılmaz" in text
    assert "+908501234567" in text  # the caller number (acceptance criterion)
    assert "Sahte polis veya savcı" in text  # the matched scenario (acceptance criterion)


def test_push_first_and_sms_only_where_push_fails(transcriber, sms):
    push = FakePush(delivered_to={"+905324445566"})
    client = make_client(transcriber, sms, push)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66", "Zeynep")
    add_contact(client, auth, "0533 777 88 99", "Mehmet", "Eş")

    notified = upload(client, auth).json()["notified"]

    assert [(n["phoneNumber"], n["channel"]) for n in notified] == [
        ("+905324445566", "PUSH"),
        ("+905337778899", "SMS"),
    ]
    assert [n for n, _ in sms.sent] == ["+905337778899"]
    alert = push.sent[0][1]
    assert alert.caller_number == "+908501234567"
    assert alert.risk_score >= 70


def test_low_risk_call_notifies_nobody(transcriber, sms):
    transcriber.text = NORMAL_CALL
    client = make_client(transcriber, sms)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")

    body = upload(client, auth).json()

    assert body["riskLevel"] == "LOW"
    assert body["notified"] == []
    assert sms.sent == []


def test_call_from_a_trusted_number_notifies_nobody(transcriber, sms):
    client = make_client(transcriber, sms)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")
    client.post("/trusted-numbers", json={"phoneNumber": CALLER, "label": "Banka"}, headers=auth)

    body = upload(client, auth).json()

    assert body["riskLevel"] == "LOW"
    assert body["notified"] == []
    assert sms.sent == []


def test_high_risk_call_without_contacts_still_works(transcriber, sms):
    client = make_client(transcriber, sms)
    auth = sign_up(client)

    resp = upload(client, auth)

    assert resp.status_code == 200
    assert resp.json()["notified"] == []


def test_unknown_caller_is_named_as_unknown(transcriber, sms):
    client = make_client(transcriber, sms)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")

    upload(client, auth, caller="")

    assert "bilinmeyen numara" in sms.sent[0][1]


def test_notifications_are_saved_and_listed_newest_first(transcriber, sms):
    client = make_client(transcriber, sms)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")
    first = upload(client, auth).json()["communicationId"]
    second = upload(client, auth).json()["communicationId"]

    items = client.get("/notifications", headers=auth).json()

    assert [i["communicationId"] for i in items] == [second, first]
    assert items[0]["contactPhone"] == "+905324445566"
    assert items[0]["callerNumber"] == "+908501234567"
    assert items[0]["channel"] == "SMS" and items[0]["delivered"] is True
    assert items[0]["detail"] == "no push service"


def test_subscribers_only_see_their_own_notifications(transcriber, sms):
    client = make_client(transcriber, sms)
    ayse = sign_up(client)
    add_contact(client, ayse, "0532 444 55 66")
    upload(client, ayse)
    other = sign_up(client, phone="0535 999 00 11", name="Ali Kaya")

    assert client.get("/notifications", headers=other).json() == []
    assert client.get("/notifications", headers={}).status_code == 401


def test_failed_sms_is_saved_as_not_delivered(transcriber):
    sms = FakeSmsGateway(fail_for={"+905324445566"})
    client = make_client(transcriber, sms)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")

    notified = upload(client, auth).json()["notified"]
    saved = client.get("/notifications", headers=auth).json()[0]

    assert notified == [{"phoneNumber": "+905324445566", "channel": "SMS", "delivered": False}]
    assert saved["delivered"] is False and "sms failed" in saved["detail"]


def test_health_shows_whether_push_is_configured(transcriber, sms):
    assert make_client(transcriber, sms).get("/health").json()["pushConfigured"] is False
    assert make_client(transcriber, sms, FakePush()).get("/health").json()["pushConfigured"] is True


def test_notification_ids_are_unique_per_contact(transcriber, sms):
    push = FakePush(delivered_to={"+905324445566", "+905337778899"})
    client = make_client(transcriber, sms, push)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")
    add_contact(client, auth, "0533 777 88 99", "Mehmet")
    assert upload(client, auth).status_code == 200
    ids = [alert.notification_id for _, alert in push.sent]
    assert len(ids) == 2
    assert all(isinstance(i, int) and i > 0 for i in ids)
    assert len(set(ids)) == 2


def test_push_ids_match_database_records(transcriber, sms):
    push = FakePush(delivered_to={"+905324445566", "+905337778899"})
    client = make_client(transcriber, sms, push)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")
    add_contact(client, auth, "0533 777 88 99", "Mehmet")
    response = upload(client, auth)
    assert response.status_code == 200
    rows = client.get("/notifications", headers=auth).json()
    assert len(rows) == 2
    assert {r["contactPhone"]: r["notificationId"] for r in rows} == {
        number: alert.notification_id for number, alert in push.sent
    }
    assert all(r["communicationId"] == response.json()["communicationId"]
               and r["channel"] == "PUSH" and r["delivered"] for r in rows)


def test_sms_fallback_updates_original_notification(transcriber, sms):
    push = FakePush()
    client = make_client(transcriber, sms, push)
    auth = sign_up(client)
    add_contact(client, auth, "0532 444 55 66")
    assert upload(client, auth).status_code == 200
    rows = client.get("/notifications", headers=auth).json()
    assert len(rows) == 1
    assert len(push.sent) == 1
    assert rows[0]["notificationId"] == push.sent[0][1].notification_id
    assert rows[0]["channel"] == "SMS"
    assert rows[0]["delivered"] is True
    assert rows[0]["detail"] != "pending"
    assert len(sms.sent) == 1

"""US-01: As a Turkcell customer, I can subscribe to Siper with my phone number."""
from siper import phone

from .conftest import PHONE, sign_up


def test_phone_numbers_are_normalized():
    for raw in ["05321112233", "5321112233", "905321112233", "+90 532 111 22 33", "0090 532 111 2233"]:
        assert phone.normalize(raw) == "+905321112233"
    assert phone.normalize("123") is None
    assert phone.is_turkish_mobile("+905321112233")
    assert not phone.is_turkish_mobile("+902562121212")


def test_invalid_number_is_rejected(client):
    resp = client.post("/auth/request-code", json={"phoneNumber": "0256 212 12 12"})
    assert resp.status_code == 400


def test_sign_up_with_verification_code_saves_subscription_date(client):
    auth = sign_up(client)
    me = client.get("/me", headers=auth).json()
    assert me["phoneNumber"] == "+905321112233"
    assert me["name"] == "Ayşe Yılmaz"
    assert me["subscriptionDate"]
    assert me["setupComplete"] is False


def test_wrong_code_is_rejected_and_attempts_are_limited(client):
    client.post("/auth/request-code", json={"phoneNumber": PHONE})
    for _ in range(5):
        assert client.post("/auth/verify", json={"phoneNumber": PHONE, "code": "000000x", "name": "A"}).status_code == 400
    assert client.post("/auth/verify", json={"phoneNumber": PHONE, "code": "000000x", "name": "A"}).status_code == 429


def test_new_subscriber_must_give_a_name(client):
    code = client.post("/auth/request-code", json={"phoneNumber": PHONE}).json()["devCode"]
    assert client.post("/auth/verify", json={"phoneNumber": PHONE, "code": code}).status_code == 400


def test_existing_subscriber_can_log_in_again_without_name(client):
    sign_up(client)
    code = client.post("/auth/request-code", json={"phoneNumber": PHONE}).json()["devCode"]
    resp = client.post("/auth/verify", json={"phoneNumber": PHONE, "code": code})
    assert resp.status_code == 200
    assert resp.json()["subscriber"]["name"] == "Ayşe Yılmaz"


def test_code_can_be_used_only_once(client):
    code = client.post("/auth/request-code", json={"phoneNumber": PHONE}).json()["devCode"]
    body = {"phoneNumber": PHONE, "code": code, "name": "Ayşe"}
    assert client.post("/auth/verify", json=body).status_code == 200
    assert client.post("/auth/verify", json=body).status_code == 400


def test_endpoints_need_a_session(client):
    assert client.get("/me").status_code == 401
    assert client.get("/me", headers={"Authorization": "Bearer wrong"}).status_code == 401

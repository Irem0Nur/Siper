"""US-04: As a subscriber, I can mark numbers as trusted so that calls from my
family and my bank are not flagged.

Acceptance criteria: calls and SMS from trusted numbers always get a low risk level.
"""
TRUSTED = "0532 999 88 77"
COMPLAINED = "+905550000001"  # has 4 complaints in callers_seed.csv


def add(client, auth, number=TRUSTED, label="Kuzenim"):
    return client.post("/trusted-numbers", json={"phoneNumber": number, "label": label}, headers=auth)


def test_add_list_and_delete_a_trusted_number(client, auth):
    resp = add(client, auth)
    assert resp.status_code == 201
    item = resp.json()
    assert item["phoneNumber"] == "+905329998877" and item["label"] == "Kuzenim"
    assert [n["numberId"] for n in client.get("/trusted-numbers", headers=auth).json()] == [item["numberId"]]
    assert client.delete(f"/trusted-numbers/{item['numberId']}", headers=auth).status_code == 204
    assert client.get("/trusted-numbers", headers=auth).json() == []


def test_invalid_duplicate_and_own_numbers_are_refused(client, auth):
    assert add(client, auth, number="12ab").status_code == 400
    assert add(client, auth, number="0532 111 22 33").status_code == 400  # the subscriber's own number
    assert add(client, auth).status_code == 201
    assert add(client, auth, number="+905329998877").status_code == 409  # same number, other format


def test_numbers_are_private_to_each_subscriber(client, auth):
    from .conftest import sign_up

    other = sign_up(client, phone="0533 444 55 66", name="Mehmet")
    item = add(client, auth).json()
    assert client.get("/trusted-numbers", headers=other).json() == []
    assert client.delete(f"/trusted-numbers/{item['numberId']}", headers=other).status_code == 404


def test_sms_from_a_trusted_number_is_always_low(client, auth):
    add(client, auth, number=COMPLAINED, label="Bankam")
    text = "Acil! Hesabınız bloke edildi, şifrenizi bu numaraya gönderin."
    result = client.post("/sms/analyze", json={"sender": COMPLAINED, "content": text}, headers=auth).json()
    assert result["riskLevel"] == "LOW"
    assert result["reasons"] == ["Güvendiğiniz bir numara: Bankam."]


def test_call_from_a_trusted_number_is_always_low(client, auth):
    before = client.get("/callers/check", params={"number": COMPLAINED}, headers=auth).json()
    assert before["riskLevel"] != "LOW"
    add(client, auth, number=COMPLAINED, label="Bankam")
    after = client.get("/callers/check", params={"number": COMPLAINED}, headers=auth).json()
    assert after["riskLevel"] == "LOW"


def test_trusted_contacts_count_as_trusted_numbers(client, auth):
    client.post(
        "/contacts", json={"name": "Annem", "phoneNumber": COMPLAINED, "relationship": "Anne"}, headers=auth
    )
    result = client.get("/callers/check", params={"number": COMPLAINED}, headers=auth).json()
    assert result["riskLevel"] == "LOW"
    assert "Annem" in result["reasons"][0]

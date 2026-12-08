"""US-02: As a subscriber, I can register one to three trusted contacts."""


def add(client, auth, number, name="Kişi", relationship="Çocuk"):
    return client.post(
        "/contacts", headers=auth, json={"name": name, "phoneNumber": number, "relationship": relationship}
    )


def test_setup_cannot_finish_without_a_contact(client, auth):
    assert client.post("/setup/complete", headers=auth).status_code == 409


def test_up_to_three_contacts_then_setup_completes(client, auth):
    for n in ["05420000001", "05420000002", "05420000003"]:
        assert add(client, auth, n).status_code == 201
    assert add(client, auth, "05420000004").status_code == 409  # fourth is refused
    assert len(client.get("/contacts", headers=auth).json()) == 3
    me = client.post("/setup/complete", headers=auth).json()
    assert me["setupComplete"] is True
    assert me["trustedContactCount"] == 3


def test_duplicate_own_and_invalid_numbers_are_refused(client, auth):
    assert add(client, auth, "05420000001").status_code == 201
    assert add(client, auth, "+90 542 000 00 01").status_code == 409
    assert add(client, auth, "0532 111 22 33").status_code == 400  # the subscriber's own number
    assert add(client, auth, "12").status_code == 400
    assert add(client, auth, "05420000009", relationship="Patron").status_code == 400


def test_last_contact_cannot_be_deleted_after_setup(client, auth):
    first = add(client, auth, "05420000001").json()
    second = add(client, auth, "05420000002").json()
    client.post("/setup/complete", headers=auth)
    assert client.delete(f"/contacts/{first['contactId']}", headers=auth).status_code == 204
    assert client.delete(f"/contacts/{second['contactId']}", headers=auth).status_code == 409


def test_contacts_are_private_to_each_subscriber(client, auth):
    from .conftest import sign_up

    contact = add(client, auth, "05420000001").json()
    other = sign_up(client, phone="05330000000", name="Mehmet")
    assert client.get("/contacts", headers=other).json() == []
    assert client.delete(f"/contacts/{contact['contactId']}", headers=other).status_code == 404

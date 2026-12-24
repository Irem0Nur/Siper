import pytest
from fastapi.testclient import TestClient

from siper.main import create_app
from siper.db import Database


@pytest.fixture
def client():
    return TestClient(create_app(db_path=":memory:"))


def login(client, number, name="Test User"):
    response = client.post(
        "/auth/request-code",
        json={"phoneNumber": number},
    )
    assert response.status_code == 200

    response = client.post(
        "/auth/verify",
        json={
            "phoneNumber": number,
            "code": response.json()["devCode"],
            "name": name,
        },
    )
    assert response.status_code == 200

    return {
        "Authorization": f"Bearer {response.json()['token']}"
    }


def device(device_id="device-001", token="test-fcm-token"):
    return {
        "deviceId": device_id,
        "fcmToken": token,
        "platform": "android",
    }


def test_register_device(client):
    headers = login(client, "05550000001")

    response = client.post(
        "/devices",
        json=device(),
        headers=headers,
    )

    assert response.status_code == 200
    assert response.json()["success"] is True


def test_register_without_auth(client):
    response = client.post(
        "/devices",
        json=device(),
    )

    assert response.status_code == 401


def test_refresh_device_token(client):
    headers = login(client, "05550000001")

    first = client.post(
        "/devices",
        json=device(token="old-token"),
        headers=headers,
    )
    assert first.status_code == 200

    second = client.post(
        "/devices",
        json=device(token="new-token"),
        headers=headers,
    )
    assert second.status_code == 200


def test_multiple_devices(client):
    headers = login(client, "05550000001")

    for i in range(3):
        response = client.post(
            "/devices",
            json=device(f"device-{i}", f"token-{i}"),
            headers=headers,
        )
        assert response.status_code == 200


def test_device_ownership(client):
    owner = login(client, "05550000001")
    other = login(client, "05550000002")

    response = client.post(
        "/devices",
        json=device(),
        headers=owner,
    )
    assert response.status_code == 200

    response = client.post(
        "/devices",
        json=device(token="attacker-token"),
        headers=other,
    )
    assert response.status_code == 409


def test_duplicate_token(client):
    headers = login(client, "05550000001")

    first = client.post(
        "/devices",
        json=device("device-1", "same-token"),
        headers=headers,
    )
    assert first.status_code == 200

    second = client.post(
        "/devices",
        json=device("device-2", "same-token"),
        headers=headers,
    )
    assert second.status_code == 409


def test_delete_device(client):
    owner = login(client, "05550000001")
    other = login(client, "05550000002")

    assert client.post(
        "/devices",
        json=device(),
        headers=owner,
    ).status_code == 200

    response = client.delete(
        "/devices/device-001",
        headers=owner,
    )
    assert response.status_code == 200

    # The deleted device can be registered again.
    assert client.post(
        "/devices",
        json=device(),
        headers=other,
    ).status_code == 200


def test_cannot_delete_another_users_device(client):
    owner = login(client, "05550000001")
    other = login(client, "05550000002")

    assert client.post(
        "/devices",
        json=device(),
        headers=owner,
    ).status_code == 200

    client.delete(
        "/devices/device-001",
        headers=other,
    )

    response = client.post(
        "/devices",
        json=device(),
        headers=other,
    )

    assert response.status_code == 409


def test_delete_without_auth(client):
    response = client.delete("/devices/device-001")
    assert response.status_code == 401


@pytest.mark.parametrize(
    "payload",
    [
        {"deviceId": "", "fcmToken": "token"},
        {"deviceId": "device", "fcmToken": ""},
        {"deviceId": "device", "fcmToken": "invalid token"},
        {"deviceId": "../device", "fcmToken": "token"},
        {
            "deviceId": "device",
            "fcmToken": "token",
            "platform": "invalid",
        },
    ],
)
def test_invalid_device_data(client, payload):
    headers = login(client, "05550000001")

    response = client.post(
        "/devices",
        json=payload,
        headers=headers,
    )

    assert response.status_code == 422


def test_database_token_lookup():
    db = Database(":memory:")

    subscriber_id = db.execute(
        """
        INSERT INTO subscriber
        (phone_number, name, subscription_date)
        VALUES (?, ?, ?)
        """,
        ("+905550000001", "Test User", "2026-12-25"),
    ).lastrowid

    assert db.register_device(
        subscriber_id,
        "device-1",
        "old-token",
        "android",
        "2026-12-25",
    )

    assert db.device_tokens_for_phone(
        "+905550000001"
    ) == ["old-token"]

    assert db.register_device(
        subscriber_id,
        "device-1",
        "new-token",
        "android",
        "2026-12-25",
    )

    assert db.device_tokens_for_phone(
        "+905550000001"
    ) == ["new-token"]

    assert db.device_tokens_for_phone(
        "+905550000002"
    ) == []

    db.delete_invalid_token("new-token")

    assert db.device_tokens_for_phone(
        "+905550000001"
    ) == []
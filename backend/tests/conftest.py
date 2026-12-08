import os
import sys
from pathlib import Path

os.environ.setdefault("SIPER_DB", ":memory:")  # keep tests from creating siper.db

import pytest
from fastapi.testclient import TestClient

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from siper.main import create_app  # noqa: E402

PHONE = "0532 111 22 33"


@pytest.fixture
def client():
    return TestClient(create_app(db_path=":memory:", dev_mode=True))


def sign_up(client, phone=PHONE, name="Ayşe Yılmaz"):
    code = client.post("/auth/request-code", json={"phoneNumber": phone}).json()["devCode"]
    resp = client.post("/auth/verify", json={"phoneNumber": phone, "code": code, "name": name})
    assert resp.status_code == 200, resp.text
    return {"Authorization": f"Bearer {resp.json()['token']}"}


@pytest.fixture
def auth(client):
    return sign_up(client)

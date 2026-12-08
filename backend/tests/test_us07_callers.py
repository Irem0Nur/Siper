"""US-07: the caller's number is checked against complaint and spoofing records."""
import pytest


@pytest.mark.parametrize("number,level", [
    ("+905550000001", "HIGH"),     # 4 complaints
    ("05550000003", "HIGH"),       # known spoofed number
    ("+905550000100", "LOW"),      # verified institution
    ("05321234567", "LOW"),        # no records
    ("+447700900999", "MEDIUM"),   # unknown foreign number
    ("", "MEDIUM"),                # hidden number
])
def test_caller_risk_levels(client, auth, number, level):
    resp = client.get("/callers/check", headers=auth, params={"number": number})
    assert resp.status_code == 200
    assert resp.json()["riskLevel"] == level


def test_caller_check_reports_complaints(client, auth):
    body = client.get("/callers/check", headers=auth, params={"number": "+905550000002"}).json()
    assert body["complaintCount"] == 1
    assert body["riskLevel"] == "MEDIUM"
    assert any("1 dolandırıcılık şikayeti" in r for r in body["reasons"])

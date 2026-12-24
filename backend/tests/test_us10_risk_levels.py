"""US-10: As a subscriber, I want each call and SMS to get a risk score and level
so that warnings appear only when needed.

Acceptance criteria: score from 0 to 100 mapped to low, medium or high; trusted
numbers always score low. (Trusted numbers are tested with US-04.)
"""
import pytest

from siper.risk import level_for


@pytest.mark.parametrize("score,level", [
    (0, "LOW"), (39, "LOW"), (40, "MEDIUM"), (69, "MEDIUM"), (70, "HIGH"), (100, "HIGH"),
])
def test_score_is_mapped_to_a_level(score, level):
    assert level_for(score) == level


@pytest.mark.parametrize("text,sender", [
    ("Akşam 7'de buluşalım mı?", "+905321112233"),
    ("Hesabınız bloke edildi, şifrenizi ve CVV kodunuzu bu numaraya yazın. Kimseye söylemeyin.", "+905321112233"),
    ("Kampanya! Tüm ürünlerde %30 indirim. Mersis:0123456789000011", "MAGAZA"),
])
def test_every_sms_gets_a_score_between_0_and_100_and_a_matching_level(client, auth, text, sender):
    r = client.post("/sms/analyze", json={"sender": sender, "content": text}, headers=auth).json()
    assert 0 <= r["riskScore"] <= 100
    assert r["riskLevel"] == level_for(r["riskScore"])


@pytest.mark.parametrize("number", ["+905550000001", "+905550000003", "+447700900123", "+905321112233", ""])
def test_every_call_gets_a_score_between_0_and_100_and_a_matching_level(client, auth, number):
    r = client.get("/callers/check", params={"number": number}, headers=auth).json()
    assert 0 <= r["riskScore"] <= 100
    assert r["riskLevel"] == level_for(r["riskScore"])


def test_score_and_level_are_saved_with_the_communication(client, auth):
    client.post("/sms/analyze", json={"sender": "+905321112233", "content": "Selam"}, headers=auth)
    history = client.get("/sms/history", headers=auth).json()
    assert history[0]["riskLevel"] == level_for(history[0]["riskScore"])

"""US-11: As a subscriber, I want my calls matched to known fraud scenarios so that
common scams such as the fake police call are caught.

Acceptance criteria: at least five scenarios with key phrases; a match raises the
risk score.
"""
from pathlib import Path

import pytest

from siper.scenarios import ScenarioMatcher

DATA = Path(__file__).resolve().parent.parent / "data" / "fraud_scenarios.json"


@pytest.fixture(scope="module")
def matcher():
    return ScenarioMatcher.load(DATA)


def test_at_least_five_scenarios_each_with_key_phrases(matcher):
    assert len(matcher.scenarios) >= 5
    for sc in matcher.scenarios:
        assert sc.scenario_name and sc.description
        assert len(sc.key_phrases) >= 5


def test_scenarios_are_listed_by_the_api(client):
    items = client.get("/scenarios").json()
    assert len(items) >= 5
    assert all(i["keyPhrases"] for i in items)


@pytest.mark.parametrize("text,scenario_id", [
    ("Ben savcı Mehmet, adınız terör soruşturmasında geçiyor, kimseye söylemeyin.", "FAKE_OFFICIAL"),
    ("Altınlarınızı bir poşete koyun, kapıya gelecek memura teslim edin.", "GOLD_HANDOVER"),
    ("Bankanızın güvenlik biriminden arıyorum, kartınız kopyalandı, şifrenizi doğrulayalım.", "FAKE_BANK"),
    ("Anneciğim kaza geçirdim, karakoldayım, avukat için acil para lazım.", "RELATIVE_EMERGENCY"),
    ("Çekilişte araba kazandınız! Teslim için önce vergi ve masraf ödemeniz gerekiyor.", "PRIZE_LOTTERY"),
    ("Kripto yatırım grubumuza katılın, uzmanlarımızla günlük getiri garantili.", "FAKE_INVESTMENT"),
])
def test_each_scenario_is_recognised(matcher, text, scenario_id):
    assert scenario_id in [m.scenario.scenario_id for m in matcher.match(text)]


@pytest.mark.parametrize("text", [
    "Akşam yemeğe gelecek misin? Annem de gelecek.",
    "Bankaya uğradım, yarın konuşuruz.",              # one phrase only
    "Maç kaçta başlıyor, kazandık mı dün?",           # "kaza" must not match "kazandık"
    "Hediyeni aldım, doğum günün kutlu olsun!",
])
def test_normal_talk_matches_no_scenario(matcher, text):
    assert matcher.match(text) == []


def test_a_match_raises_the_risk_of_an_sms(client, auth):
    plain = client.post(
        "/sms/analyze", json={"sender": "+905321112233", "content": "Merhaba, yarın ararım."}, headers=auth
    ).json()
    scam = client.post(
        "/sms/analyze",
        json={"sender": "+905321112233",
              "content": "Anneciğim telefonum bozuldu, bu yeni numaram. Kaza geçirdim, acil para lazım."},
        headers=auth,
    ).json()
    assert scam["riskScore"] > plain["riskScore"]
    assert scam["riskLevel"] == "HIGH"
    assert scam["scenarios"][0]["scenarioId"] == "RELATIVE_EMERGENCY"
    assert scam["reasons"][0].startswith("Bilinen bir dolandırıcılık senaryosuna benziyor")


def test_bank_codes_from_a_header_are_not_taken_for_the_fake_bank_scenario(client, auth):
    text = "Kartınızla internetten 89,99 TL alışveriş için tek kullanımlık şifreniz 774122. Şifreyi kimseyle paylaşmayın."
    r = client.post("/sms/analyze", json={"sender": "BANKA", "content": text}, headers=auth).json()
    assert r["riskLevel"] == "LOW"
    assert r["scenarios"] == []

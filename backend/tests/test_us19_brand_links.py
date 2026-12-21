"""US-19 (new in the Sprint 1 review): As a subscriber, I do not want warnings for
the short links that well-known companies put in their own SMS.

Acceptance criteria:
- A link whose name is the sender's own registered header (obilet.go.link from
  "obilet.com") does not raise the risk.
- Short-link domains on the known list (hb.biz, ty.gl, tgo.gl) are safe.
- The same links sent from an ordinary mobile number are still not trusted.
"""
from siper.links import LinkChecker, sender_brand

TICKET = ("Luks Seyahat firmasindan aldiginiz 07-12-2026 05:00 sefer tarihli otobus biletinizi "
          "hatirlatiriz. Bilet detaylari: https://obilet.go.link/abc123")


def test_sender_brand():
    assert sender_brand("obilet.com") == "obilet"
    assert sender_brand("HEPSIBURADA") == "hepsiburada"
    assert sender_brand("+905321112233") is None
    assert sender_brand("PTT") is None  # too short to be trusted


def test_brand_link_from_its_own_header_is_low(client, auth):
    r = client.post("/sms/analyze", json={"sender": "obilet.com", "content": TICKET}, headers=auth).json()
    assert r["riskLevel"] == "LOW", r
    assert "gönderen firmanın adını" in r["links"][0]["reason"]


def test_same_link_from_a_mobile_number_is_still_flagged(client, auth):
    r = client.post("/sms/analyze", json={"sender": "+905321112233", "content": TICKET}, headers=auth).json()
    assert r["riskLevel"] in {"MEDIUM", "HIGH"}


def test_known_short_link_domains_are_safe():
    checker = LinkChecker()
    for url in ["https://app.hb.biz/zvvmT", "https://ty.gl/gcd", "https://tgo.gl/trx"]:
        assert checker.check(url).verdict == "SAFE", url


def test_look_alike_of_the_sender_is_not_trusted():
    checker = LinkChecker()
    assert checker.check("https://edevlet-iade.xyz/odeme", sender="E-DEVLET").verdict == "SUSPICIOUS"


def test_phishing_list_wins_over_the_brand_rule():
    checker = LinkChecker({"obilet.go.link"})
    assert checker.check("https://obilet.go.link/x", sender="obilet.com").verdict == "PHISHING"

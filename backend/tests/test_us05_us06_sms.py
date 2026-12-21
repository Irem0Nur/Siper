"""US-05: incoming SMS are scanned. US-06: links in SMS are checked."""
import pytest

from siper.links import LinkChecker, extract_links


def analyze(client, auth, content, sender="+905550009999"):
    resp = client.post("/sms/analyze", headers=auth, json={"sender": sender, "content": content})
    assert resp.status_code == 200, resp.text
    return resp.json()


@pytest.mark.parametrize("message", [
    "Emniyet Müdürlüğü: hesabınız terör örgütü ile ilişkilendirildi. Acil savcılığı arayın, kimseye söylemeyin.",
    "Altınlarınızı poşete koyup kapıya bırakın, savcılık görevlisi alacak. Bu işlem gizlidir.",
    "Kart bilgilerinizi ve CVV kodunu bu numaraya gönderin, hesabınız bloke edildi.",
])
def test_fraud_sms_is_flagged(client, auth, message):
    result = analyze(client, auth, message)
    assert result["isFraud"] is True
    assert result["riskLevel"] in {"MEDIUM", "HIGH"}
    assert len(result["reasons"]) >= 2


@pytest.mark.parametrize("message", [
    "Doğrulama kodunuz 482913. Bu kodu kimseyle paylaşmayınız. Turkcell",
    "Anne akşam yemeğe geliyorum, ekmek alayım mı?",
    "Yurtiçi Kargo: gönderiniz bugün 18:00'e kadar teslim edilecektir.",
])
def test_normal_sms_is_not_flagged(client, auth, message):
    result = analyze(client, auth, message)
    assert result["isFraud"] is False
    assert result["riskLevel"] == "LOW"


def test_phishing_link_makes_sms_high_risk(client, auth):
    result = analyze(client, auth, "Kargonuz bekliyor: https://ptt-kargo-teslimat.info/odeme")
    assert result["riskLevel"] == "HIGH"
    assert result["links"][0]["verdict"] == "PHISHING"


def test_sender_with_complaints_raises_risk(client, auth):
    result = analyze(client, auth, "Merhaba, müsait olunca dönüş yapar mısınız?", sender="+905550000001")
    assert result["riskLevel"] in {"MEDIUM", "HIGH"}
    assert any("şikayet" in r for r in result["reasons"])


def test_history_lists_analyzed_messages(client, auth):
    analyze(client, auth, "Anne geliyorum")
    analyze(client, auth, "Tebrikler 5.000 TL kazandınız! Hemen tıklayın: bit.ly/odul")
    history = client.get("/sms/history", headers=auth).json()
    assert [h["riskLevel"] for h in history][0] in {"MEDIUM", "HIGH"}  # newest first
    assert len(history) == 2


# ---------- link checker unit tests (US-06) ----------
def test_links_are_extracted_without_punctuation():
    text = "Tıklayın: https://a.example.com/x?y=1, ya da www.ornek.com. Ayrıca bit.ly/abc!"
    assert extract_links(text) == ["https://a.example.com/x?y=1", "www.ornek.com", "bit.ly/abc"]
    assert extract_links("Tutar 1.250 TL, saat 14.30") == []


@pytest.mark.parametrize("url,verdict", [
    ("https://www.turkiye.gov.tr/giris", "SAFE"),
    ("https://edevlet-iade-basvuru.com/x", "PHISHING"),
    ("http://odeme.edevlet-iade-basvuru.com", "PHISHING"),  # subdomain of a listed domain
    ("bit.ly/kargo", "SUSPICIOUS"),
    ("http://185.22.10.4/login", "SUSPICIOUS"),
    ("https://ziraat-onay-guvenli.com", "SUSPICIOUS"),  # brand look-alike
    ("http://xn--ziraatbnk-9db.com", "SUSPICIOUS"),
    ("https://indirim.xyz", "SUSPICIOUS"),
    ("https://www.wikipedia.org", "UNKNOWN"),
])
def test_link_verdicts(url, verdict):
    checker = LinkChecker({"edevlet-iade-basvuru.com"})
    assert checker.check(url).verdict == verdict


# ---------- regression tests from real inbox results (sprint 1 review) ----------
# Anonymised versions of messages that the first version wrongly flagged.
@pytest.mark.parametrize("sender,message", [
    ("E-DEVLET", "Doğrulama kodunuz : 123456. Bu mesaj e-Devlet Kapısı tarafından 08/12/2026 17:35:37 itibariyle gönderilmiştir. B002"),
    ("YAPIKREDI", "1234 ile biten kartınızla MARKET mağazasından 08.12.2026 15:43 tarihinde 245,90 TL harcama yapılmıştır. B002"),
    ("BANKA", "Kartınızla internetten 89,99 TL alışveriş için tek kullanımlık şifreniz 774122. Şifreyi kimseyle paylaşmayın."),
    ("MAGAZA", "Hafta sonuna özel tüm ürünlerde %30 indirim! Ret:MAGAZA yaz 3172'ye gönder. Mersis:0123456789000011 B002"),
    ("KAFE", "Yılbaşı fırsatları başladı! Seçili ürünlerde 2. ürün %50 indirimli. B002"),
])
def test_real_world_legitimate_messages_stay_low(client, auth, sender, message):
    result = analyze(client, auth, message, sender=sender)
    assert result["riskLevel"] == "LOW", result
    assert result["isFraud"] is False


def test_advert_is_labelled_as_advert(client, auth):
    result = analyze(client, auth, "Tüm kazaklarda %40 indirim! Ret:MODA yaz 3172'ye gönder. Mersis:0123456789000011", sender="MODA")
    assert result["category"] == "ADVERT"
    assert any("Reklam" in r for r in result["reasons"])


def test_advert_with_dangerous_link_is_not_excused(client, auth):
    result = analyze(client, auth, "Kampanya! Hediyenizi almak için: https://ptt-kargo-teslimat.info/odeme B002", sender="MAGAZA")
    assert result["riskLevel"] == "HIGH"
    assert result["category"] == "FRAUD"


def test_institution_claim_from_mobile_number_is_high(client, auth):
    result = analyze(client, auth, "e-Devlet: adınıza 1.850 TL iade var, almak için IBAN bilginizi bu numaraya gönderin.", sender="+905321112233")
    assert result["riskLevel"] == "HIGH"
    assert any("sıradan bir telefon numarasından" in r for r in result["reasons"])


def test_fraud_from_mobile_number_is_high(client, auth):
    result = analyze(client, auth, "Annecim yeni numaram bu, acil 5.000 TL lazım, şu IBAN'a gönderebilir misin? Kimseye söyleme.", sender="+905321112233")
    assert result["riskLevel"] in {"MEDIUM", "HIGH"}
    assert result["category"] == "FRAUD"


# ---------- spam-folder messages (betting, loan bait, unknown links) ----------
@pytest.mark.parametrize("sender,message", [
    ("+905321112233", "Deneme bonusu 500 TL! Yatırımsız ve çevrimsiz, hemen üye ol: betgiris99.com"),
    ("BETKAZAN", "Güncel giriş adresimiz değişti, kayıp bonusu %25 seni bekliyor."),
    ("+905321112233", "Kredi başvurunuz onaylanmıştır. 40.000 TL kefilsiz kredi için dosya masrafını yatırın."),
    ("+905321112233", "Kripto grubumuza katılın, günlük %8 kazanç garantili!"),
])
def test_spam_folder_messages_are_flagged(client, auth, sender, message):
    result = analyze(client, auth, message, sender=sender)
    assert result["riskLevel"] in {"MEDIUM", "HIGH"}, result
    assert result["category"] == "FRAUD"


def test_unknown_link_from_ordinary_number_is_medium(client, auth):
    result = analyze(client, auth, "Fırsatı kaçırma, detaylar burada: super-firsat-dunyasi.com", sender="+905321112233")
    assert result["riskLevel"] in {"MEDIUM", "HIGH"}
    assert any("tanınmayan bir siteye" in r for r in result["reasons"])


def test_friend_sharing_youtube_link_stays_low(client, auth):
    result = analyze(client, auth, "Şu videoya bak çok güldüm youtube.com/watch?v=abc", sender="+905321112233")
    assert result["riskLevel"] == "LOW", result


def test_weather_snow_is_not_investment(client, auth):
    result = analyze(client, auth, "Yarın günlük kar yağışı bekleniyor, dikkatli olun.", sender="AFAD")
    assert result["riskLevel"] == "LOW", result


@pytest.mark.parametrize("sender,message", [
    ("GOCOMPANY", "Üniversitede kariyer günleri başlıyor! 15 Aralık'ta ücretsiz ve sertifikalı eğitim programı."),
    ("TURKCELL", "Salla Kazan kampanyasından kazandığınız 4 GB hediyenizin süresi doldu. Yeni hediyeniz için uygulamaya girin."),
])
def test_campaign_from_registered_header_is_advert(client, auth, sender, message):
    result = analyze(client, auth, message, sender=sender)
    assert result["riskLevel"] == "LOW", result
    assert result["category"] == "ADVERT"


@pytest.mark.parametrize("sender,message", [
    ("E-DEVLET", "Doğrulama kodunuz : 123456. Bu mesaj e-Devlet Kapısı tarafından 08/12/2026 17:35:37 itibariyle gönderilmiştir. B002"),
    ("YAPIKREDI", "1234 ile biten kartınızla MARKET mağazasından 08.12.2026 15:43 tarihinde 245,90 TL harcama yapılmıştır. B002"),
])
def test_information_messages_are_not_adverts(client, auth, sender, message):
    # B001/B002 codes appear on bank and e-Devlet information messages too.
    result = analyze(client, auth, message, sender=sender)
    assert result["riskLevel"] == "LOW"
    assert result["category"] == "NORMAL", result

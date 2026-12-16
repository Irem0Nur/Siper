"""US-05: Turkish SMS classifier with three classes: normal, fraud and advert.

A TF-IDF + logistic regression model (trained by train_model.py) gives the
probability of each class. Only the fraud probability raises the risk: an
advertisement can be annoying, but it is not fraud. Rules for known Turkish
fraud patterns add human-readable reasons and also work without a model.
"""
import re
from dataclasses import dataclass
from pathlib import Path

import joblib

from . import phone

NORMAL, FRAUD, ADVERT = 0, 1, 2
CLASS_NAMES = {NORMAL: "normal", FRAUD: "fraud", ADVERT: "advert"}

_TR_FOLD = str.maketrans({
    "ç": "c", "Ç": "c", "ğ": "g", "Ğ": "g", "ı": "i", "I": "i", "İ": "i",
    "ö": "o", "Ö": "o", "ş": "s", "Ş": "s", "ü": "u", "Ü": "u", "â": "a", "î": "i", "û": "u",
})


def normalize_text(text: str) -> str:
    """Lowercase and fold Turkish letters to ASCII (SMS is often typed without them)."""
    folded = (text or "").translate(_TR_FOLD).lower()
    folded = re.sub(r"https?://\S+|www\.\S+", " URL ", folded)
    folded = re.sub(r"\d", "0", folded)
    return re.sub(r"\s+", " ", folded).strip()


@dataclass(frozen=True)
class Rule:
    pattern: re.Pattern
    category: str  # threat, institution, pressure, lure, request, money
    reason: str


FRAUD_RULES: list[Rule] = [
    Rule(re.compile(r"hesabiniz\w*.{0,40}(teror|bloke|askiya|dondur|kapat|incelem)"), "threat",
         "Hesabınızın engellendiği ya da suça karıştığı söyleniyor."),
    Rule(re.compile(r"\b(savci|savcilik|emniyet|polis|jandarma|mahkeme|icra|masak)\w*"), "institution",
         "Polis, savcılık veya başka bir resmi kurum adına konuşuluyor."),
    Rule(re.compile(r"kimseye (soyle|anlat|bahset)|gizli tut|aileniz.{0,20}bilmemeli"), "threat",
         "Kimseye söylememeniz isteniyor (gizlilik baskısı)."),
    Rule(re.compile(r"\b(acil|hemen|derhal|son gun|00 saat icinde|bugun icinde|aksi halde)\b"), "pressure",
         "Acele etmeniz için baskı yapılıyor."),
    Rule(re.compile(r"\b(kazandiniz|odul|ikramiye|cekilis|bedava)\w*"), "lure",
         "Ödül veya kazanç vaat ediliyor."),
    Rule(re.compile(r"\b(iade|geri odeme)\w*.{0,40}(tikla|link|URL|basvur)"), "lure",
         "İade almak için bağlantıya tıklamanız isteniyor."),
    Rule(re.compile(r"(kargo|gonderi|paket)\w*.{0,60}(teslim edilemedi|adres (bilgi|guncel|onay)|gumruk|ucret)"), "lure",
         "Kargo veya teslimat sorunu bildiriliyor."),
    Rule(re.compile(r"\b(sifre|parola|cvv|kart bilgi|tek kullanimlik|dogrulama kod)\w*.{0,40}(gonder|yaz|paylas|bildir|ilet|soyle)(?!m[ae])"),
         "request", "Şifre, doğrulama kodu veya kart bilgisi isteniyor."),
    Rule(re.compile(r"\b(e-?devlet|vergi borc|trafik ceza|hgs|ogs|sgk)\w*"), "institution",
         "e-Devlet, vergi veya ceza konusunda bildirim yapılıyor."),
    Rule(re.compile(r"\b(altin|nakit|para)\w*.{0,40}(poset|teslim|getir|hesaba yatir)|\b(havale|eft|fast) yap|iban\w*.{0,30}(gonder|yatir|at)"),
         "money", "Para veya altın teslim etmeniz ya da para göndermeniz isteniyor."),
    # Typical contents of phone spam folders in Türkiye: illegal betting, loan bait,
    # "guaranteed profit" investment offers.
    Rule(re.compile(r"(bahis|casino|kumar|slot|rulet|freespin|free spin|deneme bonus|hos ?geldin bonus|yatirimsiz|cevrimsiz|kayip bonus)\w*|\bbonus\w*.{0,40}(yatir|cevir|uyelik|giris)|guncel (giris|adres)"),
         "gambling", "Yasa dışı bahis veya kumar sitesine yönlendiriyor."),
    Rule(re.compile(r"(kredi|borc)\w*.{0,40}(onaylan|hazir|tanimlan|kefilsiz|faizsiz|evraksiz|sorgusuz|findeks)|(kefilsiz|faizsiz|evraksiz|sorgusuz) (kredi|nakit)"),
         "loan", "Kolay kredi veya borç kapatma vaadiyle ön ödeme ya da bilgi istenebilir."),
    Rule(re.compile(r"(garanti|kesin|gunluk|haftalik)\w* .{0,20}(kazanc|getiri)|\b(kripto|borsa|forex|yatirim)\w*.{0,40}(kazan|getiri|karli|grup|danisman)"),
         "investment", "Gerçekçi olmayan kazanç vaat eden bir yatırım teklifi."),
]

# Legal markers of registered commercial messages (İYS rules). Fraudsters do not use them.
# Codes such as B001/B002 are not used: banks and e-Devlet put them on ordinary
# information messages (codes, card spending) too.
COMMERCIAL_MARKERS = re.compile(
    r"\bmersis\b|\bret ?: ?\w+|\biys\b|(sms|mesaj)\w* almamak icin|\bilet\w* (red|ret)\w*"
)


# Words of ordinary campaigns and announcements.
PROMO_WORDS = re.compile(
    r"\b(kampanya|indirim|firsat|hediye|ucretsiz|sertifikali|basvuru|kayit|etkinlik|"
    r"yeni sezon|koleksiyon|puan|bonus paket|sizi bekliyor|katilim)\w*"
)


# Information messages (codes, card spending, orders, appointments). They are never
# adverts, even when the model leans that way: the public training data has none.
TRANSACTIONAL = re.compile(
    r"(dogrulama|onay|guvenlik) kod|sifreniz|tek kullanimlik|harcama yapil|islem yapil|"
    r"hesabiniza .{0,40}(islen|yatir)|ekstreniz|son odeme tarihi|siparisiniz|kargo takip|"
    r"randevunuz|fatura tutar|odemeniz .{0,20}alin"
)


def is_transactional(text: str) -> bool:
    return bool(TRANSACTIONAL.search(normalize_text(text)))


def has_promo_words(text: str) -> bool:
    return bool(PROMO_WORDS.search(normalize_text(text)))


def has_commercial_markers(text: str) -> bool:
    return bool(COMMERCIAL_MARKERS.search(normalize_text(text)))


def sender_kind(sender: str | None) -> str:
    """header (alphanumeric, e.g. E-DEVLET), mobile, landline, shortcode, international or unknown."""
    raw = (sender or "").strip()
    if not raw:
        return "unknown"
    if any(ch.isalpha() for ch in raw):
        return "header"
    e164 = phone.normalize(raw)
    if e164 is None:
        digits = "".join(ch for ch in raw if ch.isdigit())
        return "shortcode" if 3 <= len(digits) <= 6 else "unknown"
    if phone.is_turkish_mobile(e164):
        return "mobile"
    return "landline" if e164.startswith("+90") else "international"


class FraudClassifier:
    def __init__(self, model=None):
        self.model = model

    @classmethod
    def load(cls, path: Path) -> "FraudClassifier":
        """Load the trained model; without one (or if it is unreadable) only the rules are used."""
        if not path.exists():
            print(f"[siper] No model at {path}; run train_model.py. Using rules only.")
            return cls(None)
        try:
            return cls(joblib.load(path))
        except Exception as exc:  # e.g. trained with another scikit-learn version
            print(f"[siper] Could not load {path} ({exc}); run train_model.py again. Using rules only.")
            return cls(None)

    @property
    def model_loaded(self) -> bool:
        return self.model is not None

    def probabilities(self, text: str) -> dict[str, float] | None:
        """{'normal': p, 'fraud': p, 'advert': p}, or None without a model."""
        if self.model is None:
            return None
        proba = self.model.predict_proba([normalize_text(text)])[0]
        result = {name: 0.0 for name in CLASS_NAMES.values()}
        for cls_id, p in zip(self.model.classes_, proba):
            result[CLASS_NAMES[int(cls_id)]] = float(p)
        return result

    @staticmethod
    def matching_rules(text: str) -> list[Rule]:
        norm = normalize_text(text)
        return [rule for rule in FRAUD_RULES if rule.pattern.search(norm)]

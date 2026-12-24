
"""Risk assessment: turns the classifier, rules, links and sender into a risk score and level.

Levels (Assignment 2, US-10): score 0-39 LOW, 40-69 MEDIUM, 70-100 HIGH.
Category: FRAUD (medium or high risk), ADVERT (a commercial message) or NORMAL.
"""
from dataclasses import dataclass, field

from .classifier import Rule
from .links import LinkVerdict

MEDIUM_THRESHOLD = 40
HIGH_THRESHOLD = 70

STRONG_FRAUD_CATEGORIES = {
    "threat", "institution", "request", "money",
    "gambling", "loan", "investment"
}


def level_for(score: int) -> str:
    if score >= HIGH_THRESHOLD:
        return "HIGH"
    if score >= MEDIUM_THRESHOLD:
        return "MEDIUM"
    return "LOW"


@dataclass
class RiskAssessment:
    risk_score: int
    risk_level: str
    reasons: list[str] = field(default_factory=list)
    category: str = "NORMAL"

    @property
    def is_fraud(self) -> bool:
        return self.risk_level != "LOW"


def assess_sms(
    probabilities: dict[str, float] | None,
    rules: list[Rule],
    links: list[LinkVerdict],
    sender_complaints: int = 0,
    sender_kind: str = "unknown",
    sender: str = "",
    commercial: bool = False,
    promo: bool = False,
    transactional: bool = False,
) -> RiskAssessment:

    if sender_kind == "header":
        rules = [r for r in rules if r.category != "institution"]

    fraud_p = probabilities["fraud"] if probabilities else None
    advert_p = probabilities.get("advert", 0.0) if probabilities else 0.0
    reasons: list[str] = []

    score = round(fraud_p * 100) if fraud_p is not None else 0
    score = max(score, min(90, 30 * len(rules)))

    if rules and fraud_p is not None:
        score += 5 * len(rules)

    if fraud_p is not None and fraud_p >= 0.4:
        reasons.append(
            f"Metin dolandırıcılık mesajlarına benziyor "
            f"(model: %{round(fraud_p * 100)})."
        )

    reasons += [r.reason for r in rules]

    dangerous_links = [
        l for l in links
        if l.verdict in ("PHISHING", "SUSPICIOUS")
    ]

    strong_rules = any(
        r.category in STRONG_FRAUD_CATEGORIES for r in rules
    )

    personal_number = sender_kind in ("mobile", "international")
    unknown_links = [l for l in links if l.verdict == "UNKNOWN"]

    excused_sender = not (
        personal_number and unknown_links and not commercial
    )

    model_says_advert = (
        advert_p >= 0.4
        and advert_p == max(probabilities.values())
        if probabilities else False
    )

    header_promo = promo and sender_kind in ("header", "shortcode")

    is_advert = (
        (commercial or model_says_advert or header_promo)
        and not dangerous_links
        and not strong_rules
        and excused_sender
        and not transactional
    )

    if is_advert:
        score = min(score, 25)
        reasons = [
            "Reklam veya kampanya mesajı; "
            "dolandırıcılık belirtisi bulunmadı."
        ]

        if commercial:
            reasons.append(
                "Kayıtlı ticari ileti işaretleri var "
                "(Mersis, İYS veya ret bilgisi)."
            )

    # Sender-based security assessment.
    if sender_kind == "header" and not dangerous_links:

        if not strong_rules and (fraud_p is None or fraud_p < 0.4):
            score = round(score * 0.5)

        elif score >= 40:
            reasons.append(
                "Kurumsal gönderen adı tek başına "
                "güvenilirlik kanıtı değildir."
            )

    elif sender_kind in ("mobile", "international") and any(
        r.category == "institution" for r in rules
    ):
        score += 20
        reasons.append(
            "Resmi bir kurum adına konuşuyor ama mesaj "
            "sıradan bir telefon numarasından gelmiş."
        )

    if personal_number and unknown_links:
        score = max(score + 25, 45)
        reasons.append(
            "Sıradan bir telefon numarası, "
            "tanınmayan bir siteye bağlantı göndermiş."
        )

    if sender_kind == "international":
        score += 10
        reasons.append("Mesaj yurt dışı numarasından gelmiş.")

    for link in links:

        if link.verdict == "PHISHING":
            score = max(score, 95)
            reasons.append(
                f"Bağlantı tehlikeli: {link.host}. {link.reason}"
            )

        elif link.verdict == "SUSPICIOUS":
            score = max(score + 20, 50)
            reasons.append(
                f"Şüpheli bağlantı: {link.host}. {link.reason}"
            )

    if sender_complaints > 0:
        score = max(score + 10 * sender_complaints, 60)
        reasons.append(
            f"Gönderen numara hakkında "
            f"{sender_complaints} şikayet var."
        )

    score = max(0, min(100, score))
    level = level_for(score)

    category = (
        "FRAUD" if level != "LOW"
        else ("ADVERT" if is_advert else "NORMAL")
    )

    if not reasons:
        reasons.append("Bilinen bir dolandırıcılık belirtisi bulunmadı.")

    return RiskAssessment(score, level, reasons, category)


def assess_caller(
    caller: dict | None,
    e164: str | None
) -> RiskAssessment:
    """US-07: risk of an incoming call from the caller's records."""

    if e164 is None:
        return RiskAssessment(
            50,
            "MEDIUM",
            ["Numara gizli ya da okunamıyor."]
        )

    if caller is None:
        score = 0
        reasons = ["Bu numara hakkında kayıt yok."]

        if not e164.startswith("+90"):
            score = 40
            reasons = ["Yurt dışı kaynaklı bir numara; dikkatli olun."]

        return RiskAssessment(score, level_for(score), reasons)

    score, reasons = 0, []

    # Spoofing detection takes priority over institution verification.
    if caller["is_spoofed"]:
        score = 90
        reasons.append(
            "Bu numaranın taklit edildiği (spoofing) biliniyor."
        )

    complaints = caller["complaint_count"]

    if complaints:
        score = max(score, min(100, 40 + 15 * complaints))
        reasons.append(
            f"Bu numara hakkında {complaints} "
            "dolandırıcılık şikayeti var."
        )

    if caller["is_verified_institution"]:
        name = caller["institution_name"] or "doğrulanmış kurum"

        if score == 0:
            reasons.append(f"Doğrulanmış kurum numarası: {name}.")

        else:
            reasons.append(
                f"{name} kayıtlı bir kurum olsa da "
                "risk belirtileri mevcut."
            )

    if not caller["phone_number"].startswith("+90"):
        score = max(score, 40)
        reasons.append("Yurt dışı kaynaklı bir numara.")

    if not reasons:
        reasons.append("Bu numara hakkında şikayet yok.")

    return RiskAssessment(score, level_for(score), reasons)


# ---------------------------------------------------------------- Sprint 2

SCENARIO_SCORE = 70
STRONG_SCENARIO_SCORE = 85


def assess_trusted(label: str) -> RiskAssessment:
    """US-04 / US-10: messages and calls from a trusted number are always low risk."""

    return RiskAssessment(
        0,
        "LOW",
        [f"Güvendiğiniz bir numara: {label}."],
        category="NORMAL"
    )


def apply_scenarios(risk: RiskAssessment, matches) -> RiskAssessment:
    """US-11: a known fraud scenario in the text raises the risk score."""

    if not matches:
        return risk

    score = risk.risk_score
    reasons = list(risk.reasons)

    for m in matches:
        floor = (
            STRONG_SCENARIO_SCORE
            if m.strength >= 3
            else SCENARIO_SCORE
        )

        score = max(score + 10, floor)

        phrases = ", ".join(
            p.rstrip("*") for p in m.matched_phrases[:4]
        )

        reasons.insert(
            0,
            f"Bilinen bir dolandırıcılık senaryosuna benziyor: "
            f"{m.scenario.scenario_name} ({phrases})."
        )

    score = min(100, score)

    return RiskAssessment(
        score,
        level_for(score),
        reasons,
        category="FRAUD"
    )


def assess_recording(
    caller_risk: RiskAssessment,
    probabilities: dict[str, float] | None,
    rules: list[Rule],
    matches,
    transcript: str,
) -> RiskAssessment:
    """US-08 + US-10: risk of a recorded call from the caller's records and what was said."""

    if not transcript.strip():
        reasons = [
            "Kayıtta anlaşılır bir konuşma bulunamadı."
        ] + caller_risk.reasons

        return RiskAssessment(
            caller_risk.risk_score,
            caller_risk.risk_level,
            reasons,
            category=_category(caller_risk)
        )

    score = caller_risk.risk_score
    reasons = list(caller_risk.reasons)

    strong = [
        r for r in rules
        if r.category in STRONG_FRAUD_CATEGORIES
    ]

    if strong:
        score = max(score, min(90, 30 * len(strong)))

        for r in strong:
            if r.reason not in reasons:
                reasons.append(r.reason)

    fraud_p = (probabilities or {}).get("fraud", 0.0)

    if fraud_p >= 0.5:
        score = max(score, int(fraud_p * 80))
        reasons.append(
            f"Konuşma dolandırıcılık metinlerine benziyor "
            f"(model: %{round(fraud_p * 100)})."
        )

    risk = RiskAssessment(
        min(100, score),
        level_for(min(100, score)),
        reasons
    )

    risk.category = _category(risk)
    risk = apply_scenarios(risk, matches)

    if risk.risk_level == "LOW" and not matches:
        risk.reasons.append(
            "Konuşmada bilinen bir dolandırıcılık senaryosu bulunmadı."
        )

    return risk


def _category(risk: RiskAssessment) -> str:
    return "FRAUD" if risk.risk_level != "LOW" else "NORMAL"

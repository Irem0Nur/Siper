from siper.classifier import FraudClassifier
from siper.risk import assess_sms, assess_caller
from siper.links import LinkChecker


def test_fake_institution_header():
    text = (
        "Hesabınız bloke edildi. "
        "Kart bilgilerinizi ve CVV kodunuzu gönderin."
    )

    result = assess_sms(
        probabilities={
            "normal": 0.05,
            "fraud": 0.90,
            "advert": 0.05,
        },
        rules=FraudClassifier.matching_rules(text),
        links=[],
        sender_kind="header",
        sender="BANKA",
    )

    assert result.risk_level == "HIGH"
    assert result.is_fraud is True


def test_normal_institution_header():
    result = assess_sms(
        probabilities={
            "normal": 0.95,
            "fraud": 0.02,
            "advert": 0.03,
        },
        rules=[],
        links=[],
        sender_kind="header",
        sender="BANKA",
    )

    assert result.risk_level == "LOW"
    assert result.is_fraud is False


def test_fake_commercial_markers():
    text = (
        "Hesabınız bloke edildi. "
        "Kart bilgilerinizi gönderin. Mersis B002"
    )

    result = assess_sms(
        probabilities={
            "normal": 0.05,
            "fraud": 0.90,
            "advert": 0.05,
        },
        rules=FraudClassifier.matching_rules(text),
        links=[],
        sender_kind="header",
        sender="BANKA",
        commercial=True,
    )

    assert result.risk_level == "HIGH"
    assert result.category == "FRAUD"

    from siper.links import LinkChecker


def test_malformed_url_does_not_crash():
    checker = LinkChecker()
    result = checker.check("https://[invalid")

    assert result.verdict == "UNKNOWN"


def test_unicode_domain_normalization():
    checker = LinkChecker()
    result = checker.check("https://örnek.com")

    assert result.host == "xn--rnek-4qa.com"
    assert result.verdict == "SUSPICIOUS"


def test_empty_url_does_not_crash():
    checker = LinkChecker()
    result = checker.check("")

    assert result.verdict == "UNKNOWN"


def test_official_domain_remains_safe():
    checker = LinkChecker()
    result = checker.check("https://www.turkiye.gov.tr")

    assert result.verdict == "SAFE"


def test_verified_institution_with_spoofing():
    caller = {
        "is_verified_institution": True,
        "institution_name": "Test Bankası",
        "is_spoofed": True,
        "complaint_count": 0,
        "phone_number": "+905550000001",
    }

    result = assess_caller(caller, caller["phone_number"])

    assert result.risk_level == "HIGH"
    assert result.risk_score >= 90

def test_verified_institution_with_complaints():
    caller = {
        "is_verified_institution": True,
        "institution_name": "Test Bankası",
        "is_spoofed": False,
        "complaint_count": 3,
        "phone_number": "+905550000002",
    }

    result = assess_caller(caller, caller["phone_number"])

    assert result.risk_level == "HIGH"


def test_verified_institution_without_risk():
    caller = {
        "is_verified_institution": True,
        "institution_name": "Test Bankası",
        "is_spoofed": False,
        "complaint_count": 0,
        "phone_number": "+905550000003",
    }

    result = assess_caller(caller, caller["phone_number"])

    assert result.risk_level == "LOW"
    assert result.risk_score == 0
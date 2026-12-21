"""US-14 Notify trusted contacts: the SMS part (push fails -> SMS).

Acceptance criterion: the contact gets a push notification or an SMS with the
caller number and the matched scenario.
"""
import pytest

from siper.sms_gateway import (
    MAX_SMS_LENGTH,
    FakeSmsGateway,
    RiskAlert,
    alert_text,
    notify_contacts,
)

ALERT = RiskAlert(
    subscriber_name="Ayşe",
    caller_number="+908501234567",
    scenario_names=("Sahte polis veya savcı", "Altın veya para teslimi"),
    risk_score=95,
)


class FakePush:
    def __init__(self, delivered=True, error=None):
        self.delivered = delivered
        self.error = error
        self.calls = []

    def send(self, phone_number, alert):
        self.calls.append(phone_number)
        if self.error:
            raise self.error
        return self.delivered


def test_sms_names_the_caller_and_the_scenario():
    text = alert_text(ALERT)
    assert "+908501234567" in text
    assert "Sahte polis veya savcı" in text
    assert "Ayşe" in text


def test_sms_without_caller_number_says_unknown():
    text = alert_text(RiskAlert("Ayşe", None, ("Sahte polis veya savcı",), 90))
    assert "bilinmeyen numara" in text


def test_sms_stays_short_even_with_long_names():
    alert = RiskAlert("A" * 150, "+908501234567", ("S" * 150,) * 4, 90)
    assert len(alert_text(alert)) <= MAX_SMS_LENGTH


def test_push_delivered_means_no_sms():
    sms, push = FakeSmsGateway(), FakePush(delivered=True)
    results = notify_contacts(["05321112233"], ALERT, sms, push)
    assert [(r.channel, r.ok) for r in results] == [("push", True)]
    assert sms.sent == []


def test_push_not_delivered_falls_back_to_sms():
    sms, push = FakeSmsGateway(), FakePush(delivered=False)
    results = notify_contacts(["05321112233"], ALERT, sms, push)
    assert [(r.channel, r.ok) for r in results] == [("sms", True)]
    assert sms.sent[0][0] == "+905321112233"
    assert "+908501234567" in sms.sent[0][1]


def test_push_error_falls_back_to_sms():
    sms = FakeSmsGateway()
    results = notify_contacts(["05321112233"], ALERT, sms, FakePush(error=TimeoutError("no answer")))
    assert results[0].channel == "sms" and results[0].ok
    assert "push error" in results[0].detail


def test_no_push_service_sends_sms():
    sms = FakeSmsGateway()
    results = notify_contacts(["05321112233"], ALERT, sms, push=None)
    assert results[0].channel == "sms" and results[0].ok


def test_each_contact_is_handled_once_and_separately():
    sms = FakeSmsGateway(fail_for={"+905324445566"})
    push = FakePush(delivered=False)
    results = notify_contacts(
        ["05321112233", "+90 532 111 22 33", "0532 444 55 66", "123"], ALERT, sms, push
    )
    by_number = {r.phone_number: r for r in results}
    assert push.calls == ["+905321112233", "+905324445566"]  # duplicate skipped
    assert by_number["+905321112233"].ok
    assert not by_number["+905324445566"].ok and "sms failed" in by_number["+905324445566"].detail
    assert by_number["123"].channel == "none"


@pytest.mark.parametrize("contacts", [[], ["abc"]])
def test_nobody_to_notify_sends_nothing(contacts):
    sms = FakeSmsGateway()
    notify_contacts(contacts, ALERT, sms, FakePush(delivered=False))
    assert sms.sent == []

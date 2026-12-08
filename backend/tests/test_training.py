"""The training script reads the public TurkishSMSCollection format and our seed data."""
from collections import Counter

from siper.classifier import ADVERT, FRAUD, NORMAL
from train_model import read_public, read_seed


def test_public_spam_becomes_advert_not_fraud():
    raw = "Message;Group\nKAMPANYA! 100 TL hediye;1\nAksam geliyorum;2\nIndirim kazandiniz;1\n"
    rows = read_public(raw, spam_label=None)
    assert rows == [("KAMPANYA! 100 TL hediye", ADVERT), ("Aksam geliyorum", NORMAL), ("Indirim kazandiniz", ADVERT)]


def test_public_csv_with_spam_ham_words():
    raw = "label,text\nham,Toplanti yarin saat ucte\nspam,Bedava internet kazandin\n"
    assert read_public(raw, spam_label=None) == [("Toplanti yarin saat ucte", NORMAL), ("Bedava internet kazandin", ADVERT)]


def test_seed_data_has_all_three_classes():
    counts = Counter(label for _, label in read_seed())
    assert counts[NORMAL] >= 80 and counts[FRAUD] >= 80 and counts[ADVERT] >= 30

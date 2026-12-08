"""Train the Siper SMS classifier (US-05).

Three classes: 0 = normal, 1 = fraud, 2 = advert (commercial / campaign).
Uses our own labelled examples (data/seed_sms.csv) and, if available, the
public TurkishSMSCollection dataset (Uysal et al., 2013; 4,751 SMS). Its
"spam" class is mostly advertising, so it is labelled ADVERT, not FRAUD:
treating adverts as fraud made the app warn about ordinary shop campaigns.

Examples:
    python train_model.py                 # seed data only
    python train_model.py --download      # also download TurkishSMSCollection
    python train_model.py --public-csv TurkishSMSCollection.csv --spam-label 1
"""
import argparse
import csv
import io
import json
import sys
import urllib.request
from collections import Counter
from pathlib import Path

import joblib
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import classification_report, confusion_matrix, f1_score, precision_score, recall_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import FeatureUnion, Pipeline

from siper.classifier import ADVERT, CLASS_NAMES, FRAUD, NORMAL, normalize_text

DATA = Path(__file__).resolve().parent / "data"
PUBLIC_URL = "https://huggingface.co/spaces/NimaKL/spamd/resolve/main/TurkishSMSCollection.csv"


def read_seed() -> list[tuple[str, int]]:
    with (DATA / "seed_sms.csv").open(encoding="utf-8") as f:
        return [(r["text"], int(r["label"])) for r in csv.DictReader(f)]


def read_public(raw: str, spam_label: str | None) -> list[tuple[str, int]]:
    """Read TurkishSMSCollection, guessing the separator and the columns.

    Spam rows become ADVERT (2), the rest NORMAL (0).
    """
    dialect = csv.Sniffer().sniff(raw[:5000], delimiters=",;\t")
    rows = list(csv.reader(io.StringIO(raw), dialect))
    header, body = rows[0], [r for r in rows[1:] if len(r) == len(rows[0])]
    columns = list(zip(*body))
    # The label column has few distinct values; the text column has the longest values.
    label_idx = min(range(len(columns)), key=lambda i: len(set(columns[i])))
    text_idx = max(range(len(columns)), key=lambda i: sum(len(v) for v in columns[i]))
    counts = Counter(columns[label_idx])
    print(f"Public data: columns={header}, text='{header[text_idx]}', label='{header[label_idx]}', values={dict(counts)}")
    if spam_label is None:
        lowered = {v.lower(): v for v in counts}
        spam_label = lowered.get("spam") or lowered.get("1")
        if spam_label is None:
            sys.exit("Could not tell which label means spam; pass --spam-label.")
        print(f"Treating label '{spam_label}' as spam. Use --spam-label if this is wrong.")
    return [(r[text_idx], ADVERT if r[label_idx] == spam_label else NORMAL) for r in body]


def describe(rows: list[tuple[str, int]]) -> dict[str, int]:
    counts = Counter(label for _, label in rows)
    return {CLASS_NAMES[c]: counts.get(c, 0) for c in CLASS_NAMES}


def build_pipeline() -> Pipeline:
    features = FeatureUnion([
        ("words", TfidfVectorizer(ngram_range=(1, 2), min_df=1, sublinear_tf=True)),
        ("chars", TfidfVectorizer(analyzer="char_wb", ngram_range=(2, 5), min_df=1, sublinear_tf=True)),
    ])
    return Pipeline([
        ("features", features),
        ("clf", LogisticRegression(class_weight="balanced", max_iter=2000, C=4.0)),
    ])


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--public-csv", type=Path, help="Path to TurkishSMSCollection.csv")
    parser.add_argument("--download", action="store_true", help="Download TurkishSMSCollection.csv")
    parser.add_argument("--spam-label", help="Label value that means spam in the public file")
    parser.add_argument("--out", type=Path, default=DATA / "model.joblib")
    args = parser.parse_args()

    data = read_seed()
    print(f"Seed data: {len(data)} messages {describe(data)}")
    raw = None
    if args.public_csv:
        raw = args.public_csv.read_text(encoding="utf-8", errors="replace")
    elif args.download:
        print(f"Downloading {PUBLIC_URL} ...")
        with urllib.request.urlopen(PUBLIC_URL, timeout=60) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
    if raw:
        public = read_public(raw, args.spam_label)
        print(f"Public data: {len(public)} messages {describe(public)}")
        data += public

    texts = [normalize_text(t) for t, _ in data]
    labels = [l for _, l in data]
    x_train, x_test, y_train, y_test = train_test_split(
        texts, labels, test_size=0.2, random_state=42, stratify=labels
    )
    model = build_pipeline().fit(x_train, y_train)
    predicted = model.predict(x_test)
    names = [CLASS_NAMES[c] for c in sorted(CLASS_NAMES)]
    print(classification_report(y_test, predicted, labels=sorted(CLASS_NAMES), target_names=names, digits=3))
    print("Confusion matrix (rows = true, columns = predicted; normal, fraud, advert):")
    print(confusion_matrix(y_test, predicted, labels=sorted(CLASS_NAMES)).tolist())

    final = build_pipeline().fit(texts, labels)  # train on everything for use
    args.out.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(final, args.out)
    not_fraud = [p for t, p in zip(y_test, predicted) if t != FRAUD]
    metrics = {
        "messages": len(texts),
        "classes": describe(list(zip(texts, labels))),
        "test_f1_fraud": round(f1_score(y_test, predicted, labels=[FRAUD], average="macro"), 3),
        "test_precision_fraud": round(precision_score(y_test, predicted, labels=[FRAUD], average="macro", zero_division=0), 3),
        "test_recall_fraud": round(recall_score(y_test, predicted, labels=[FRAUD], average="macro"), 3),
        # Share of normal + advert messages that the model wrongly called fraud.
        "test_false_alarm_rate": round(float(sum(p == FRAUD for p in not_fraud) / max(1, len(not_fraud))), 3),
        "public_data_used": bool(raw),
    }
    (args.out.with_suffix(".metrics.json")).write_text(json.dumps(metrics, indent=2))
    print(f"Saved model to {args.out}: {metrics}")


if __name__ == "__main__":
    main()

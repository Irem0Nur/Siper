"""US-11: known fraud scenarios and the key phrases that reveal them.

FraudScenario is a class of the domain model (Assignment 1): scenarioName,
description and keyPhrases. The scenarios live in data/fraud_scenarios.json, so
new ones can be added without changing the code.

A key phrase is written in the folded form that normalize_text() produces
(lower case, Turkish letters as ASCII). A trailing * allows any suffix, so
"polis*" also finds "polisten" and "polise". Without *, the whole word must match.
"""
import json
import re
from dataclasses import dataclass, field
from pathlib import Path

from .classifier import normalize_text

# A single phrase is too weak: "banka" or "hediye" alone appear in normal talk.
MIN_PHRASES = 2


@dataclass(frozen=True)
class FraudScenario:
    scenario_id: str
    scenario_name: str
    description: str
    key_phrases: tuple[str, ...]

    def find_phrases(self, folded_text: str) -> list[str]:
        """The key phrases of this scenario that occur in an already folded text."""
        return [p for p in self.key_phrases if _phrase_pattern(p).search(folded_text)]


@dataclass
class ScenarioMatch:
    scenario: FraudScenario
    matched_phrases: list[str] = field(default_factory=list)

    @property
    def strength(self) -> int:
        return len(self.matched_phrases)

    def as_dict(self) -> dict:
        return {
            "scenarioId": self.scenario.scenario_id,
            "scenarioName": self.scenario.scenario_name,
            "matchedPhrases": [p.rstrip("*") for p in self.matched_phrases],
        }


def _phrase_pattern(phrase: str) -> re.Pattern:
    words = phrase.rstrip("*").split()
    body = r"\s+".join(re.escape(w) for w in words)
    return re.compile(r"\b" + body + (r"\w*" if phrase.endswith("*") else r"\b"))


class ScenarioMatcher:
    """Finds the fraud scenarios that a text (SMS or call transcript) follows."""

    def __init__(self, scenarios: list[FraudScenario]):
        self.scenarios = scenarios

    @classmethod
    def load(cls, path: Path) -> "ScenarioMatcher":
        if not path.exists():
            return cls([])
        items = json.loads(path.read_text(encoding="utf-8"))
        return cls([
            FraudScenario(
                scenario_id=i["scenarioId"],
                scenario_name=i["scenarioName"],
                description=i["description"],
                key_phrases=tuple(i["keyPhrases"]),
            )
            for i in items
        ])

    def match(self, text: str) -> list[ScenarioMatch]:
        """Scenarios with at least MIN_PHRASES key phrases in the text, strongest first."""
        folded = normalize_text(text)
        matches = []
        for scenario in self.scenarios:
            phrases = scenario.find_phrases(folded)
            if len(phrases) >= MIN_PHRASES:
                matches.append(ScenarioMatch(scenario, phrases))
        return sorted(matches, key=lambda m: m.strength, reverse=True)

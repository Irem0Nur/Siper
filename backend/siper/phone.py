"""Phone number helpers.

All numbers are stored in E.164 form, for example +905321234567.
"""
import re

_DIGITS = re.compile(r"\D")


def normalize(raw: str) -> str | None:
    """Return the number in E.164 form, or None if it cannot be read.

    Turkish numbers may be written as 05321234567, 5321234567,
    905321234567 or +90 532 123 45 67. Other countries must start with +.
    """
    if raw is None:
        return None
    raw = raw.strip()
    if not raw:
        return None
    has_plus = raw.startswith("+") or raw.startswith("00")
    digits = _DIGITS.sub("", raw)
    if raw.startswith("00"):
        digits = digits[2:]
    if has_plus:
        if not 8 <= len(digits) <= 15:
            return None
        return "+" + digits
    if len(digits) == 12 and digits.startswith("90"):
        return "+" + digits
    if len(digits) == 11 and digits.startswith("0"):
        return "+90" + digits[1:]
    if len(digits) == 10:
        return "+90" + digits
    return None


def is_turkish_mobile(e164: str | None) -> bool:
    """True for a Turkish mobile number such as +905321234567."""
    return bool(e164) and bool(re.fullmatch(r"\+905\d{9}", e164))


def country_code(e164: str) -> str:
    """Best-effort country calling code of an E.164 number."""
    if e164.startswith("+90"):
        return "+90"
    if e164.startswith("+1"):
        return "+1"
    return e164[:3]

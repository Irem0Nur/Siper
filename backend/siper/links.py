"""US-06: find links in SMS text and check them against a phishing list."""
import ipaddress
import re
from dataclasses import dataclass
from pathlib import Path
from urllib.parse import urlsplit

# http(s)://..., www.... or a bare domain such as edevlet-iade.com/odeme
URL_PATTERN = re.compile(
    r"""(?ix)
    \b(
        (?:https?://)[^\s<>"']+
      | www\.[^\s<>"']+
      | (?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+
        (?:com|net|org|info|xyz|top|click|shop|live|online|site|icu|buzz|link|me|ly|co|io|app|tr|gd|at|id)
        (?:/[^\s<>"']*)?
    )""",
)

SHORTENERS = {
    "bit.ly", "tinyurl.com", "t.ly", "cutt.ly", "is.gd", "shorturl.at", "rebrand.ly",
    "t.co", "goo.gl", "ow.ly", "s.id", "rb.gy", "tiny.cc", "bl.ink",
}
SUSPICIOUS_TLDS = {
    "xyz", "top", "click", "shop", "live", "online", "site", "icu", "buzz", "link", "info",
}
# Words that fraudsters put in look-alike domains.
BRAND_WORDS = (
    "edevlet", "e-devlet", "turkiye", "ptt", "yurtici", "aras", "mng", "kargo", "turkcell",
    "paycell", "ziraat", "garanti", "akbank", "isbank", "yapikredi", "vakif", "halkbank",
    "hgs", "sgk", "gib", "emniyet", "polis", "savcilik", "iade",
)
# Official domains; subdomains of these are trusted.
OFFICIAL_DOMAINS = {
    "gov.tr", "turkiye.gov.tr", "turkcell.com.tr", "paycell.com", "ptt.gov.tr",
    "yurticikargo.com", "araskargo.com.tr", "mngkargo.com.tr", "ziraatbank.com.tr",
    "garantibbva.com.tr", "akbank.com", "isbank.com.tr", "yapikredi.com.tr",
    "vakifbank.com.tr", "halkbank.com.tr", "egm.gov.tr",
}
# Widely used sites that people share with each other. A link to them from a
# friend's number is normal, so it does not raise the risk.
WELL_KNOWN_DOMAINS = {
    "youtube.com", "youtu.be", "instagram.com", "google.com", "whatsapp.com",
    "x.com", "twitter.com", "linkedin.com", "spotify.com", "trendyol.com",
    "hepsiburada.com", "edu.tr", "github.com", "zoom.us", "meet.google.com",
}
# US-19: short-link domains that well-known companies use in their own SMS.
# More can be listed in data/known_short_links.txt.
KNOWN_SHORT_LINKS = {"hb.biz", "ty.gl", "tgo.gl"}
TWO_LEVEL_SUFFIXES = {"com.tr", "gov.tr", "org.tr", "net.tr", "edu.tr", "bel.tr", "co.uk"}


@dataclass
class LinkVerdict:
    url: str
    host: str
    verdict: str  # SAFE, UNKNOWN, SUSPICIOUS, PHISHING
    reason: str

    def as_dict(self) -> dict:
        return {"url": self.url, "host": self.host, "verdict": self.verdict, "reason": self.reason}


def extract_links(text: str) -> list[str]:
    """Return the links in the text, without trailing punctuation, in order."""
    found = []
    for match in URL_PATTERN.finditer(text or ""):
        url = match.group(1).rstrip(".,;:!?)]}'\"")
        if url not in found:
            found.append(url)
    return found


def _host(url: str) -> str:
    """Safely extract and normalize the hostname."""
    if not url or not isinstance(url, str):
        return ""

    url = url.strip()

    if not re.match(r"(?i)^https?://", url):
        url = "http://" + url

    try:
        parsed = urlsplit(url)
        host = (parsed.hostname or "").lower().rstrip(".")

        if not host:
            return ""

        # Normalize Unicode domain names.
        return host.encode("idna").decode("ascii")

    except (ValueError, UnicodeError):
        return ""

def registrable_domain(host: str) -> str:
    parts = host.split(".")
    if len(parts) >= 3 and ".".join(parts[-2:]) in TWO_LEVEL_SUFFIXES:
        return ".".join(parts[-3:])
    return ".".join(parts[-2:])


def _matches(host: str, domains: set[str]) -> bool:
    return any(host == d or host.endswith("." + d) for d in domains)


class LinkChecker:
    """Checks links against a phishing list plus simple warning signs."""

    def __init__(self, phishing_domains: set[str] | None = None, known_short_links: set[str] | None = None):
        self.phishing_domains = {d.lower().strip() for d in (phishing_domains or set()) if d.strip()}
        self.known_short_links = KNOWN_SHORT_LINKS | {d.lower().strip() for d in (known_short_links or set())}

    @classmethod
    def from_files(cls, *paths: Path, known_short_links: Path | None = None) -> "LinkChecker":
        """Read one domain or URL per line from each file that exists."""
        domains: set[str] = set()
        for path in paths:
            domains |= _read_domains(path)
        return cls(domains, _read_domains(known_short_links) if known_short_links else set())

    def check(self, url: str, sender: str | None = None) -> LinkVerdict:
        host = _host(url)
        if not host:
            return LinkVerdict(url, host, "UNKNOWN", "Bağlantı adresi okunamadı.")
        if _matches(host, self.phishing_domains):
            return LinkVerdict(url, host, "PHISHING", "Bu adres oltalama (phishing) listesinde.")
        if _matches(host, OFFICIAL_DOMAINS):
            return LinkVerdict(url, host, "SAFE", "Resmi kurum adresi.")
        if _matches(host, WELL_KNOWN_DOMAINS):
            return LinkVerdict(url, host, "SAFE", "Tanınmış, yaygın kullanılan bir site.")
        if _matches(host, self.known_short_links):
            return LinkVerdict(url, host, "SAFE", "Tanınmış bir firmanın kısa bağlantı adresi.")
        brand = sender_brand(sender)
        if brand and host.split(".")[0].replace("-", "") == brand:
            # US-19: e.g. obilet.go.link in an SMS from the header "obilet.com".
            return LinkVerdict(url, host, "UNKNOWN", f"Bağlantı, mesajı gönderen firmanın adını taşıyor ({brand}).")
        try:
            ipaddress.ip_address(host)
            return LinkVerdict(url, host, "SUSPICIOUS", "Alan adı yerine çıplak IP adresi kullanılmış.")
        except ValueError:
            pass
        if "xn--" in host:
            return LinkVerdict(url, host, "SUSPICIOUS", "Taklit karakterler içeren (punycode) alan adı.")
        if host in SHORTENERS:
            return LinkVerdict(url, host, "SUSPICIOUS", "Kısaltılmış bağlantı; gerçek adresi gizliyor.")
        compact = host.replace("-", "")
        if any(word.replace("-", "") in compact for word in BRAND_WORDS):
            return LinkVerdict(
                url, host, "SUSPICIOUS",
                f"Resmi bir kurumu taklit ediyor olabilir; resmi alan adı değil ({registrable_domain(host)}).",
            )
        if host.rsplit(".", 1)[-1] in SUSPICIOUS_TLDS:
            return LinkVerdict(url, host, "SUSPICIOUS", "Dolandırıcılıkta sık kullanılan bir alan adı uzantısı.")
        return LinkVerdict(url, host, "UNKNOWN", "Bilinen bir tehdit bulunmadı.")

    def check_text(self, text: str, sender: str | None = None) -> list[LinkVerdict]:
        return [self.check(u, sender) for u in extract_links(text)]


def _read_domains(path: Path) -> set[str]:
    if not path.exists():
        return set()
    domains = set()
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            domains.add(_host(line) or line.lower())
    return domains


def sender_brand(sender: str | None) -> str | None:
    """The company name in a registered SMS header: "obilet.com" -> "obilet".

    Only headers (names with letters) count, and only names of 4+ letters, so a
    phone number or a short code never makes a link look trusted.
    """
    if not sender or not any(c.isalpha() for c in sender):
        return None
    name = sender.lower().strip()
    for suffix in (".com.tr", ".com", ".net", ".org", ".tr"):
        if name.endswith(suffix):
            name = name[: -len(suffix)]
    name = "".join(c for c in name if c.isalnum())
    return name if len(name) >= 4 else None

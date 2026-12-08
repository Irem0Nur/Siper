"""Download USOM's list of malicious addresses into data/phishing_domains_usom.txt.

USOM (Ulusal Siber Olaylara Müdahale Merkezi) publishes the domains and URLs
it has identified as harmful. Restart the server after running this script.

    python scripts/update_phishing_list.py
"""
import urllib.request
from pathlib import Path

URL = "https://www.usom.gov.tr/url-list.txt"
OUT = Path(__file__).resolve().parent.parent / "data" / "phishing_domains_usom.txt"


def main() -> None:
    print(f"Downloading {URL} ...")
    request = urllib.request.Request(URL, headers={"User-Agent": "Siper/0.1 (course project)"})
    with urllib.request.urlopen(request, timeout=60) as resp:
        lines = resp.read().decode("utf-8", errors="replace").splitlines()
    entries = sorted({line.strip().lower() for line in lines if line.strip() and not line.startswith("#")})
    OUT.write_text("# Downloaded from " + URL + "\n" + "\n".join(entries) + "\n", encoding="utf-8")
    print(f"Saved {len(entries)} entries to {OUT}")


if __name__ == "__main__":
    main()

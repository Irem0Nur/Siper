"""Sprint burndown chart from the Trello board's history.

Remaining story points are counted for each day of the sprint: a story is
"burned" on the day its card is moved to the Done list. The ideal line goes
straight from the planned points to zero on the last day.

Usage (the board is public, so no Trello key is needed):
    python scripts/burndown.py --start 2026-12-16 --end 2026-12-27 \
        --stories US-08 US-10 US-11 US-04 US-19 --out burndown_sprint2.png

Use --board-json FILE to read a board export instead of downloading it
(Trello: board menu > Print, export and share > Export as JSON).
Needs matplotlib: pip install matplotlib
"""
import argparse
import json
import re
import urllib.request
from datetime import date, datetime, timedelta, timezone
from zoneinfo import ZoneInfo

BOARD_URL = "https://trello.com/b/W1LquC94.json?actions=updateCard:idList&actions_limit=1000&cards=all"
LOCAL_TZ = ZoneInfo("Europe/Istanbul")
CARD_NAME = re.compile(r"^(US-\d+)\b.*\[(\d+) SP\]")


def load_board(path: str | None) -> dict:
    if path:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    with urllib.request.urlopen(BOARD_URL, timeout=30) as resp:
        return json.load(resp)


def story_points(board: dict, stories: list[str]) -> dict[str, tuple[str, int]]:
    """story id -> (card id, points), read from card names such as 'US-08 ... [5 SP]'."""
    found = {}
    for card in board.get("cards", []):
        m = CARD_NAME.match(card.get("name", ""))
        if m and m.group(1) in stories:
            found[m.group(1)] = (card["id"], int(m.group(2)))
    return found


def done_dates(board: dict, card_ids: set[str]) -> dict[str, date]:
    """card id -> the local date it was last moved into the Done list."""
    done = {}
    for action in sorted(board.get("actions", []), key=lambda a: a["date"]):
        data = action.get("data", {})
        card_id = data.get("card", {}).get("id")
        if card_id not in card_ids or "listAfter" not in data:
            continue
        when = datetime.fromisoformat(action["date"].replace("Z", "+00:00")).astimezone(LOCAL_TZ).date()
        if data["listAfter"].get("name") == "Done":
            done[card_id] = when
        else:
            done.pop(card_id, None)  # moved back out of Done
    return done


def burndown(points: dict[str, tuple[str, int]], done: dict[str, date], start: date, end: date, today: date):
    days = [start + timedelta(d) for d in range((end - start).days + 1)]
    total = sum(p for _, p in points.values())
    ideal = [total - total * i / (len(days) - 1) for i in range(len(days))]
    actual = []
    for day in days:
        if day > today:
            break
        burned = sum(p for cid, p in points.values() if cid in done and done[cid] <= day)
        actual.append(total - burned)
    return days, ideal, actual, total


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--start", required=True, type=date.fromisoformat)
    parser.add_argument("--end", required=True, type=date.fromisoformat)
    parser.add_argument("--stories", nargs="+", required=True)
    parser.add_argument("--board-json")
    parser.add_argument("--today", type=date.fromisoformat, default=datetime.now(LOCAL_TZ).date())
    parser.add_argument("--out", default="burndown.png")
    args = parser.parse_args()

    board = load_board(args.board_json)
    points = story_points(board, args.stories)
    missing = set(args.stories) - set(points)
    if missing:
        raise SystemExit(f"No card with story points found for: {', '.join(sorted(missing))}")
    done = done_dates(board, {cid for cid, _ in points.values()})
    days, ideal, actual, total = burndown(points, done, args.start, args.end, args.today)

    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    labels = [d.strftime("%d %b") for d in days]
    fig, ax = plt.subplots(figsize=(8, 4.2), dpi=200)
    ax.plot(labels, ideal, linestyle="--", color="#9aa3ad", label="Ideal")
    ax.plot(labels[: len(actual)], actual, marker="o", color="#11294a", linewidth=2, label="Remaining (from Trello)")
    ax.set_ylim(0, total + 1)
    ax.set_ylabel("Story points remaining")
    ax.set_title(f"Sprint burndown ({total} story points)")
    ax.grid(axis="y", alpha=0.3)
    ax.legend(frameon=False)
    plt.xticks(rotation=45, ha="right")
    fig.tight_layout()
    fig.savefig(args.out)
    for story, (cid, p) in sorted(points.items()):
        print(f"{story}: {p} SP, done on {done.get(cid, '-')}")
    print(f"Saved {args.out}")


if __name__ == "__main__":
    main()

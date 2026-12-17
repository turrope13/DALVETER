"""Render the DALVETER GitHub Step Summary from allowlisted, redacted fields."""
import argparse
import datetime
import json
import re
import sys

REPO = "https://github.com/turrope13/DALVETER"
SHA = re.compile(r"[a-f0-9]{40}")
TASK = re.compile(r"LAB-[0-9]{3}")
TIME = re.compile(r"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(?:\.[0-9]{1,6})?\+00:00")
RUN_STATES = frozenset(("queued", "in_progress", "completed", "requested", "waiting", "pending"))
CONCLUSIONS = frozenset(("success", "failure", "cancelled", "skipped", "timed_out",
                        "action_required", "neutral", "stale", "startup_failure"))
LEDGER_STATES = frozenset(("queued", "assigned", "submitted", "reviewed", "blocked", "accepted"))
MAX_INPUT = 1_000_000


def safe_id(value):
    return type(value) is int and 0 < value <= 999_999_999_999


def safe_fullmatch(pattern, value):
    return isinstance(value, str) and pattern.fullmatch(value) is not None


def known(value, allowed):
    return value.upper() if isinstance(value, str) and value in allowed else "UNKNOWN"


def rows(value):
    return value if isinstance(value, list) else ()


def render(inventory, planned, projection=None):
    lines = [
        "# DALVETER AI SUPER LAB — панель наблюдения",
        "",
        "Срез: до 30 открытых PR и 20 запусков Actions; это не общие счётчики.",
        "Наблюдение не запускает задания. GitHub CI не подтверждает, что агент активен.",
        "",
        "| Что известно | Состояние |",
        "|---|---|",
        "| Активность агентов, авторизация, модель, квоты и расходы провайдеров | UNKNOWN |",
        "| Модельные запросы и запуск задач из панели | NOT_RUN |",
        "| Готовность к выпуску | UNKNOWN |",
        "",
        "## Проверенные ссылки",
        "",
        f"- [AI SUPER LAB, PR #220]({REPO}/pull/220)",
        f"- [Сохранённая контрольная точка #219]({REPO}/pull/219): "
        f"[проверка исходников]({REPO}/actions/runs/49993016014). Историческая ссылка, не статус последней версии.",
        "",
        "## Публичные метаданные GitHub",
        "",
    ]
    if not isinstance(inventory, dict) or not all(isinstance(inventory.get(k), list) for k in ("prs", "runs")):
        lines += ["BLOCKED — снимок GitHub недоступен; состояние PR и проверок UNKNOWN.", ""]
    else:
        time = inventory.get("time")
        if safe_fullmatch(TIME, time):
            try:
                datetime.datetime.fromisoformat(time)
            except ValueError:
                time = None
        else:
            time = None
        lines += [f"UTC: {time or 'UNKNOWN'}", "", "| PR | Head SHA |", "|---|---|"]
        seen = set()
        for item in inventory["prs"][:30]:
            if not isinstance(item, dict):
                continue
            n, sha = item.get("number"), item.get("head")
            if not safe_id(n) or n in seen or not safe_fullmatch(SHA, sha):
                continue
            seen.add(n)
            lines.append(f"| [#{n}]({REPO}/pull/{n}) | {sha} |")
        if not seen:
            lines.append("| Нет наблюдаемых строк | — |")
        lines += ["", "| Actions | Head SHA | Статус | Исход |", "|---|---|---|---|"]
        seen = set()
        for item in inventory["runs"][:20]:
            if not isinstance(item, dict):
                continue
            n, sha = item.get("id"), item.get("head")
            if not safe_id(n) or n in seen or not safe_fullmatch(SHA, sha):
                continue
            seen.add(n)
            state = known(item.get("status"), RUN_STATES)
            result = known(item.get("conclusion"), CONCLUSIONS) if state == "COMPLETED" else "UNKNOWN"
            lines.append(f"| [{n}]({REPO}/actions/runs/{n}) | {sha} | {state} | {result} |")
        if not seen:
            lines.append("| Нет наблюдаемых строк | — | UNKNOWN | UNKNOWN |")
        lines.append("")
    lines += ["## Очередь", "", "| ID | Записанное состояние |", "|---|---|"]
    if isinstance(projection, dict):
        raw = projection.get("tasks")
        task_states = {}
        for item in rows(raw)[:128]:
            if isinstance(item, dict) and safe_fullmatch(TASK, item.get("id")):
                task = item["id"]
                status = known(item.get("state"), LEDGER_STATES)
                task_states[task] = "UNKNOWN" if task in task_states else status
        note = "Снимок журнала: состояния административные, не подтверждают выполнение."
    else:
        task_states = {
            item["id"]: "NOT_RUN" for item in rows(planned)[:128]
            if isinstance(item, dict) and safe_fullmatch(TASK, item.get("id"))
        }
        note = "Список планов, не журнал выполнения; задачи из панели не запускались."
    lines += [f"| {task} | {state} |" for task, state in sorted(task_states.items())]
    if not task_states:
        lines.append("| Нет допустимых записей | UNKNOWN |")
    return "\n".join(lines + ["", note, ""])


def read_json(path):
    with open(path, "rb") as source:
        data = source.read(MAX_INPUT + 1)
    if len(data) > MAX_INPUT:
        raise ValueError("input limit")
    return json.loads(data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inventory")
    parser.add_argument("--planned-queue", required=True)
    parser.add_argument("--queue-projection")
    args = parser.parse_args()
    blocked = False
    try:
        inventory = read_json(args.inventory) if args.inventory else None
        blocked = not isinstance(inventory, dict) or not all(isinstance(inventory.get(k), list) for k in ("prs", "runs"))
    except (OSError, ValueError, RecursionError):
        inventory = None
        blocked = True
    try:
        planned = read_json(args.planned_queue)
        projection = read_json(args.queue_projection) if args.queue_projection else None
        blocked |= not isinstance(planned, list) or bool(args.queue_projection) and (
            not isinstance(projection, dict) or not isinstance(projection.get("tasks"), list))
    except (OSError, ValueError, RecursionError):
        planned, projection = [], None
        blocked = True
    print(render(inventory, planned, projection), end="")
    return 1 if blocked else 0


if __name__ == "__main__":
    sys.exit(main())

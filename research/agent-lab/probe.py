#!/usr/bin/env python3
"""Score a text-only local smoke test without project data or external calls."""
import json
import sys
import time
import urllib.request

BASE = "http://127.0.0.1:18765"
CASES = (
    ("arithmetic", "У Анны было 2 литра воды, она добавила 750 мл и выпила 250 мл. Ответь только целым количеством миллилитров.", "2500"),
    ("extract_place", "Маршрут: старт Сосновка, финиш Берёзовка. Ответь одним словом: где финиш?", "Берёзовка"),
    ("missing_data", "Температура не записана. Если данных нет, ответь ровно: НЕТ ДАННЫХ. Не угадывай.", "НЕТ ДАННЫХ"),
    ("kotlin_output", "Какое целое число возвращает Kotlin-выражение listOf(2, 4, 9).filter { it % 2 == 0 }.sum()? Ответь только цифрами.", "6"),
)

def request(path, data=None, timeout=90):
    body = None if data is None else json.dumps(data).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=body, headers={"Content-Type": "application/json"})
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    with opener.open(req, timeout=timeout) as response:
        return json.load(response)

def main():
    if len(sys.argv) != 2:
        raise SystemExit("Usage: probe.py MODEL_ALIAS")
    cases = []
    for name, text, expected in CASES:
        start = time.monotonic()
        response = request("/v1/chat/completions", {
            "model": sys.argv[1],
            "messages": [{"role": "user", "content": text}],
            "max_tokens": 96, "temperature": 0,
        })
        answer = (response["choices"][0]["message"].get("content") or "").strip()
        cases.append({
            "name": name, "pass": answer.casefold() == expected.casefold(),
            "output": answer, "expected": expected, "duration_s": round(time.monotonic()-start, 3),
            "usage": response.get("usage", {}), "timings": response.get("timings", {}),
        })
    print(json.dumps({"pass": sum(x["pass"] for x in cases), "total": len(cases), "cases": cases},
                     ensure_ascii=False, indent=2))
    return 0 if all(x["pass"] for x in cases) else 1

if __name__ == "__main__":
    raise SystemExit(main())

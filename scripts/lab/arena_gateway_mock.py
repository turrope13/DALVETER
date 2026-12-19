"""Offline initial gateway contract for DALVETER. No provider transport."""
import argparse
import json
from dataclasses import asdict, dataclass
from types import MappingProxyType
from typing import Optional, Sequence

_FIXTURES = MappingProxyType({
    "android-build": ("Классифицируй синтетическую компиляцию с кодом выхода 0.", "compile-ready"),
    "android-lint": ("Классифицируй синтетический отчёт Lint с одной ошибкой.", "lint-blocked"),
    "data-fixture": ("Классифицируй синтетическую пустую выборку, не подставляя данные.", "fixture-empty"),
})

@dataclass(frozen=True)
class MockReceipt:
    task: str
    synthetic_prompt: str
    expected_label: str
    provider: str = "arena-mock"
    status: str = "MOCK_ONLY"
    remote_calls: int = 0


def plan_fixture(task: str, *, mode: str = "mock") -> MockReceipt:
    """Issue a deterministic receipt; never run a model or execute its output."""
    if type(mode) is not str or mode != "mock":
        raise ValueError("Remote Arena is disabled")
    if type(task) is not str or task not in _FIXTURES:
        raise ValueError("Unknown synthetic fixture")
    prompt, label = _FIXTURES[task]
    return MockReceipt(task, prompt, label)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--task", required=True, choices=tuple(_FIXTURES))
    parser.add_argument("--mode", default="mock", choices=("mock",))
    args = parser.parse_args(argv)
    print(json.dumps(asdict(plan_fixture(args.task, mode=args.mode)), ensure_ascii=False, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

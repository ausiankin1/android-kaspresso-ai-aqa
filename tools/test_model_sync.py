#!/usr/bin/env python3
"""
test_model_sync.py — матрица трассируемости между ручными тест-кейсами (TMS) и автотестами.

Читает
  * Kotlin-исходники из --tests-dir: каждый метод @Test и его @TmsLink / @Epic / @Feature /
    @Story / @Severity (аннотации уровня класса наследуются методами)
  * выгрузку ручных кейсов (CSV) из --manual-cases:  id,title,area,priority,automation
  * опционально результаты Allure (--results-dir) — статус последнего прогона по каждому TMS id

Пишет
  * <out-dir>/traceability-matrix.json
  * <out-dir>/traceability-matrix.md

Код возврата с --check: 1, если есть автотесты без ссылки или с неизвестным TMS id, либо покрытие
ниже --min-coverage. Можно использовать как CI-гейт синхронизации кода и TMS.

Только стандартная библиотека; Python 3.9+.
"""
from __future__ import annotations

import argparse
import csv
import json
import re
import sys
from dataclasses import dataclass, field, asdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional

ANNOTATION_LINE = re.compile(r"^\s*@(\w+)\s*(?:\((.*)\))?\s*$")
STRING_ARG = re.compile(r'"((?:[^"\\]|\\.)*)"')
CLASS_DECL = re.compile(r"^\s*(?:(?:abstract|open|private|internal|data)\s+)*class\s+(\w+)")
FUN_DECL = re.compile(r"^\s*(?:(?:override|private|protected|internal|public)\s+)*fun\s+(?:<[^>]+>\s*)?(\w+)\s*\(")
PACKAGE_DECL = re.compile(r"^\s*package\s+([\w.]+)")

STATUS_ORDER = ["failed", "broken", "skipped", "unknown", "passed"]  # worst -> best


@dataclass
class AutomatedTest:
    id: str  # полное имя метода
    class_name: str
    method: str
    file: str
    line: int
    tms: List[str] = field(default_factory=list)
    epic: Optional[str] = None
    feature: Optional[str] = None
    story: Optional[str] = None
    severity: Optional[str] = None
    issues: List[str] = field(default_factory=list)


@dataclass
class ManualCase:
    id: str
    title: str
    area: str
    priority: str
    automation: str  # "yes" — нужно автоматизировать, "no" — только вручную


# --------------------------------------------------------------------------- Kotlin parsing
def _arg(raw: Optional[str]) -> Optional[str]:
    if raw is None:
        return None
    m = STRING_ARG.search(raw)
    if m:
        return m.group(1)
    tail = raw.strip().rsplit(".", 1)[-1]  # SeverityLevel.CRITICAL -> CRITICAL
    return tail or None


def parse_kotlin_file(path: Path, root: Path) -> List[AutomatedTest]:
    package = ""
    pending: List[tuple] = []  # (имя аннотации, сырой аргумент)
    class_ann: Dict[str, List[str]] = {}
    current_class = ""
    tests: List[AutomatedTest] = []

    for lineno, line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
        if (m := PACKAGE_DECL.match(line)):
            package = m.group(1)
            continue
        if (m := ANNOTATION_LINE.match(line)):
            pending.append((m.group(1), m.group(2)))
            continue
        if (m := CLASS_DECL.match(line)):
            current_class = m.group(1)
            class_ann = {}
            for name, raw in pending:
                class_ann.setdefault(name, []).append(_arg(raw))
            pending = []
            continue
        if (m := FUN_DECL.match(line)):
            names = {n for n, _ in pending}
            if "Test" in names:
                merged: Dict[str, List[Optional[str]]] = {k: list(v) for k, v in class_ann.items()}
                for name, raw in pending:  # аннотации метода перекрывают классовые для одиночных меток
                    if name in ("Epic", "Feature", "Story", "Severity"):
                        merged[name] = [_arg(raw)]
                    else:
                        merged.setdefault(name, []).append(_arg(raw))
                first = lambda k: (merged.get(k) or [None])[0]  # noqa: E731
                tests.append(AutomatedTest(
                    id=f"{package}.{current_class}.{m.group(1)}",
                    class_name=current_class,
                    method=m.group(1),
                    file=str(path.resolve().relative_to(root.resolve()) if path.resolve().is_relative_to(root.resolve()) else path),
                    line=lineno,
                    tms=[v for v in merged.get("TmsLink", []) if v],
                    epic=first("Epic"), feature=first("Feature"), story=first("Story"),
                    severity=first("Severity"),
                    issues=[v for v in merged.get("Issue", []) if v],
                ))
            pending = []
            continue
        if line.strip() and not line.strip().startswith(("//", "*", "/*")):
            # любая другая строка кода сбрасывает накопленные аннотации (например, у свойства)
            if not line.strip().startswith(("import", "package")):
                pending = []
    return tests


def scan_tests(tests_dir: Path) -> List[AutomatedTest]:
    found: List[AutomatedTest] = []
    for path in sorted(tests_dir.rglob("*.kt")):
        found.extend(parse_kotlin_file(path, Path.cwd()))
    return found


# --------------------------------------------------------------------------- manual cases / results
def load_manual_cases(path: Path) -> List[ManualCase]:
    with path.open(newline="", encoding="utf-8") as fh:
        return [
            ManualCase(
                id=row["id"].strip(), title=row["title"].strip(), area=row.get("area", "").strip(),
                priority=row.get("priority", "").strip(), automation=row.get("automation", "yes").strip().lower(),
            )
            for row in csv.DictReader(fh) if row.get("id", "").strip()
        ]


def load_last_status(results_dir: Optional[Path]) -> Dict[str, str]:
    """TMS id -> худший из найденных статусов (чтобы удачный ретрай не скрывал падение)."""
    statuses: Dict[str, str] = {}
    if not results_dir or not results_dir.is_dir():
        return statuses
    for f in results_dir.glob("*-result.json"):
        try:
            data = json.loads(f.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            continue
        status = data.get("status", "unknown")
        for link in data.get("links", []):
            if link.get("type") == "tms" and link.get("name"):
                tid = link["name"]
                old = statuses.get(tid)
                if old is None or STATUS_ORDER.index(status) < STATUS_ORDER.index(old):
                    statuses[tid] = status
    return statuses


# --------------------------------------------------------------------------- matrix
def build_matrix(tests: List[AutomatedTest], manual: List[ManualCase], last_status: Dict[str, str]) -> dict:
    by_tms: Dict[str, List[AutomatedTest]] = {}
    for t in tests:
        for tid in t.tms:
            by_tms.setdefault(tid, []).append(t)

    manual_ids = {m.id for m in manual}
    rows = []
    for m in manual:
        linked = by_tms.get(m.id, [])
        if linked:
            state = "AUTOMATED"
        elif m.automation == "no":
            state = "MANUAL_ONLY"
        else:
            state = "NOT_AUTOMATED"
        rows.append({
            **asdict(m),
            "state": state,
            "automated_tests": [t.id for t in linked],
            "last_status": last_status.get(m.id),
        })

    unlinked = [t for t in tests if not t.tms]
    orphans = [t for t in tests if t.tms and any(i not in manual_ids for i in t.tms)]
    duplicates = {tid: [t.id for t in ts] for tid, ts in by_tms.items() if len(ts) > 1}

    automatable = [r for r in rows if r["state"] != "MANUAL_ONLY"]
    covered = [r for r in automatable if r["state"] == "AUTOMATED"]
    coverage = round(100.0 * len(covered) / len(automatable), 1) if automatable else 100.0

    return {
        "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "summary": {
            "manual_cases": len(manual),
            "automatable_cases": len(automatable),
            "automated_cases": len(covered),
            "coverage_percent": coverage,
            "automated_tests": len(tests),
            "unlinked_tests": len(unlinked),
            "orphan_tests": len(orphans),
        },
        "matrix": rows,
        "unlinked_tests": [asdict(t) for t in unlinked],
        "orphan_tests": [asdict(t) for t in orphans],
        "duplicate_links": duplicates,
        "tests": [asdict(t) for t in tests],
    }


ICON = {"passed": "✅", "failed": "❌", "broken": "💥", "skipped": "⏭️", "unknown": "❔", None: "–"}
STATE_ICON = {"AUTOMATED": "🤖 автоматизирован", "NOT_AUTOMATED": "⚠️ пробел", "MANUAL_ONLY": "🖐 только вручную"}


def render_markdown(model: dict, tms_url: Optional[str]) -> str:
    s = model["summary"]

    def link(tid: str) -> str:
        return f"[{tid}]({tms_url.format(id=tid)})" if tms_url else tid

    lines = [
        "# Матрица трассируемости: ручные тест-кейсы ↔ автотесты", "",
        f"_Сформировано: {model['generated_at']}_", "",
        f"**Покрытие автоматизируемых кейсов: {s['coverage_percent']}%** "
        f"({s['automated_cases']}/{s['automatable_cases']}) · "
        f"автотестов: {s['automated_tests']} · без ссылки: {s['unlinked_tests']} · с неизвестным id: {s['orphan_tests']}", "",
        "| TMS id | Название | Область | Приоритет | Состояние | Автотесты | Последний прогон |",
        "|---|---|---|---|---|---|---|",
    ]
    for r in model["matrix"]:
        tests = "<br>".join(f"`{t.rsplit('.', 2)[-2]}.{t.rsplit('.', 1)[-1]}`" for t in r["automated_tests"]) or "–"
        lines.append(
            f"| {link(r['id'])} | {r['title']} | {r['area']} | {r['priority']} | {STATE_ICON[r['state']]} "
            f"| {tests} | {ICON.get(r['last_status'], r['last_status'])} {r['last_status'] or ''} |"
        )

    def section(title: str, items: List[dict], hint: str) -> None:
        if not items:
            return
        lines.extend(["", f"## {title}", "", hint, ""])
        for t in items:
            lines.append(f"- `{t['class_name']}.{t['method']}` ({t['file']}:{t['line']}) tms={t['tms'] or '–'}")

    section("Автотесты без ссылки на кейс", model["unlinked_tests"], "Добавьте им `@TmsLink(\"TC-xxx\")`.")
    section("Автотесты с неизвестным id", model["orphan_tests"], "`@TmsLink` указывает на id, которого нет в выгрузке ручных кейсов.")
    if model["duplicate_links"]:
        lines.extend(["", "## Несколько тестов на один TMS id", ""])
        for tid, names in model["duplicate_links"].items():
            lines.append(f"- {tid}: " + ", ".join(f"`{n.rsplit('.', 1)[-1]}`" for n in names))
    return "\n".join(lines) + "\n"


# --------------------------------------------------------------------------- CLI
def main(argv: Optional[List[str]] = None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--tests-dir", type=Path, default=Path("app/src/androidTest"))
    p.add_argument("--manual-cases", type=Path, default=Path("test-model/manual_cases.csv"))
    p.add_argument("--results-dir", type=Path, default=None, help="Allure results dir (adds last status column)")
    p.add_argument("--out-dir", type=Path, default=Path("reports"))
    p.add_argument("--tms-url", default=None, help="URL template, e.g. https://tms.example.com/case/{id}")
    p.add_argument("--check", action="store_true", help="exit 1 on unlinked/orphan tests")
    p.add_argument("--min-coverage", type=float, default=0.0, help="with --check: minimum coverage %%")
    args = p.parse_args(argv)

    if not args.tests_dir.is_dir():
        p.error(f"tests dir not found: {args.tests_dir}")
    if not args.manual_cases.is_file():
        p.error(f"manual cases file not found: {args.manual_cases}")

    tests = scan_tests(args.tests_dir)
    model = build_matrix(tests, load_manual_cases(args.manual_cases), load_last_status(args.results_dir))

    args.out_dir.mkdir(parents=True, exist_ok=True)
    (args.out_dir / "traceability-matrix.json").write_text(json.dumps(model, indent=2, ensure_ascii=False), encoding="utf-8")
    (args.out_dir / "traceability-matrix.md").write_text(render_markdown(model, args.tms_url), encoding="utf-8")

    s = model["summary"]
    print(f"Scanned {s['automated_tests']} tests -> coverage {s['coverage_percent']}% "
          f"({s['automated_cases']}/{s['automatable_cases']}), unlinked={s['unlinked_tests']}, orphan={s['orphan_tests']}")
    print(f"Wrote {args.out_dir / 'traceability-matrix.md'} and .json")

    if args.check:
        problems = []
        if s["unlinked_tests"]:
            problems.append(f"{s['unlinked_tests']} test(s) without @TmsLink")
        if s["orphan_tests"]:
            problems.append(f"{s['orphan_tests']} test(s) linked to unknown TMS ids")
        if s["coverage_percent"] < args.min_coverage:
            problems.append(f"coverage {s['coverage_percent']}% < {args.min_coverage}%")
        if problems:
            print("CHECK FAILED: " + "; ".join(problems), file=sys.stderr)
            return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

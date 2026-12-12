#!/usr/bin/env python3
"""
ai_failure_analyzer.py — разбор первопричин упавших Android UI-тестов с помощью LLM.

Конвейер
  1. Читает результаты: Allure JSON (*-result.json), старый Allure XML (*-testsuite.xml) и/или
     JUnit XML (TEST-*.xml, который пишет connectedAndroidTest).
  2. Берёт logcat каждого падения (вложение Allure или --logcat FILE) и оставляет главное:
     стеки крашей, ANR, ошибки с упоминанием приложения.
  3. Делает предварительную классификацию эвристиками (они же — офлайн-fallback).
  4. Спрашивает LLM — любой OpenAI-совместимый endpoint (OpenAI, Azure, vLLM, LM Studio, OpenRouter...)
     или локальный Ollama — о структурированном вердикте. Секреты маскируются до отправки.
  5. Пишет analysis/failure-analysis.{json,md} и добавляет Markdown в $GITHUB_STEP_SUMMARY.

Классы: PRODUCT_BUG | FLAKY_TEST | ENVIRONMENT_ISSUE | TEST_CODE_ISSUE | UNKNOWN

Примеры
  # офлайн, без LLM
  python tools/ai_failure_analyzer.py --results-dir allure-results --provider heuristic
  # бесплатно и локально
  ollama pull llama3.1 && python tools/ai_failure_analyzer.py --provider ollama --model llama3.1
  # OpenAI-совместимый API
  OPENAI_API_KEY=... python tools/ai_failure_analyzer.py --provider openai --model gpt-4o-mini

Переменные окружения (необязательны; флаги CLI важнее): LLM_PROVIDER, LLM_MODEL, LLM_BASE_URL,
LLM_API_KEY / OPENAI_API_KEY, OLLAMA_HOST.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field, asdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

CLASSES = ["PRODUCT_BUG", "FLAKY_TEST", "ENVIRONMENT_ISSUE", "TEST_CODE_ISSUE", "UNKNOWN"]
FAILED = {"failed", "broken"}
APP_PACKAGE = os.environ.get("APP_PACKAGE", "com.qa.taskexpense")


# =============================================================================== модель данных
@dataclass
class Failure:
    uid: str
    name: str
    full_name: str
    status: str
    message: str = ""
    trace: str = ""
    failing_steps: List[str] = field(default_factory=list)
    tms: List[str] = field(default_factory=list)
    labels: Dict[str, str] = field(default_factory=dict)
    attachments: List[str] = field(default_factory=list)
    logcat: str = ""
    duration_ms: Optional[int] = None
    flaky_evidence: List[str] = field(default_factory=list)  # например, «прошёл в другой попытке»
    history_id: str = ""
    all_steps: List[str] = field(default_factory=list)


@dataclass
class Verdict:
    classification: str
    confidence: float
    root_cause: str
    evidence: List[str]
    suggested_fix: str
    fix_target: str = "unknown"  # app | test | infra | unknown
    source: str = "heuristic"


# =============================================================================== разбор результатов
def _all_step_names(steps: List[dict], out: List[str]) -> None:
    for s in steps or []:
        out.append(s.get("name", ""))
        _all_step_names(s.get("steps", []), out)


def _flatten_failing_steps(steps: List[dict], out: List[str], prefix: str = "") -> None:
    for s in steps or []:
        path = f"{prefix}{s.get('name', '?')}"
        child_start = len(out)
        _flatten_failing_steps(s.get("steps", []), out, prefix=path + " > ")
        if s.get("status") in FAILED and len(out) == child_start:  # только самый вложенный упавший шаг
            out.append(path)


def parse_allure_json(results_dir: Path) -> Tuple[List[Failure], Dict[str, List[str]]]:
    """Возвращает (падения, историю), где история: historyId -> статусы (ретраи)."""
    failures: List[Failure] = []
    history: Dict[str, List[str]] = {}
    for f in sorted(results_dir.glob("*-result.json")):
        try:
            d = json.loads(f.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError) as e:
            print(f"warn: cannot read {f.name}: {e}", file=sys.stderr)
            continue
        status = d.get("status", "unknown")
        hid = d.get("historyId") or d.get("fullName") or f.name
        history.setdefault(hid, []).append(status)
        if status not in FAILED:
            continue
        details = d.get("statusDetails") or {}
        labels = {l.get("name", ""): l.get("value", "") for l in d.get("labels", []) if l.get("name") not in ("tag",)}
        steps: List[str] = []
        _flatten_failing_steps(d.get("steps", []), steps)
        every_step: List[str] = []
        _all_step_names(d.get("steps", []), every_step)
        fail = Failure(
            uid=d.get("uuid") or f.stem,
            name=d.get("name", f.stem),
            full_name=d.get("fullName", d.get("name", f.stem)),
            status=status,
            history_id=hid,
            all_steps=every_step,
            message=details.get("message", "") or "",
            trace=details.get("trace", "") or "",
            failing_steps=steps,
            tms=[l["name"] for l in d.get("links", []) if l.get("type") == "tms" and l.get("name")],
            labels={k: v for k, v in labels.items() if k in ("epic", "feature", "story", "severity", "owner")},
            attachments=[a.get("name", "") for a in d.get("attachments", [])],
            duration_ms=(d["stop"] - d["start"]) if "start" in d and "stop" in d else None,
        )
        if details.get("flaky"):
            fail.flaky_evidence.append("Allure пометил тест как flaky")
        for a in d.get("attachments", []):
            if "logcat" in a.get("name", "").lower() and a.get("source"):
                p = results_dir / a["source"]
                if p.is_file():
                    fail.logcat = p.read_text(encoding="utf-8", errors="replace")
        failures.append(fail)
    return failures, history


def _strip_ns(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


def parse_xml_results(directory: Path) -> List[Failure]:
    """Старый Allure XML (<test-case status=...>) и JUnit XML (<testcase><failure/>)."""
    failures: List[Failure] = []
    for f in sorted(list(directory.rglob("*-testsuite.xml")) + list(directory.rglob("TEST-*.xml"))):
        try:
            root = ET.parse(f).getroot()
        except ET.ParseError as e:
            print(f"warn: cannot parse {f.name}: {e}", file=sys.stderr)
            continue
        for el in root.iter():
            tag = _strip_ns(el.tag)
            if tag == "test-case" and el.get("status") in FAILED:  # Allure 1
                fail_el = next((c for c in el if _strip_ns(c.tag) == "failure"), None)
                msg = trace = ""
                if fail_el is not None:
                    msg = next((c.text or "" for c in fail_el if _strip_ns(c.tag) == "message"), "")
                    trace = next((c.text or "" for c in fail_el if _strip_ns(c.tag) == "stack-trace"), "")
                name = next((c.text or "" for c in el if _strip_ns(c.tag) == "name"), el.get("name", "?"))
                failures.append(Failure(uid=f"{f.stem}:{name}", name=name, full_name=name,
                                        status=el.get("status", "failed"), message=msg, trace=trace))
            elif tag == "testcase":  # JUnit
                bad = next((c for c in el if _strip_ns(c.tag) in ("failure", "error")), None)
                if bad is None:
                    continue
                cls, name = el.get("classname", ""), el.get("name", "?")
                failures.append(Failure(
                    uid=f"{f.stem}:{cls}.{name}", name=name, full_name=f"{cls}.{name}",
                    status="failed" if _strip_ns(bad.tag) == "failure" else "broken",
                    message=bad.get("message", "") or "", trace=bad.text or "",
                ))
    return failures


def collect_failures(results_dir: Path, junit_dir: Optional[Path]) -> List[Failure]:
    failures: List[Failure] = []
    seen: set = set()
    if results_dir.is_dir():
        json_failures, history = parse_allure_json(results_dir)
        for fl in json_failures:
            if "passed" in history.get(fl.history_id, []):
                fl.flaky_evidence.append("тот же тест прошёл в другой попытке (ретрай)")
        failures += json_failures
        if not failures:  # старый XML — только если JSON нет
            failures += parse_xml_results(results_dir)
    if junit_dir and junit_dir.is_dir():
        failures += parse_xml_results(junit_dir)
    unique: List[Failure] = []
    for fl in failures:
        key = fl.full_name.split("#")[-1].replace(" ", "")
        if key not in seen:
            seen.add(key)
            unique.append(fl)
    return unique


# =============================================================================== logcat
LOG_INTERESTING = re.compile(
    r"FATAL EXCEPTION|AndroidRuntime|ANR in|Process: |am_crash|am_anr|StrictMode|Fatal signal|"
    r"Caused by:|\bE/|\sE\s+\S+\s*:|INSTRUMENTATION_|DeadObject|OutOfMemory|"
    + re.escape(APP_PACKAGE)
)


def reduce_logcat(text: str, max_chars: int) -> str:
    """Оставляет блоки крашей и строки ошибок/приложения (новые в конце), не длиннее max_chars."""
    if not text:
        return ""
    lines = text.splitlines()
    keep = [False] * len(lines)
    for i, ln in enumerate(lines):
        if "FATAL EXCEPTION" in ln or "ANR in" in ln:
            for j in range(max(0, i - 1), min(len(lines), i + 40)):  # берём весь стек
                keep[j] = True
        elif LOG_INTERESTING.search(ln) and (" E " in ln or " W " in ln or APP_PACKAGE in ln):
            keep[i] = True
    out = [ln for ln, k in zip(lines, keep) if k] or lines[-60:]
    joined = "\n".join(out)
    return joined[-max_chars:] if len(joined) > max_chars else joined


REDACTIONS = [
    (re.compile(r"(?i)bearer\s+[a-z0-9._\-]{16,}"), "Bearer <redacted>"),
    (re.compile(r"(?i)(api[_-]?key|token|secret|password|passwd)(\"?\s*[:=]\s*\"?)[^\s\"&,;]+"), r"\1\2<redacted>"),
    (re.compile(r"\bsk-[A-Za-z0-9_\-]{16,}"), "<redacted-key>"),
    (re.compile(r"\bAIza[0-9A-Za-z_\-]{30,}"), "<redacted-key>"),
    (re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+"), "<redacted-email>"),
]


def redact(text: str) -> str:
    for rx, repl in REDACTIONS:
        text = rx.sub(repl, text)
    return text


# =============================================================================== эвристики
ENV_PATTERNS = [
    (r"INSTALL_FAILED|INSTRUMENTATION_ABORTED|Process crashed|DeadObjectException|UiAutomation not connected|"
     r"device offline|No space left on device|Unable to connect to adb|emulator.*(hang|died)|"
     r"System UI isn't responding|MANAGE_EXTERNAL_STORAGE", "признак ошибки инфраструктуры или эмулятора"),
    (r"UnknownHostException|Failed to connect to|ConnectException|ECONNREFUSED|Network is unreachable",
     "сеть недоступна с тестового устройства"),
]
FLAKY_PATTERNS = [
    (r"NoMatchingViewException|NoMatchingRootException|AppNotIdleException|PerformException|"
     r"timed out waiting|Timeout waiting|IdlingResourceTimeoutException",
     "таймаут View/idle — типичный симптом проблем синхронизации"),
]
SLEEP_IN_TRACE = re.compile(r"Thread\.sleep|SystemClock\.sleep|\bsleep\b|fixed \d+ ?ms|visible after \d+ ?ms", re.I)
ASSERT_PATTERNS = re.compile(r"AssertionError|AssertionFailedError|Expected|expected:<|has text|ComparisonFailure")


def heuristic_verdict(f: Failure) -> Verdict:
    blob = f"{f.message}\n{f.trace}"
    evidence: List[str] = []

    if f.flaky_evidence:
        evidence += f.flaky_evidence
        return Verdict("FLAKY_TEST", 0.85, "Тест то проходит, то падает на одном и том же коде: результат недетерминирован.",
                       evidence, "Замените фиксированные sleep на flaky-safe ожидания; дождитесь стабильного состояния до проверки.",
                       "test")

    for pat, why in ENV_PATTERNS:
        if re.search(pat, blob, re.I) or re.search(pat, f.logcat, re.I):
            return Verdict("ENVIRONMENT_ISSUE", 0.7, f"Падение совпадает с признаком проблемы окружения: {why}.",
                           [why], "Перезапустите на чистом эмуляторе; проверьте adb, эмулятор, хранилище и сеть.", "infra")

    app_crash = re.search(r"FATAL EXCEPTION.*?\n(?:.*\n){0,8}?.*" + re.escape(APP_PACKAGE), f.logcat)
    if app_crash:
        return Verdict("PRODUCT_BUG", 0.85, "Процесс приложения упал во время теста (FATAL EXCEPTION в коде приложения).",
                       ["FATAL EXCEPTION с фреймами из " + APP_PACKAGE], "Исправьте краш по стектрейсу из logcat.",
                       "app")

    if SLEEP_IN_TRACE.search(blob) or any(SLEEP_IN_TRACE.search(x) for x in f.all_steps):
        return Verdict("FLAKY_TEST", 0.6, "Тест полагается на фиксированную паузу: результат проверки зависит от таймингов.",
                       ["фиксированная пауза в шагах, сообщении или стеке"], "Используйте flaky-safe проверки Kaspresso вместо sleep.", "test")

    for pat, why in FLAKY_PATTERNS:
        if re.search(pat, blob):
            return Verdict("FLAKY_TEST", 0.5, f"Вероятная проблема синхронизации: {why}.", [why],
                           "Проверьте локатор; если он верен, добавьте ожидание или flaky-safe обёртку.", "test")

    if ASSERT_PATTERNS.search(blob):
        return Verdict("PRODUCT_BUG", 0.6,
                       "Функциональная проверка упала с детерминированным расхождением ожидаемого и фактического: поведение приложения отличается от требований.",
                       [f.message.strip().splitlines()[0][:200] if f.message.strip() else "расхождение в проверке"],
                       "Сравните фактическое и ожидаемое значения, найдите формирующий их код и исправьте логику.", "app")

    return Verdict("UNKNOWN", 0.2, "Недостаточно данных для уверенного вердикта.", [], "Разберите стектрейс, скриншот и logcat вручную.")


# =============================================================================== клиенты LLM
SYSTEM_PROMPT = f"""You are a senior Android QA automation engineer doing failure triage.
Classify ONE failed UI test (Kaspresso/Espresso, Allure report) into exactly one class:
- PRODUCT_BUG: the app behaves wrongly (assertion on real values mismatches, app crash, logic error).
- FLAKY_TEST: non-deterministic timing/synchronization problem (sleeps, races, animations, retries pass).
- ENVIRONMENT_ISSUE: emulator/adb/network/storage/permission-setup problem unrelated to the code under test.
- TEST_CODE_ISSUE: deterministic defect in the test (wrong locator, wrong expectation, bad setup).
- UNKNOWN: not enough evidence.
Be skeptical, cite concrete evidence from the message, steps, trace or logcat. Do not invent facts.
Write root_cause, evidence and suggested_fix in Russian; keep JSON keys and class names in English.
Reply with ONLY a JSON object:
{{"classification": one of {CLASSES}, "confidence": number 0..1, "root_cause": string,
 "evidence": [string, ...], "suggested_fix": string, "fix_target": "app"|"test"|"infra"|"unknown"}}"""


def build_user_prompt(f: Failure, hint: Verdict, max_trace: int) -> str:
    payload = {
        "test": f.full_name,
        "status": f.status,
        "labels": f.labels,
        "tms": f.tms,
        "duration_ms": f.duration_ms,
        "failing_steps": f.failing_steps,
        "failure_message": f.message[:2000],
        "stack_trace": f.trace[:max_trace],
        "logcat_excerpt": f.logcat,
        "retry_or_flaky_evidence": f.flaky_evidence,
        "static_hint_may_be_wrong": {"classification": hint.classification, "reason": hint.root_cause},
    }
    return redact(json.dumps(payload, ensure_ascii=False, indent=2))


class LlmError(RuntimeError):
    pass


def _post(url: str, body: dict, headers: Dict[str, str], timeout: int) -> dict:
    try:
        import requests  # ленивый импорт: --provider heuristic работает без зависимостей
    except ImportError as e:
        raise LlmError("the 'requests' package is missing: pip install -r requirements.txt") from e
    try:
        r = requests.post(url, json=body, headers=headers, timeout=timeout)
    except requests.RequestException as e:
        raise LlmError(f"request to {url} failed: {e}") from e
    if r.status_code >= 400:
        raise LlmError(f"{url} -> HTTP {r.status_code}: {r.text[:300]}")
    try:
        return r.json()
    except ValueError as e:
        raise LlmError(f"non-JSON response from {url}") from e


def call_openai_compatible(base_url: str, model: str, api_key: str, system: str, user: str, timeout: int) -> str:
    url = base_url.rstrip("/") + "/chat/completions"
    headers = {"Authorization": f"Bearer {api_key}"} if api_key else {}
    body = {"model": model, "temperature": 0,
            "messages": [{"role": "system", "content": system}, {"role": "user", "content": user}],
            "response_format": {"type": "json_object"}}
    try:
        data = _post(url, body, headers, timeout)
    except LlmError as e:
        if "HTTP 400" in str(e):  # часть совместимых серверов не принимает response_format
            body.pop("response_format")
            data = _post(url, body, headers, timeout)
        else:
            raise
    try:
        return data["choices"][0]["message"]["content"]
    except (KeyError, IndexError, TypeError) as e:
        raise LlmError(f"unexpected response shape: {str(data)[:200]}") from e


def call_ollama(host: str, model: str, system: str, user: str, timeout: int) -> str:
    body = {"model": model, "stream": False, "format": "json",
            "options": {"temperature": 0, "num_ctx": 8192},
            "messages": [{"role": "system", "content": system}, {"role": "user", "content": user}]}
    data = _post(host.rstrip("/") + "/api/chat", body, {}, timeout)
    try:
        return data["message"]["content"]
    except (KeyError, TypeError) as e:
        raise LlmError(f"unexpected Ollama response: {str(data)[:200]}") from e


def parse_verdict(text: str, source: str) -> Verdict:
    text = text.strip()
    text = re.sub(r"^```(?:json)?\s*|\s*```$", "", text)
    m = re.search(r"\{.*\}", text, re.S)
    if not m:
        raise LlmError("no JSON object in LLM answer")
    try:
        d = json.loads(m.group(0))
    except json.JSONDecodeError as e:
        raise LlmError(f"invalid JSON from LLM: {e}") from e
    cls = str(d.get("classification", "")).strip().upper().replace(" ", "_")
    if cls not in CLASSES:
        raise LlmError(f"unknown classification {cls!r}")
    try:
        conf = max(0.0, min(1.0, float(d.get("confidence", 0.5))))
    except (TypeError, ValueError):
        conf = 0.5
    ev = d.get("evidence", [])
    return Verdict(
        classification=cls, confidence=conf, root_cause=str(d.get("root_cause", "")).strip(),
        evidence=[str(x) for x in ev] if isinstance(ev, list) else [str(ev)],
        suggested_fix=str(d.get("suggested_fix", "")).strip(),
        fix_target=str(d.get("fix_target", "unknown")).lower(), source=source,
    )


def resolve_provider(args: argparse.Namespace) -> Tuple[str, str, str, str]:
    """-> (provider, model, base_url, api_key)"""
    provider = (args.provider or os.environ.get("LLM_PROVIDER") or "auto").lower()
    api_key = os.environ.get(args.api_key_env, "") or os.environ.get("LLM_API_KEY", "") or os.environ.get("OPENAI_API_KEY", "")
    ollama_host = os.environ.get("OLLAMA_HOST", "http://localhost:11434")
    if not ollama_host.startswith("http"):
        ollama_host = "http://" + ollama_host
    if provider == "auto":
        if api_key:
            provider = "openai"
        else:
            try:
                import requests
                requests.get(ollama_host + "/api/tags", timeout=2).raise_for_status()
                provider = "ollama"
            except Exception:  # noqa: BLE001 — любая ошибка означает, что локальной LLM нет
                provider = "heuristic"
    model = args.model or os.environ.get("LLM_MODEL") or ("llama3.1" if provider == "ollama" else "gpt-4o-mini")
    if provider == "ollama":
        base = args.base_url or os.environ.get("LLM_BASE_URL") or ollama_host
    else:
        base = args.base_url or os.environ.get("LLM_BASE_URL") or os.environ.get("OPENAI_BASE_URL") or "https://api.openai.com/v1"
    return provider, model, base, api_key


def analyze(f: Failure, provider: str, model: str, base: str, key: str, args: argparse.Namespace) -> Tuple[Verdict, Verdict]:
    hint = heuristic_verdict(f)
    if provider == "heuristic":
        return hint, hint
    prompt = build_user_prompt(f, hint, args.max_trace_chars)
    if args.dry_run:
        print(f"----- prompt for {f.name} -----\n{prompt}\n")
        return hint, hint
    try:
        raw = (call_ollama(base, model, SYSTEM_PROMPT, prompt, args.timeout) if provider == "ollama"
               else call_openai_compatible(base, model, key, SYSTEM_PROMPT, prompt, args.timeout))
        return parse_verdict(raw, f"{provider}:{model}"), hint
    except LlmError as e:
        print(f"warn: LLM failed for {f.name} ({e}); using heuristic verdict", file=sys.stderr)
        hint.source = f"heuristic (LLM error: {str(e)[:120]})"
        return hint, hint


# =============================================================================== отчёт
ICONS = {"PRODUCT_BUG": "🐞", "FLAKY_TEST": "🎲", "ENVIRONMENT_ISSUE": "🏗️", "TEST_CODE_ISSUE": "🧪", "UNKNOWN": "❔"}


def render_markdown(items: List[dict], meta: dict) -> str:
    counts = {c: sum(1 for i in items if i["verdict"]["classification"] == c) for c in CLASSES}
    out = ["# 🤖 AI-анализ упавших тестов", "",
           f"_{meta['generated_at']} · провайдер `{meta['provider']}` · модель `{meta['model']}` · падений: {len(items)}_", "",
           "| Класс | Кол-во |", "|---|---|"]
    out += [f"| {ICONS[c]} {c} | {n} |" for c, n in counts.items() if n]
    if not items:
        out.append("| ✅ падений нет | 0 |")
    for it in items:
        v, f = it["verdict"], it["failure"]
        out += ["", f"## {ICONS[v['classification']]} {f['name']}", "",
                f"- **Вердикт:** `{v['classification']}` (уверенность {v['confidence']:.0%}, источник: {v['source']})",
                f"- **Тест:** `{f['full_name']}`" + (f" · TMS: {', '.join(f['tms'])}" if f["tms"] else ""),
                f"- **Первопричина:** {v['root_cause']}",
                f"- **Как исправить ({v['fix_target']}):** {v['suggested_fix']}"]
        if f["failing_steps"]:
            out.append(f"- **Упавший шаг:** {f['failing_steps'][0]}")
        if v["evidence"]:
            out += ["- **Доказательства:**"] + [f"  - {e}" for e in v["evidence"]]
        if f["message"]:
            out += ["", "<details><summary>Сообщение об ошибке</summary>", "", "```", f["message"][:1500], "```", "</details>"]
    return "\n".join(out) + "\n"


# =============================================================================== CLI
def main(argv: Optional[List[str]] = None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--results-dir", type=Path, default=Path("allure-results"))
    p.add_argument("--junit-dir", type=Path, default=None, help="dir with JUnit XML (e.g. app/build/outputs/androidTest-results)")
    p.add_argument("--logcat", type=Path, default=None, help="full logcat file used when a test has no logcat attachment")
    p.add_argument("--out-dir", type=Path, default=Path("analysis"))
    p.add_argument("--provider", choices=["auto", "openai", "ollama", "heuristic"], default=None)
    p.add_argument("--model", default=None)
    p.add_argument("--base-url", default=None, help="OpenAI-compatible base URL (.../v1) or Ollama host")
    p.add_argument("--api-key-env", default="LLM_API_KEY", help="env var that holds the API key")
    p.add_argument("--max-tests", type=int, default=25, help="analyse at most N failures (cost guard)")
    p.add_argument("--max-log-chars", type=int, default=6000)
    p.add_argument("--max-trace-chars", type=int, default=4000)
    p.add_argument("--timeout", type=int, default=180, help="LLM request timeout, seconds")
    p.add_argument("--dry-run", action="store_true", help="print the redacted prompts, do not call the LLM")
    p.add_argument("--fail-on", nargs="*", default=[], choices=CLASSES,
                   help="exit 2 if any failure gets one of these classes (e.g. PRODUCT_BUG)")
    args = p.parse_args(argv)

    failures = collect_failures(args.results_dir, args.junit_dir)
    if not failures:
        print("No failed tests found - nothing to analyse.")
        args.out_dir.mkdir(parents=True, exist_ok=True)
        meta = {"generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"), "provider": "-", "model": "-"}
        (args.out_dir / "failure-analysis.json").write_text(json.dumps({"meta": meta, "failures": []}, indent=2))
        (args.out_dir / "failure-analysis.md").write_text(render_markdown([], meta))
        return 0

    global_log = args.logcat.read_text(encoding="utf-8", errors="replace") if args.logcat and args.logcat.is_file() else ""
    for f in failures:
        f.logcat = reduce_logcat(f.logcat or global_log, args.max_log_chars)

    provider, model, base, key = resolve_provider(args)
    if provider == "openai" and not key and "api.openai.com" in base:
        print("warn: no API key found (LLM_API_KEY / OPENAI_API_KEY); falling back to heuristics", file=sys.stderr)
        provider = "heuristic"
    print(f"Analysing {min(len(failures), args.max_tests)}/{len(failures)} failure(s) with provider={provider} model={model}")

    items: List[dict] = []
    for f in failures[: args.max_tests]:
        verdict, hint = analyze(f, provider, model, base, key, args)
        print(f"  {ICONS[verdict.classification]} {verdict.classification:<18} {f.full_name}")
        items.append({"failure": {k: v for k, v in asdict(f).items() if k not in ("logcat", "trace")} | {
                          "trace_head": f.trace[:1500], "logcat_excerpt_chars": len(f.logcat)},
                      "verdict": asdict(verdict), "heuristic_hint": asdict(hint)})

    meta = {"generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
            "provider": provider, "model": model if provider != "heuristic" else "-",
            "total_failures": len(failures), "analysed": len(items)}
    args.out_dir.mkdir(parents=True, exist_ok=True)
    (args.out_dir / "failure-analysis.json").write_text(json.dumps({"meta": meta, "failures": items}, indent=2, ensure_ascii=False), encoding="utf-8")
    md = render_markdown(items, meta)
    (args.out_dir / "failure-analysis.md").write_text(md, encoding="utf-8")
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as fh:
            fh.write(md)
    print(f"Wrote {args.out_dir / 'failure-analysis.md'} and .json")

    if args.fail_on and any(i["verdict"]["classification"] in args.fail_on for i in items):
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())

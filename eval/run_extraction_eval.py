#!/usr/bin/env python3
"""Extraction evaluation runner v2 (Milestone 2).

Runs every labeled case in extraction-v1.jsonl against GET /leave on a
locally running leave-assistant server and reports per-field exact-match
accuracy. No dependencies beyond Python 3 stdlib.

v2 changes: unbuffered per-case progress output (so a slow/hanging model
call is visible), per-case latency capture, and a 45 s per-call timeout.

Usage:
    python run_extraction_eval.py [--base http://localhost:8080]
                                  [--dataset extraction-v1.jsonl]
                                  [--report eval-results.json]

Requires: the server started with a valid GEMINI_API_KEY (the /leave
endpoint calls the chat model). Record model id, date, and the resulting
per-field table in Handbook-ai/docs/EXPERIMENTS.md.
"""

import argparse
import json
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

FIELDS = ["employee", "leaveType", "startDate", "endDate", "reason"]
CALL_TIMEOUT_S = 45


def load_cases(path):
    cases = []
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            cases.append(json.loads(line))
    return cases


def call_leave(base, message):
    url = f"{base}/leave?" + urllib.parse.urlencode({"message": message})
    req = urllib.request.Request(url, headers={"Accept": "application/json"})
    with urllib.request.urlopen(req, timeout=CALL_TIMEOUT_S) as resp:
        return json.loads(resp.read().decode("utf-8"))


def norm(value):
    if value is None:
        return None
    value = str(value).strip()
    return value if value else None


def score_case(expected, actual):
    per_field = {}
    for field in FIELDS:
        exp = norm(expected.get(field))
        act = norm(actual.get(field))
        if exp is None:
            # Abstention contract: model may omit the field, return null,
            # or (employee only) answer "unknown".
            if act is None or act.lower() == "unknown":
                per_field[field] = "pass"
            else:
                per_field[field] = "fail:expected-absent"
        else:
            per_field[field] = "pass" if act == exp else f"fail:expected:{exp}:got:{act}"
    return per_field


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="http://localhost:8080")
    parser.add_argument("--dataset", default=Path(__file__).with_name("extraction-v1.jsonl"))
    parser.add_argument("--report", default=Path(__file__).with_name("eval-results.json"))
    args = parser.parse_args()

    dataset = Path(args.dataset)
    report_path = Path(args.report)
    cases = load_cases(dataset)
    print(f"Extraction evaluation - dataset: {dataset.name} ({len(cases)} cases)",
          flush=True)

    results = []
    for case in cases:
        entry = {"id": case["id"], "note": case.get("note", "")}
        print(f"[{case['id']}] calling /leave ...", flush=True)
        started = time.monotonic()
        try:
            actual = call_leave(args.base, case["message"])
            entry["latency_s"] = round(time.monotonic() - started, 2)
            entry["actual"] = actual
            entry["per_field"] = score_case(case["expected"], actual)
            print(f"[{case['id']}] done in {entry['latency_s']}s "
                  f"-> {entry['per_field']}", flush=True)
        except Exception as exc:  # noqa: BLE001 - report, then continue
            entry["latency_s"] = round(time.monotonic() - started, 2)
            entry["error"] = repr(exc)
            entry["per_field"] = {f: "fail:error" for f in FIELDS}
            print(f"[{case['id']}] ERROR after {entry['latency_s']}s: {exc!r}",
                  flush=True)
        results.append(entry)

    totals = {f: {"pass": 0, "total": 0} for f in FIELDS}
    for entry in results:
        for field, outcome in entry["per_field"].items():
            totals[field]["total"] += 1
            if outcome == "pass":
                totals[field]["pass"] += 1

    print(f"\n{'field':<12}{'correct':>8}{'/total':>8}  accuracy")
    for field in FIELDS:
        p_cnt = totals[field]["pass"]
        t_cnt = totals[field]["total"]
        pct = f"{100.0 * p_cnt / t_cnt:.1f}%" if t_cnt else "n/a"
        print(f"{field:<12}{p_cnt:>8}{t_cnt:>8}  {pct}")

    overall_pass = sum(totals[f]["pass"] for f in FIELDS)
    overall_total = sum(totals[f]["total"] for f in FIELDS)
    print(f"{'overall':<12}{overall_pass:>8}{overall_total:>8}  "
          f"{100.0 * overall_pass / overall_total:.1f}%")

    latencies = [e["latency_s"] for e in results if "latency_s" in e]
    if latencies:
        print(f"latency: mean {sum(latencies)/len(latencies):.1f}s, "
              f"max {max(latencies):.1f}s over {len(latencies)} calls")

    fails = [e for e in results if any(o != "pass" for o in e["per_field"].values())]
    print(f"\n{len(fails)} case(s) with at least one failing field:")
    for entry in fails:
        print(f"  {entry['id']}: { {f: o for f, o in entry['per_field'].items() if o != 'pass'} }")

    report_path.write_text(json.dumps({
        "dataset": str(dataset),
        "results": results,
        "totals": totals,
        "overall": {"pass": overall_pass, "total": overall_total},
    }, indent=2), encoding="utf-8")
    print(f"\nFull report written to {report_path}", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())

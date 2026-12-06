#!/usr/bin/env python3
"""Metrics of one bench agent, from its transcript (a jsonl file of ~/.claude/projects/*/*/subagents/).

  bench/metrics.py TRANSCRIPT.jsonl [WORKDIR]

Prints one line per metric, ready for the table of a report (bench/README.md):
  runs of run.sh, runs until the first PASS, distinct compile errors, doc tokens read, source files read outside doc/,
  tool calls, tokens (context read over all the calls, and the largest context), tokens of the final code of WORKDIR.
Tokens are estimated at 4 characters. The invented API and the runtime failures are read by hand from the transcript:
the runs of run.sh that fail with 'cannot find symbol' name the invented one.
"""
import json
import os
import re
import sys


def blocks(content):
    return content if isinstance(content, list) else []


def text_of(result):
    content = result.get("content")
    if isinstance(content, list):
        return "".join(b.get("text", "") for b in content if isinstance(b, dict))
    return content or ""


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    calls = {}
    order = []
    seen = set()
    total_ctx = max_ctx = api_calls = 0
    for line in open(sys.argv[1], errors="replace"):
        try:
            d = json.loads(line)
        except ValueError:
            continue
        msg = d.get("message")
        if not isinstance(msg, dict):
            continue
        if d.get("type") == "assistant":
            usage = msg.get("usage") or {}
            if msg.get("id") not in seen and usage:
                seen.add(msg.get("id"))
                ctx = sum(usage.get(k, 0) for k in ("input_tokens", "cache_read_input_tokens", "cache_creation_input_tokens"))
                total_ctx += ctx
                max_ctx = max(max_ctx, ctx)
                api_calls += 1
            for b in blocks(msg.get("content")):
                if b.get("type") == "tool_use":
                    calls[b["id"]] = {"name": b["name"], "input": b.get("input", {}), "result": ""}
                    order.append(b["id"])
        elif d.get("type") == "user":
            for b in blocks(msg.get("content")):
                if b.get("type") == "tool_result" and b.get("tool_use_id") in calls:
                    calls[b["tool_use_id"]]["result"] = text_of(b)
    runs = [calls[i] for i in order if calls[i]["name"] == "Bash" and "run.sh" in calls[i]["input"].get("command", "")]
    first_pass = next((n + 1 for n, c in enumerate(runs) if re.search(r"^PASS", c["result"], re.M)), None)
    errors = set()
    for c in runs:
        for m in re.finditer(r"^\S+\.java:\d+: (.*)(?:\n\s+symbol:\s+(.*))?$", c["result"], re.M):
            errors.add((m.group(1) + " " + (m.group(2) or "")).strip())
    doc_chars = 0
    docs = []
    src_reads = []
    for i in order:
        c = calls[i]
        path = c["input"].get("file_path", "")
        cmd = c["input"].get("command", "")
        if c["name"] == "Read" and "/ewol/doc/" in path:
            docs.append(os.path.basename(path))
            doc_chars += len(c["result"])
        elif c["name"] == "Read" and "/src/" in path and "/bench/" not in path:
            src_reads.append(path)
        elif c["name"] == "Bash" and re.search(r"(cat|sed|head|tail|grep|cs)\b.*(/ewol/src|ewol/doc)", cmd):
            if "/ewol/doc" in cmd:
                doc_chars += len(c["result"])
                docs.append("(shell) " + cmd[:60])
            else:
                src_reads.append("(shell) " + cmd[:80])
    code_chars = 0
    if len(sys.argv) > 2:
        for root, _, files in os.walk(sys.argv[2]):
            if ".bench-build" in root:
                continue
            for f in files:
                if f.endswith((".java", ".json")):
                    code_chars += len(open(os.path.join(root, f), errors="replace").read())
    print("tool calls              ", len(order))
    print("runs of run.sh          ", len(runs))
    print("runs until the first PASS", first_pass if first_pass else "never")
    print("distinct compile errors ", len(errors))
    for e in sorted(errors):
        print("    ", e)
    print("doc tokens read (est.)  ", doc_chars // 4, "from", len(docs), "reads:", ", ".join(sorted(set(docs))))
    print("source reads outside doc", len(src_reads))
    for s in src_reads[:10]:
        print("    ", s)
    print("tokens, context read    ", total_ctx, "over", api_calls, "model calls; largest context", max_ctx)
    if len(sys.argv) > 2:
        print("tokens of final code    ", code_chars // 4)


if __name__ == "__main__":
    sys.exit(main())

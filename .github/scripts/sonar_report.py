"""Export SonarQube results (measures, quality gate, issues, security hotspots) to
summary.md, issues.csv, hotspots.csv and report.html for the secure-coding evidence."""
import base64
import csv
import html
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

HOST = os.environ.get("SONAR_HOST_URL", "http://localhost:9000")
TOKEN = os.environ.get("SONAR_TOKEN", "")
OUT = sys.argv[1] if len(sys.argv) > 1 else "sonar-report"
METRICS = ["bugs", "vulnerabilities", "security_hotspots", "code_smells", "ncloc",
           "duplicated_lines_density", "reliability_rating", "security_rating", "sqale_rating"]
RATING = {"1.0": "A", "2.0": "B", "3.0": "C", "4.0": "D", "5.0": "E"}


def get(path, **params):
    url = f"{HOST}{path}?{urllib.parse.urlencode(params)}"
    req = urllib.request.Request(url)
    req.add_header("Authorization", "Basic " + base64.b64encode(f"{TOKEN}:".encode()).decode())
    with urllib.request.urlopen(req, timeout=60) as resp:
        return json.load(resp)


def paged(path, key, page_size=100, **params):
    """Read every page of a list API. A failing call is reported and skipped, so one
    bad request never stops the whole report."""
    items, page = [], 1
    while True:
        try:
            data = get(path, p=page, ps=page_size, **params)
        except urllib.error.HTTPError as e:
            body = e.read().decode("utf-8", "replace")[:300]
            print(f"WARNING: {path} {params} page {page} -> HTTP {e.code} {body}")
            return items
        items.extend(data.get(key, []))
        total = data.get("paging", {}).get("total", data.get("total", 0))
        if page * page_size >= total or not data.get(key) or page * page_size >= 10000:
            return items
        page += 1


def main():
    os.makedirs(OUT, exist_ok=True)
    projects = [c["key"] for c in get("/api/components/search", qualifiers="TRK", ps=100)["components"]]
    projects.sort()
    rows, issues, hotspots = [], [], []
    for key in projects:
        try:
            measures = {m["metric"]: m.get("value", "") for m in
                        get("/api/measures/component", component=key, metricKeys=",".join(METRICS))["component"]["measures"]}
            gate = get("/api/qualitygates/project_status", projectKey=key)["projectStatus"]["status"]
        except urllib.error.HTTPError as e:
            print(f"WARNING: could not read measures for {key}: HTTP {e.code}")
            measures, gate = {}, "NOT ANALYSED"
        rows.append((key, gate, measures))
        for i in paged("/api/issues/search", "issues", componentKeys=key, resolved="false"):
            issues.append({
                "project": key, "key": i["key"], "type": i.get("type"), "severity": i.get("severity"),
                "rule": i.get("rule"), "file": i.get("component", "").split(":", 1)[-1],
                "line": i.get("line", ""), "message": i.get("message", "")})
        for h in paged("/api/hotspots/search", "hotspots", projectKey=key):
            hotspots.append({
                "project": key, "key": h["key"], "category": h.get("securityCategory"),
                "probability": h.get("vulnerabilityProbability"), "status": h.get("status"),
                "file": h.get("component", "").split(":", 1)[-1], "line": h.get("line", ""),
                "message": h.get("message", "")})

    with open(f"{OUT}/issues.csv", "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=["project", "key", "type", "severity", "rule", "file", "line", "message"])
        w.writeheader(); w.writerows(issues)
    with open(f"{OUT}/hotspots.csv", "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=["project", "key", "category", "probability", "status", "file", "line", "message"])
        w.writeheader(); w.writerows(hotspots)

    md = ["## SonarQube results", "",
          "| Project | Quality gate | Bugs | Vulnerabilities | Hotspots | Code smells | Security | Reliability | Maintainability | Lines |",
          "|---|---|---|---|---|---|---|---|---|---|"]
    for key, gate, m in rows:
        md.append(f"| {key} | {gate} | {m.get('bugs','')} | {m.get('vulnerabilities','')} | {m.get('security_hotspots','')} | "
                  f"{m.get('code_smells','')} | {RATING.get(m.get('security_rating',''),'')} | "
                  f"{RATING.get(m.get('reliability_rating',''),'')} | {RATING.get(m.get('sqale_rating',''),'')} | {m.get('ncloc','')} |")
    by_sev = {}
    for i in issues:
        by_sev[(i["type"], i["severity"])] = by_sev.get((i["type"], i["severity"]), 0) + 1
    md += ["", f"Open issues: {len(issues)}  |  Security hotspots: {len(hotspots)}", "",
           "| Type | Severity | Count |", "|---|---|---|"]
    for (t, s), c in sorted(by_sev.items(), key=lambda x: (-x[1], x[0])):
        md.append(f"| {t} | {s} | {c} |")
    open(f"{OUT}/summary.md", "w").write("\n".join(md) + "\n")

    def table(items, cols):
        head = "".join(f"<th>{html.escape(c)}</th>" for c in cols)
        body = "".join("<tr>" + "".join(f"<td>{html.escape(str(r.get(c, '')))}</td>" for c in cols) + "</tr>" for r in items)
        return f"<table><tr>{head}</tr>{body}</table>"
    summary_rows = [{"project": k, "gate": g, **{x: m.get(x, "") for x in METRICS}} for k, g, m in rows]
    page = ("<!DOCTYPE html><html><head><meta charset='utf-8'><title>SonarQube report - Scholar-Finder</title>"
            "<style>body{font-family:Arial,sans-serif;margin:24px;color:#000}table{border-collapse:collapse;margin:12px 0;font-size:12px}"
            "td,th{border:1px solid #000;padding:4px 6px;text-align:left;vertical-align:top}</style></head><body>"
            "<h1>SonarQube report - Scholar-Finder</h1><h2>Projects</h2>" + table(summary_rows, ["project", "gate"] + METRICS) +
            f"<h2>Security hotspots ({len(hotspots)})</h2>" + table(hotspots, ["project", "category", "probability", "status", "file", "line", "message"]) +
            f"<h2>Issues ({len(issues)})</h2>" + table(issues, ["project", "type", "severity", "rule", "file", "line", "message"]) +
            "</body></html>")
    open(f"{OUT}/report.html", "w").write(page)
    print(f"Exported {len(projects)} projects, {len(issues)} issues, {len(hotspots)} hotspots to {OUT}/")


if __name__ == "__main__":
    main()
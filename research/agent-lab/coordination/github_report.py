"""Read-only bounded reporting; never infer agent activity from an author's display name."""
import json
import datetime
import sys
import re
import urllib.request

ROOT="https://api.github.com/repos/turrope13/DALVETER"

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError("Unexpected GitHub redirect")

def fetch(path):
    req=urllib.request.Request(ROOT+path,headers={"Accept":"application/vnd.github+json","User-Agent":"DALVETER-lab-report"})
    with urllib.request.build_opener(NoRedirect()).open(req,timeout=20) as response:
        data=response.read(12_000_001)
        if len(data)>12_000_000:
            raise ValueError("Response too large")
        return json.loads(data)

def verify_run(url, head, get=fetch):
    match = re.fullmatch(r"https://github\.com/turrope13/DALVETER/actions/runs/([0-9]+)", url)
    if not match or not re.fullmatch(r"[a-f0-9]{40}", head):
        return False
    run_id = int(match.group(1))
    run = get(f"/actions/runs/{run_id}")
    if not (run.get("id") == run_id and run.get("head_sha") == head
            and run.get("repository", {}).get("full_name") == "turrope13/DALVETER"
            and run.get("status") == "completed" and run.get("conclusion") == "success"):
        return False
    result = get(f"/actions/runs/{run_id}/jobs?per_page=100")
    jobs = result.get("jobs", [])
    return bool(jobs and len(jobs) == result.get("total_count")
                and all(j.get("head_sha") == head and j.get("status") == "completed"
                        and j.get("conclusion") == "success" for j in jobs))

def collect(get=fetch):
    pulls=get("/pulls?state=open&sort=updated&direction=desc&per_page=30")
    recent=get("/actions/runs?per_page=20")["workflow_runs"]
    return {"time":datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "scope":"Latest 30 open PRs and 20 workflow runs only; not total counts",
            "prs":[{"number":p["number"],"head":p["head"]["sha"],"branch":p["head"]["ref"]} for p in pulls],
            "runs":[{"id":r["id"],"head":r["head_sha"],"status":r["status"],"conclusion":r["conclusion"]} for r in recent],
            "agent_activity":"UNKNOWN unless separately attested in Dot ledger"}

def main():
    try:
        print(json.dumps(collect(),ensure_ascii=False,indent=2))
    except (OSError,ValueError,KeyError,TypeError) as exc:
        print("BLOCKED: GitHub inventory unavailable:",type(exc).__name__,file=sys.stderr)
        return 1
    return 0

if __name__=="__main__":
    sys.exit(main())

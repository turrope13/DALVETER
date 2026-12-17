import concurrent.futures
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from orchestrator import Ledger, path_ok, overlapping

BASE="a"*40
HEAD="b"*40

def spec(i, files=None, priority=1, depends=None, base=BASE):
    return {"id":i,"title":"Synthetic task","base":base,"priority":priority,
            "files":files or ["app/src/"+i+".kt"],"acceptance":"Host checks","depends":depends or []}

class LabTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.path=Path(self.tmp.name)/"ledger.sqlite"
        self.l=Ledger(self.path)
    def tearDown(self):
        self.l.db.close()
        self.tmp.cleanup()
    def attest(self,a="gemini",remaining=90,slots=10):
        self.l.attest(a,remaining,slots,2,"synthetic")
    def test_blocked_antigravity_refuses_attest_and_both_claim_paths(self):
        self.attest("gemini")
        self.l.add(spec("waiting"))
        before = self.l.report()["providers"]["gemini"]["quota"]
        with self.assertRaisesRegex(ValueError, "Provider unavailable"):
            self.attest("antigravity")
        self.assertIsNone(self.l.db.execute("SELECT agent FROM quota WHERE agent=?", ("antigravity",)).fetchone())
        for claim in (self.l.claim, lambda agent: self.l.claim_many(agent, 2)):
            with self.assertRaisesRegex(ValueError, "Provider unavailable"):
                claim("antigravity")
        self.assertEqual(self.l.report()["counts"]["queued"], 1)
        self.assertEqual(self.l.report()["providers"]["gemini"]["quota"], before)

    def test_blocked_antigravity_status_and_no_entitlement_survive_reopen(self):
        # Stale ledger data may exist from a prior version/configuration. Do not expose or use it.
        self.l.db.execute("INSERT INTO quota VALUES(?,?,?,?,?)",
                          ("antigravity", 99, 5, "2099-01-01T00:00:00+00:00", "synthetic"))
        reopened = Ledger(self.path)
        try:
            report = reopened.report()
            self.assertEqual(report["providers"]["antigravity"], {
                "channel": "disabled", "activation": "BLOCKED_UNAVAILABLE", "quota": None,
            })
            self.assertEqual(report["providers"]["gemini"]["activation"], "NOT_VERIFIED_BY_LAB")
            self.assertEqual(report["provider_calls_by_lab"], 0)
            self.assertEqual(report["budget_rub"], 0)
            with self.assertRaisesRegex(ValueError, "Provider unavailable"):
                reopened.claim_many("antigravity", 2)
        finally:
            reopened.db.close()

    def test_hosted_provider_holds_cannot_claim_or_fall_back_to_another_agent(self):
        from orchestrator import AGENTS

        self.attest("dot")
        self.l.add(spec("waiting"))
        dot_before = self.l.report()["providers"]["dot"]["quota"]
        for agent in ("google-jules", "qwen-code", "kilo-code", "github-copilot-cli", "mistral-vibe"):
            with self.subTest(agent=agent):
                self.assertEqual(AGENTS[agent]["parallel"], 0)
                self.assertIs(AGENTS[agent]["automated_api"], False)
                with self.assertRaisesRegex(ValueError, "Provider unavailable"):
                    self.attest(agent)
                self.assertIsNone(self.l.db.execute("SELECT agent FROM quota WHERE agent=?", (agent,)).fetchone())
                self.l.db.execute("INSERT INTO quota VALUES(?,?,?,?,?)",
                                  (agent, 99, 5, "2099-01-01T00:00:00+00:00", "synthetic"))
                with self.assertRaisesRegex(ValueError, "Provider unavailable"):
                    self.l.claim(agent)
                with self.assertRaisesRegex(ValueError, "Provider unavailable"):
                    self.l.claim_many(agent, 2)
                report = self.l.report()
                self.assertEqual(report["providers"][agent], {
                    "channel": "disabled", "activation": "BLOCKED_UNAVAILABLE", "quota": None,
                })
                self.assertEqual(report["counts"]["queued"], 1)
                self.assertEqual(report["counts"]["assigned"], 0)
                self.assertEqual(report["providers"]["dot"]["quota"], dot_before)
                self.assertEqual(report["provider_calls_by_lab"], 0)

    def test_unknown_quota(self):
        self.l.add(spec("one"))
        with self.assertRaises(ValueError): self.l.claim("gemini")
    def test_threshold(self):
        self.attest(remaining=10)
        with self.assertRaises(ValueError): self.l.claim("gemini")
    def test_stale_quota(self):
        self.attest()
        self.l.db.execute("UPDATE quota SET until='2000-01-01T00:00:00+00:00'")
        with self.assertRaises(ValueError): self.l.claim("gemini")
    def test_no_slots(self):
        self.attest(slots=0)
        with self.assertRaises(ValueError): self.l.claim("gemini")
    def test_queue_order(self):
        self.attest()
        self.l.add(spec("slow",priority=5))
        self.l.add(spec("fast"))
        self.assertEqual(self.l.claim("gemini")["id"],"fast")
    def test_batch_caps_and_scope(self):
        self.attest(slots=2)
        self.l.seed([spec("a",["app/src"]),spec("b",["app/src/x.kt"]),spec("c"),spec("d")])
        # c and d have scopes under app/src so add truly independent candidates
        self.l.seed([spec("e",["docs/e.md"]),spec("f",["docs/f.md"])])
        rows=self.l.claim_many("gemini",10)
        self.assertEqual([r["id"] for r in rows],["a","e"])
        self.assertTrue(all(r["dispatch"]=="MANUAL_REQUIRED" for r in rows))
        self.assertEqual(self.l.report()["providers"]["gemini"]["quota"]["slots"],0)
        with self.assertRaises(ValueError):
            self.l.claim_many("gemini",10)
    def test_batch_fails_closed(self):
        self.l.add(spec("a"))
        with self.assertRaises(ValueError): self.l.claim_many("gemini",10)
        self.assertEqual(self.l.report()["counts"]["assigned"],0)
        self.attest("dot")
        self.l.seed([spec("b"),spec("c")])
        self.assertEqual(len(self.l.claim_many("dot",10)),1)
    def test_conflict_and_parallel(self):
        self.attest(); self.attest("qwen")
        self.l.add(spec("a",["app/src"])); self.l.add(spec("b",["app/src/Foo.kt"]))
        self.l.add(spec("c",["app/test.kt"]))
        self.assertEqual(self.l.claim("gemini")["id"],"a")
        self.assertEqual(self.l.claim("qwen")["id"],"c")
        self.assertIsNone(self.l.claim("qwen"))
    def test_dependency(self):
        self.attest()
        self.l.add(spec("a")); self.l.add(spec("b",depends=["a"]))
        self.l.claim("gemini")
        self.assertIsNone(self.l.claim("gemini"))
    def test_seed_atomic_and_idempotent(self):
        with self.assertRaises(ValueError):
            self.l.seed([spec("a"),spec("b",depends=["missing"])])
        self.assertEqual(self.l.report()["counts"]["queued"],0)
        self.l.seed([spec("a"),spec("b",depends=["a"])])
        self.l.seed([spec("a"),spec("b",depends=["a"])])
        self.assertEqual(self.l.report()["counts"]["queued"],2)
        with self.assertRaises(ValueError):
            self.l.seed([spec("c"),spec("a",priority=3)])
        self.assertEqual(self.l.report()["counts"]["queued"],2)
    def test_initial_queue(self):
        tasks = json.loads(Path(__file__).with_name("initial-queue.json").read_text())
        self.l.seed(tasks)
        self.assertEqual(self.l.report()["counts"]["queued"], 49)
        scopes = [f for task in tasks for f in task["files"]]
        self.assertEqual(len(set(scopes)), 49)
        self.assertTrue(all(f.startswith("research/reports/") for f in scopes))
    def test_reject_symlink_and_binary(self):
        repo, base, first, _ = self.prepare_repo()
        def git(*args):
            return subprocess.check_output(["git","-C",str(repo),*args],stderr=subprocess.DEVNULL,text=True).strip()
        git("checkout","--detach",first)
        (repo/"allowed").unlink()
        (repo/"allowed").symlink_to("/tmp/secret")
        git("add","allowed"); git("commit","-m","symlink")
        linked = git("rev-parse","HEAD")
        (repo/"allowed").unlink()
        (repo/"allowed").write_bytes(b"a\x00b")
        git("add","allowed"); git("commit","-m","binary")
        binary = git("rev-parse","HEAD")
        self.attest(); self.l.add(spec("a",["allowed"],base=base)); self.l.claim("gemini")
        for bad in (linked,binary):
            with self.assertRaises(ValueError):
                self.l.submit("a","gemini",bad,repo)
        self.assertEqual(self.l.report()["counts"]["assigned"],1)
    def test_unknown_dependency(self):
        with self.assertRaises(ValueError): self.l.add(spec("a",depends=["missing"]))
    def test_path_validation(self):
        for path in ("../secret","/tmp/x","a//b",".github/workflows/x.yml",".git/config","app/x.apk","app/.env"):
            self.assertFalse(path_ok(path),path)
        self.assertTrue(overlapping("app/src","app/src/test"))
        self.assertFalse(overlapping("app/src","app/src2"))
    def test_duplicate_scope(self):
        with self.assertRaises(ValueError): self.l.add(spec("a",["app/x","app/x"]))
    def test_reset_releases_lock_not_quota(self):
        self.attest(slots=2); self.l.add(spec("a"))
        self.l.claim("gemini"); self.l.reset("a","worker confirmed stopped")
        self.assertEqual(self.l.report()["providers"]["gemini"]["quota"]["slots"],1)
        self.assertEqual(self.l.claim("gemini")["id"],"a")
    def test_concurrent_claim(self):
        self.attest(); self.l.add(spec("a"))
        def claim():
            l=Ledger(self.path)
            try: return l.claim("gemini")
            finally: l.db.close()
        with concurrent.futures.ThreadPoolExecutor(4) as ex:
            results=list(ex.map(lambda _:claim(),range(4)))
        self.assertEqual(sum(r is not None for r in results),1)
    def prepare_repo(self):
        repo=Path(self.tmp.name)/"git"; repo.mkdir()
        def git(*args):
            return subprocess.check_output(["git","-C",str(repo),*args],stderr=subprocess.DEVNULL,text=True).strip()
        git("init"); git("config","user.email","test@example.invalid"); git("config","user.name","Test")
        (repo/"allowed").write_text("base"); git("add","."); git("commit","-m","base")
        base=git("rev-parse","HEAD")
        (repo/"allowed").write_text("new"); git("add","."); git("commit","-m","allowed")
        head=git("rev-parse","HEAD")
        (repo/"other").write_text("bad"); git("add","."); git("commit","-m","outside")
        return repo,base,head,git("rev-parse","HEAD")
    def test_scope_and_quality_flow(self):
        repo,base,head,bad=self.prepare_repo()
        self.attest(); self.l.add(spec("a",["allowed"],base=base)); self.l.claim("gemini")
        with self.assertRaises(ValueError): self.l.submit("a","gemini",bad,repo)
        with self.assertRaises(ValueError): self.l.submit("a","qwen",head,repo)
        self.l.submit("a","gemini",head,repo)
        with self.assertRaises(ValueError): self.l.review("a","gemini",head,"PASS","synthetic")
        with self.assertRaises(ValueError): self.l.review("a","qwen",bad,"PASS","synthetic")
        self.l.review("a","qwen",head,"PASS","synthetic")
        evidence={"head":head,"run":"https://github.com/turrope13/DALVETER/actions/runs/123","checks":{"tests":"PASS","security":"PASS","scope":"PASS","no_packaging":"PASS"}}
        def get(path):
            if "/jobs?" in path:
                return {"total_count":1,"jobs":[{"head_sha":head,"status":"completed","conclusion":"success"}]}
            return {"id":123,"repository":{"full_name":"turrope13/DALVETER"},"head_sha":head,"status":"completed","conclusion":"success"}
        evidence["checks"]["security"]="NOT_RUN"
        with self.assertRaises(ValueError): self.l.accept("a",evidence,get=get)
        evidence["checks"]["security"]="PASS"
        with self.assertRaises(ValueError): self.l.accept("a",evidence|{"head":bad},get=get)
        with self.assertRaises(ValueError): self.l.accept("a",evidence,get=lambda _:{"head_sha":head,"status":"in_progress","conclusion":None})
        self.l.accept("a",evidence,get=get)
        self.assertEqual(self.l.report()["counts"]["accepted"],1)
    def test_review_failure_holds_lock(self):
        repo,base,head,_=self.prepare_repo()
        self.attest(); self.attest("qwen")
        self.l.add(spec("a",["allowed"],base=base)); self.l.add(spec("b",["allowed"],base=base))
        self.l.claim("gemini"); self.l.submit("a","gemini",head,repo)
        self.l.review("a","qwen",head,"FAIL","synthetic")
        self.assertIsNone(self.l.claim("qwen"))
    def test_packet(self):
        self.l.add(spec("a"))
        packet=self.l.packet("a")
        self.assertEqual(packet["max_source_bytes"],24000)
        self.assertEqual(packet["task"]["base"],BASE)
    def test_checkpoint(self):
        self.l.add(spec("a"))
        target=Path(self.tmp.name)/"checkpoint"
        self.l.backup(target)
        other=Ledger(target)
        try: self.assertEqual(other.report()["counts"]["queued"],1)
        finally: other.db.close()
        with self.assertRaises(ValueError): self.l.backup(target)
    def test_report_no_secret_attestation(self):
        self.attest()
        self.assertNotIn("synthetic",json.dumps(self.l.report()))
    def test_agent_parallel_cap(self):
        self.attest("dot")
        self.l.add(spec("a")); self.l.add(spec("b")); self.l.claim("dot")
        with self.assertRaises(ValueError): self.l.claim("dot")

if __name__=="__main__":
    unittest.main()

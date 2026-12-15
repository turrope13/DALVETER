#!/usr/bin/env python3
"""Exercise a real Context Mode MCP server with synthetic data only."""
import json, os, pathlib, selectors, subprocess, sys, tempfile

def main():
    server = pathlib.Path(sys.argv[1]).resolve(strict=True)
    with tempfile.TemporaryDirectory() as tmp:
        home = pathlib.Path(tmp)
        work = home / "work"
        work.mkdir()
        fixture = ("# Synthetic field log\n\n" + "".join(
            f"Record {i:04d}: ordinary synthetic observation for offline testing.\n\n"
            for i in range(4000)) +
            "## Unique checkpoint\nDALVETER_PROBE_007 is the verified synthetic marker.\n")
        (work / "fixture.md").write_text(fixture, encoding="utf-8")
        env = {"PATH": os.environ["PATH"], "HOME": str(home), "XDG_CONFIG_HOME": str(home/"config"),
               "XDG_CACHE_HOME": str(home/"cache"), "XDG_DATA_HOME": str(home/"data"),
               "CLAUDE_PROJECT_DIR": str(work), "LANG": "C.UTF-8"}
        proc = subprocess.Popen(["node", str(server)], cwd=work, env=env, stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE, text=False, bufsize=0)
        seq = 0
        pending = b""
        sel = selectors.DefaultSelector()
        sel.register(proc.stdout, selectors.EVENT_READ)
        def send(data):
            proc.stdin.write(json.dumps(data).encode() + b"\n")
            proc.stdin.flush()
        def rpc(method, params):
            nonlocal seq, pending
            seq += 1
            send({"jsonrpc":"2.0","id":seq,"method":method,"params":params})
            import time
            deadline = time.monotonic() + 45
            while time.monotonic() < deadline:
                if b"\n" not in pending:
                    if not sel.select(max(0, deadline-time.monotonic())):
                        break
                    data = os.read(proc.stdout.fileno(), 65536)
                    if not data:
                        raise RuntimeError("MCP server closed")
                    pending += data
                    continue
                line,pending = pending.split(b"\n",1)
                if not line.strip():
                    continue
                msg = json.loads(line)
                if msg.get("id") == seq:
                    if "error" in msg:
                        raise RuntimeError("RPC error: "+str(msg["error"]))
                    return msg["result"]
            raise TimeoutError(method)
        def tool(name, args):
            r = rpc("tools/call", {"name":name,"arguments":args})
            if r.get("isError"):
                raise RuntimeError(name+": "+str(r))
            return "".join(c.get("text","") for c in r.get("content",[]))
        try:
            info = rpc("initialize", {"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"dalveter-probe","version":"1"}})
            send({"jsonrpc":"2.0","method":"notifications/initialized"})
            names = {t["name"] for t in rpc("tools/list",{})["tools"]}
            assert {"ctx_index","ctx_search","ctx_stats","ctx_execute"} <= names
            indexed = tool("ctx_index", {"path":"fixture.md"})
            found = tool("ctx_search", {"queries":["DALVETER_PROBE_007"]})
            assert "DALVETER_PROBE_007" in found and "verified synthetic marker" in found
            executed = tool("ctx_execute", {"language":"javascript","code":"console.log(17 * 23)","intent":"synthetic arithmetic"})
            assert "391" in executed
            stats = tool("ctx_stats", {})
            raw = len(fixture.encode())
            returned = len((indexed+found).encode())
            assert 0 < returned < raw
            print(json.dumps({"server":info.get("serverInfo"),"tools":len(names),"fixture_bytes":raw,
                "index_and_search_bytes":returned,"reduction_percent":round(100*(1-returned/raw),2),
                "search_marker":True,"sandbox_arithmetic":True,"stats_received":bool(stats)}))
        finally:
            sel.close()
            proc.terminate()
            try: proc.wait(timeout=5)
            except subprocess.TimeoutExpired: proc.kill(); proc.wait()
if __name__ == "__main__":
    main()

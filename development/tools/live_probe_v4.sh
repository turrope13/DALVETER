#!/bin/sh
set -eu
umask 077
[ "${PREFIX:-}" = /data/data/com.termux/files/usr ] || { echo RUN_IN_TERMUX; exit 2; }
BASE="/sdcard/Download/DALVETER_DEV_LAB/CONTEXT_LAB_011"
R="$BASE/live-$(date +%Y%m%d-%H%M%S)-$$.txt"
echo "Report: $R"
rc=0
proot-distro login --isolated dalveter-agent-lab -- /bin/sh -c '
set -eu
umask 077
LAB=/opt/dalveter-context-lab-011
OC=/opt/dalveter-opencode/node_modules/.bin/opencode
NODE="$LAB/node-v24.15.0-linux-arm64/bin/node"
PKG="$LAB/engine/node_modules/context-mode"
CM="$LAB/engine/node_modules/.bin/context-mode"
test -x "$NODE"; test -x "$CM"; test -f "$PKG/package.json"
export PATH="$LAB/node-v24.15.0-linux-arm64/bin:$LAB/engine/node_modules/.bin:/opt/dalveter-opencode/node_modules/.bin:$PATH"
unset OPENAI_API_KEY OPENCODE_API_KEY ANTHROPIC_API_KEY OPENROUTER_API_KEY GOOGLE_API_KEY GEMINI_API_KEY
unset OPENCODE_CONFIG OPENCODE_CONFIG_CONTENT
AUTH_HOME="$HOME"
AUTH_DATA="${XDG_DATA_HOME:-$AUTH_HOME/.local/share}"
W=$(mktemp -d /tmp/dv-context-live.XXXXXXXX)
cd "$W"
echo "NODE=$(node --version)"
echo "ENGINE=$("$CM" --version)"
S=$(find "$PKG" -type f -name server.mjs | head -n 1)
test -n "$S" || { echo SERVER_ENTRY_MISSING; exit 4; }
mkdir "$W/home" "$W/config" "$W/data" "$W/cache" "$W/state"
export HOME="$W/home" XDG_CONFIG_HOME="$W/config" XDG_DATA_HOME="$W/data" XDG_CACHE_HOME="$W/cache" XDG_STATE_HOME="$W/state"
echo "=== Local MCP test, no model ==="
cat > mcp-probe.mjs <<\NODEJS
import {spawn} from "node:child_process";
import {createInterface} from "node:readline";
const p=spawn(process.execPath,[process.argv[2],"--agent","opencode"],{stdio:["pipe","pipe","pipe"]});
let id=0;
const pending=new Map();
let errbytes=0;
p.stderr.on("data",b=>{errbytes+=b.length});
p.on("error",()=>{for(const f of pending.values())f.reject(new Error("spawn failed"));});
const rd=createInterface({input:p.stdout});
rd.on("line",line=>{let x;try{x=JSON.parse(line)}catch{return}const f=pending.get(x.id);if(f){pending.delete(x.id);if(x.error)f.reject(new Error("RPC error "+x.error.code));else f.resolve(x.result)}});
function rpc(method,params){return new Promise((resolve,reject)=>{const i=++id;const timer=setTimeout(()=>{pending.delete(i);reject(new Error("RPC timeout "+method))},20000);pending.set(i,{resolve:x=>{clearTimeout(timer);resolve(x)},reject:e=>{clearTimeout(timer);reject(e)}});p.stdin.write(JSON.stringify({jsonrpc:"2.0",id:i,method,params})+"\n")})}
function notify(method){p.stdin.write(JSON.stringify({jsonrpc:"2.0",method})+"\n")}
try{
 const init=await rpc("initialize",{protocolVersion:"2025-11-25",capabilities:{},clientInfo:{name:"dalveter-local-probe",version:"1.0.0"}});
 console.log("MCP_PROTOCOL="+init.protocolVersion);
 notify("notifications/initialized");
 const ls=await rpc("tools/list",{});
 const names=ls.tools.map(t=>t.name);
 console.log("TOOLS="+names.join(","));
 if(!names.includes("ctx_stats"))throw Error("ctx_stats missing");
 const stat=await rpc("tools/call",{name:"ctx_stats",arguments:{}});
 if(stat.isError)throw Error("ctx_stats reported error");
 console.log("LOCAL_CTX_STATS=PASS");
 // Verify index/search only for the known supported text schema; do not guess an unknown schema.
 const ix=ls.tools.find(t=>t.name==="ctx_index")?.inputSchema;
 const se=ls.tools.find(t=>t.name==="ctx_search")?.inputSchema;
 console.log("INDEX_SCHEMA="+JSON.stringify(ix??{}).slice(0,2000));
 console.log("SEARCH_SCHEMA="+JSON.stringify(se??{}).slice(0,2000));
 if(ix?.properties?.content?.type==="string"&&se?.properties?.queries?.type==="array"&&(ix.required??[]).every(k=>["content","source","label"].includes(k))&&(se.required??[]).every(k=>["queries"].includes(k))){
  const args={content:"DALVETER synthetic marker amberpine. Boundary regression expected 100; actual 101. No real project data."};
  if(ix.properties.source?.type==="string")args.source="dalveter-synthetic";
  if(ix.properties.label?.type==="string")args.label="dalveter-synthetic";
  const index=await rpc("tools/call",{name:"ctx_index",arguments:args});
  if(index.isError)throw Error("ctx_index failed");
  const found=await rpc("tools/call",{name:"ctx_search",arguments:{queries:["amberpine"]}});
  if(found.isError||!JSON.stringify(found).includes("amberpine"))throw Error("ctx_search failed");
  console.log("INDEX_SEARCH=PASS");
 }else console.log("INDEX_SEARCH=SKIPPED_SCHEMA_REVIEW");
 console.log("MCP_LOCAL=PASS");
}catch(e){console.log("MCP_LOCAL=FAIL "+e.message);process.exitCode=5}
finally{p.stdin.end();p.kill();rd.close();console.log("MCP_STDERR_BYTES="+errbytes)}
NODEJS
timeout 110 "$NODE" mcp-probe.mjs "$S" || { echo LOCAL_MCP_FAILED; exit 5; }
echo "=== Dedicated OpenCode configuration ==="
# Reuse the verified config profile. Existing authentication remains in its original private location.
export HOME="$AUTH_HOME" XDG_DATA_HOME="$AUTH_DATA"
export XDG_CONFIG_HOME="$LAB/config" XDG_CACHE_HOME="$LAB/cache" XDG_STATE_HOME="$LAB/state"
test -f "$XDG_CONFIG_HOME/opencode/opencode.json" || { echo PROFILE_MISSING; exit 6; }
timeout 60 "$CM" doctor --agents opencode || { echo PROFILE_DOCTOR_FAILED; exit 6; }
# The only permitted AI tool is the read-only Context Mode statistics tool.
cat > opencode.json <<\JSON
{"model":"openai/gpt-6-luna","permissions":[{"action":"*","resource":"*","effect":"deny"},{"action":"ctx_stats","resource":"*","effect":"allow"},{"action":"context-mode_ctx_stats","resource":"*","effect":"allow"},{"action":"context_mode_ctx_stats","resource":"*","effect":"allow"}]}
JSON
# Verify model is in the authenticated provider catalog before one invocation.
timeout 45 "$OC" models > models.txt
grep -Fxq openai/gpt-6-luna models.txt || { echo AUTH_MODEL_UNAVAILABLE; exit 7; }
echo "=== One synthetic AI session ==="
# The tool can require a second model step. No retries or alternate providers.
rr=0
timeout 150 "$OC" run --standalone --model openai/gpt-6-luna --format json "Call the Context Mode ctx_stats tool exactly once, then answer only DV_CONTEXT_LIVE_OK. Do not read, write or execute anything else. This is a synthetic empty project." > reply.jsonl 2> error.txt || rr=$?
echo "RUN_EXIT=$rr"
check=0
"$NODE" --input-type=module - reply.jsonl <<\NODEJS
import fs from "node:fs";
let seen=false,completed=false,answer="",errors=0,events=0;
for(const l of fs.readFileSync(process.argv[2],"utf8").split("\n")){
 let x;try{x=JSON.parse(l)}catch{continue}events++;
 const p=x.part??{},n=String(p.tool??p.name??x.tool??"");
 if(n.endsWith("ctx_stats")){seen=true;if(p.state?.status==="completed"||p.status==="completed"||x.type==="tool_result")completed=true;}
 if(x.type==="text")answer+=p.text??x.text??"";
 if(x.type==="error")errors++;
}
console.log("EVENTS="+events);
console.log("CTX_STATS_SEEN="+seen);
console.log("CTX_STATS_COMPLETED="+completed);
console.log("ANSWER_MARKER="+answer.includes("DV_CONTEXT_LIVE_OK"));
console.log("MODEL_ERROR_EVENTS="+errors);
if(!completed||errors)console.log("LIVE_EVENT_NOT_CONFIRMED");
NODEJS
check=0
if ! grep -q "ctx_stats" reply.jsonl; then check=8; fi
timeout 30 "$OC" stats --project . --json > stats.json 2>/dev/null || true
"$NODE" -e "try{const s=JSON.parse(require(\"fs\").readFileSync(\"stats.json\",\"utf8\"));for(const m of s.models??[])if(m.model?.id===\"gpt-6-luna\")console.log(\"USAGE=\"+JSON.stringify({steps:m.steps,tokens:m.tokens,cost:m.cost}));}catch{console.log(\"USAGE_UNAVAILABLE\")}"
echo "=== Post-run Doctor ==="
timeout 60 "$CM" doctor --agents opencode || true
echo "PRODUCTION_AUTH_NOT_COPIED=YES"
echo "PROFILE=$XDG_CONFIG_HOME"
echo "QUOTA_PERCENT=NOT_MEASURED"
echo "WORKSPACE=$W"
[ "$rr" = 0 ] && [ "$check" = 0 ] || exit 8
echo "LIVE_TOOL_TEST=REVIEW_REPORTED_COMPLETION"
' > "$R" 2>&1 || rc=$?
printf 'EXIT_CODE=%s\n' "$rc" >> "$R"
cat "$R"
exit "$rc"

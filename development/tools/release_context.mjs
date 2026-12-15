import fs from "node:fs";
import {spawn} from "node:child_process";
import {createInterface} from "node:readline";
const proc=spawn(process.execPath,[process.argv[2],"--agent","opencode"],{stdio:["pipe","pipe","pipe"]});
proc.stderr.resume();
const input=JSON.parse(fs.readFileSync("context-input.json","utf8"));
const pending=new Map();let id=0;
const rd=createInterface({input:proc.stdout});
rd.on("line",line=>{try{let x=JSON.parse(line),p=pending.get(x.id);if(p){pending.delete(x.id);clearTimeout(p.timer);x.error?p.reject(Error("RPC "+x.error.code)):p.resolve(x.result)}}catch{}});
function rpc(method,params){return new Promise((resolve,reject)=>{let i=++id;let timer=setTimeout(()=>{pending.delete(i);reject(Error("RPC timeout "+method))},30000);pending.set(i,{resolve,reject,timer});proc.stdin.write(JSON.stringify({jsonrpc:"2.0",id:i,method,params})+"\n")})}
try{
 await rpc("initialize",{protocolVersion:"2025-11-25",capabilities:{},clientInfo:{name:"dalveter-release",version:"1.0.0"}});
 proc.stdin.write(JSON.stringify({jsonrpc:"2.0",method:"notifications/initialized"})+"\n");
 const {tools}=await rpc("tools/list",{});
 const ix=tools.find(t=>t.name==="ctx_index")?.inputSchema;
 const se=tools.find(t=>t.name==="ctx_search")?.inputSchema;
 if(ix?.properties?.content?.type!=="string"||se?.properties?.queries?.type!=="array"||!(ix.required??[]).every(k=>["content","source","label"].includes(k))||!(se.required??[]).every(k=>k==="queries"))throw Error("unsupported Context Mode schema");
 const args={content:input.tag+"\n"+input.documents.map(d=>d.marker+"\nFILE "+d.path+"\n"+d.source).join("\n\n")};
 if(ix.properties.source?.type==="string")args.source=input.tag;
 if(ix.properties.label?.type==="string")args.label=input.tag;
 const ixr=await rpc("tools/call",{name:"ctx_index",arguments:args});
 if(ixr.isError)throw Error("index failed");
 const hit=await rpc("tools/call",{name:"ctx_search",arguments:{queries:[input.tag,...input.queries]}});
 if(hit.isError)throw Error("search failed");
 const serialized=JSON.stringify(hit);
 const selected=input.documents.filter(d=>serialized.includes(d.marker)||serialized.includes(d.path)).map(d=>d.path);
 if(!selected.length)throw Error("source retrieval not verified");
 fs.writeFileSync("retrieval.json",JSON.stringify({selected,queryCount:1+input.queries.length,indexBytes:Buffer.byteLength(args.content),retrievalBytes:Buffer.byteLength(serialized)}));
 console.log(JSON.stringify({selected,queryCount:1+input.queries.length,indexBytes:Buffer.byteLength(args.content),retrievalBytes:Buffer.byteLength(serialized)}));
}catch(e){console.error("CTX_RELEASE_FAIL "+e.message);process.exitCode=4}
finally{proc.stdin.end();proc.kill();rd.close()}

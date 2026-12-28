const http=require('node:http'),crypto=require('node:crypto')
process.env.DALVETER_R59_INDEX=require('path').join(__dirname,'index.json')
const {cards}=require('./lab.cjs')
const allowed=new Set(cards.slice(4).flatMap(c=>[c[1],'Обзор R59: '+c[1]]).concat(['Какое научное название у окуня?','Зачем слои одежды?','Как планировать маршрут?','Как наблюдать за животными?']))
const topic='https://ntfy.sh/dv59-3ca3572ab038ee2bb331ebbdc2d32a98da1ced84'
let origin='',ssh,last=0,miss=0,budget=100,attempt=0
setInterval(()=>budget=100,60000).unref()
const server=http.createServer({maxHeaderSize:8192,requestTimeout:7000,headersTimeout:5000,connectionsCheckingInterval:1000},async(req,res)=>{
 const send=(code,v={})=>{res.writeHead(code,{'Content-Type':'application/json','Cache-Control':'no-store','Connection':'close'});res.end(JSON.stringify(v))}
 if(!origin||--budget<0)return send(429)
 if(req.method==='GET'&&/^\/v1\/probe\/[a-f0-9]{32}$/.test(req.url))return send(200,{proof:sign(origin+'|'+req.url)})
 if(req.method!=='POST'||req.url!='/v1/ask')return send(404)
 const h=req.headers
 if(!h.authorization?.startsWith('Dalveter ')||h.origin||h.cookie)return send(401)
 if(h['transfer-encoding']||!(Number(h['content-length'])<=4096)||!/^application\/json/i.test(h['content-type']||''))return send(400)
 try{
 const parts=[];for await(const p of req)parts.push(p)
 const body=Buffer.concat(parts),b=JSON.parse(body)
 if(!allowed.has(b.question)||Object.keys(b).length!==1)return send(400)
 const r=await fetch('http://127.0.0.1:11451/v1/ask',{method:'POST',redirect:'error',headers:{Authorization:h.authorization,'Content-Type':'application/json'},body,signal:AbortSignal.timeout(28000)})
 const v=await r.json()
 if(!r.ok)return send(r.status)
 send(200,{ref:v.ref,confirmed:v.confirmed===true,proof:sign(h.authorization+'|'+v.ref+'|'+(v.confirmed===true))})
 }catch{send(503)}
})
server.maxConnections=16
const fs=require('fs'),{spawn,spawnSync}=require('child_process'),path=require('path')
const exe=n=>path.join(process.env.SystemRoot,'System32','OpenSSH',n+'.exe')
const fail=()=>process.exit(1)
const scan=spawnSync(exe('ssh-keyscan'),['-T','8','-t','ed25519','localhost.run'],{encoding:'utf8',timeout:18000})
if(!scan.stdout)fail('host key unavailable '+(scan.error?.code||''))
const line=scan.stdout.split(/\r?\n/).find(l=>l.includes(' ssh-ed25519 '))
if(!line||crypto.createHash('sha256').update(Buffer.from(line.split(' ')[2],'base64')).digest('base64').replace(/=/g,'')!=='pG6qrBxubYfWa1Zadu/V0NUgjEDiBds/7e2xzte/QNM')fail('key mismatch')
fs.writeFileSync('hosts',line+'\n')
fs.writeFileSync('empty','')

const key=crypto.createPrivateKey(fs.readFileSync('route.pem'))
const sign=s=>crypto.sign('sha256',Buffer.from(s),key).toString('base64')
const pub=crypto.createPublicKey(key)
let checking=false
async function tick(){
 if(!origin||checking)return
 checking=true
 const url=origin,path='/v1/probe/'+crypto.randomBytes(16).toString('hex')
 try{
 const r=await fetch(url+path,{redirect:'error',signal:AbortSignal.timeout(8000)})
 const {proof}=await r.json()
 if(url!==origin||!crypto.verify('sha256',Buffer.from(url+'|'+path),pub,Buffer.from(proof,'base64')))throw Error()
 miss=0;attempt=0
 if(Date.now()-last>600000){
 const payload=url+'|'+(Math.floor(Date.now()/1000)+1200)
 const p=await fetch(topic,{method:'POST',body:payload+'|'+sign(payload),redirect:'error',signal:AbortSignal.timeout(8000)})
 if(p.ok&&url===origin){last=Date.now();fs.writeFileSync('route-status.json',JSON.stringify({url,last}))}
 }
 }catch{if(++miss>=3)ssh?.kill()}finally{checking=false}
}
function connect(){
 ssh=spawn(exe('ssh'),['-F','empty','-T','-o','IdentityFile=none','-o','IdentityAgent=none','-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','UserKnownHostsFile=hosts','-o','HostKeyAlgorithms=ssh-ed25519','-o','ExitOnForwardFailure=yes','-o','ServerAliveInterval=15','-o','ServerAliveCountMax=2','-o','ConnectTimeout=12','-R','80:127.0.0.1:11463','nokey@localhost.run'],{windowsHide:true})

 const watchdog=setTimeout(()=>{if(!origin)ssh.kill()},30000)
 ssh.once('exit',()=>{clearTimeout(watchdog);origin='';last=0;miss=0;setTimeout(connect,Math.min(120000,5000*2**Math.min(attempt++,5)))})
 for(const s of [ssh.stdout,ssh.stderr])s.on('data',b=>{
 const m=b.toString().match(/https:\/\/[a-z0-9-]+\.app\.lhr\.life\b/i)
 if(m&&origin!==m[0]){origin=m[0];last=0;setTimeout(tick,2000)}
 })
}
process.on('exit',()=>ssh?.kill())
server.listen(11463,'127.0.0.1',connect)
setInterval(tick,60000)

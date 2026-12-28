const http=require('node:http'),key=require('./device.cjs')(),crypto=require('node:crypto')
const code=crypto.randomInt(100000,1000000)
let cached,active=false
const server=http.createServer({maxHeaderSize:4096,requestTimeout:6000,headersTimeout:4000},async(req,res)=>{
 res.setHeader('Cache-Control','no-store')
 res.setHeader('Content-Type','text/plain; charset=utf-8')
 res.setHeader('X-Content-Type-Options','nosniff')
 if(req.method!=='GET'||!['/check','/mobile'].includes(req.url)){res.writeHead(404);return res.end()}
 if(req.url==="/mobile")fs.writeFileSync("arrival",Date.now().toString())
 if(cached)return res.end(cached)
 if(active){res.writeHead(429);return res.end()}
 active=true
 try{
 const body=JSON.stringify({question:'Лещ'})
 const r=await fetch('http://127.0.0.1:11451/v1/ask',{method:'POST',headers:{Authorization:key.sign(body),'Content-Type':'application/json'},body,signal:AbortSignal.timeout(30000)})
 const b=await r.json()
 if(!r.ok||!b.confirmed||b.ref!=='fish-bream')throw Error()
 cached='DALVETER · Qwen\n'+b.answer+'\nКонтрольный код '+code
 fs.writeFileSync('code',String(code))
 res.end(cached)
 }catch{res.writeHead(503);res.end('offline')}finally{active=false}
})
server.maxConnections=8
const fs=require('fs'),{spawn,spawnSync}=require('child_process'),path=require('path')
const exe=n=>path.join(process.env.SystemRoot,'System32','OpenSSH',n+'.exe')
const fail=s=>{fs.writeFileSync('failure',s);process.exit(1)}
const scan=spawnSync(exe('ssh-keyscan'),['-T','8','-t','ed25519','localhost.run'],{encoding:'utf8',timeout:18000})
if(!scan.stdout)fail('host key unavailable '+(scan.error?.code||''))
const line=scan.stdout.split(/\r?\n/).find(l=>l.includes(' ssh-ed25519 '))
if(!line||crypto.createHash('sha256').update(Buffer.from(line.split(' ')[2],'base64')).digest('base64').replace(/=/g,'')!=='pG6qrBxubYfWa1Zadu/V0NUgjEDiBds/7e2xzte/QNM')fail('key mismatch')
fs.writeFileSync('hosts',line+'\n')
fs.writeFileSync('empty','')
server.listen(11461,'127.0.0.1',()=>{
 const ssh=spawn(exe('ssh'),['-F','empty','-T','-o','IdentityFile=none','-o','IdentityAgent=none','-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','UserKnownHostsFile=hosts','-o','HostKeyAlgorithms=ssh-ed25519','-o','ExitOnForwardFailure=yes','-o','ServerAliveInterval=30','-R','80:127.0.0.1:11461','nokey@localhost.run'],{windowsHide:true})
 process.on('exit',()=>ssh.kill())
 ssh.once('exit',()=>fail('ssh closed'))
 for(const stream of [ssh.stdout,ssh.stderr])stream.on('data',b=>{
 const m=b.toString().replace(/\x1b\[[0-9;]*m/g,'').match(/https:\/\/(?!admin\.|www\.|plan\.)[a-z0-9-]+\.(?:app\.lhr\.life|lhr\.life|localhost\.run|lhr\.rocks|lhr\.domains|lhr\.link)(?![a-z.])/i)
 if(m)fs.writeFileSync('url',m[0])
 })
})
setTimeout(()=>process.exit(),1800000)
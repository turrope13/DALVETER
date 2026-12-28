const http=require('node:http'),key=require('./device.cjs')(),crypto=require('node:crypto')
const code=crypto.randomInt(100000,1000000)
let cached,active=false
const server=http.createServer({maxHeaderSize:4096,requestTimeout:6000,headersTimeout:4000},async(req,res)=>{
 res.setHeader('Cache-Control','no-store')
 res.setHeader('Content-Type','text/plain; charset=utf-8')
 res.setHeader('X-Content-Type-Options','nosniff')
 if(req.method!=='GET'||req.url!=='/check'){res.writeHead(404);return res.end()}
 if(cached)return res.end(cached)
 if(active){res.writeHead(429);return res.end()}
 active=true
 try{
 const body=JSON.stringify({question:'Лещ'})
 const r=await fetch('http://127.0.0.1:11451/v1/ask',{method:'POST',headers:{Authorization:key.sign(body),'Content-Type':'application/json'},body,signal:AbortSignal.timeout(30000)})
 const b=await r.json()
 if(!r.ok||!b.confirmed||b.ref!=='fish-bream')throw Error()
 cached='DALVETER · Qwen\n'+b.answer+'\nКонтрольный код '+code
 console.log('verified code',code)
 res.end(cached)
 }catch{res.writeHead(503);res.end('offline')}finally{active=false}
})
server.maxConnections=8
server.listen(11457,'127.0.0.1')
setTimeout(()=>process.exit(),720000)
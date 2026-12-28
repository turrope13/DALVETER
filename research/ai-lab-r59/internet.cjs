const assert=require('node:assert/strict'),{gateway,lookup,cards}=require('./lab.cjs'),device=require('./device.cjs')
const key=device(),guest=gateway([],undefined,27000,true)
// External access restricted to one throwaway test device even during guest tests.
const app=require('node:http').createServer({maxHeaderSize:4096},(req,res)=>{
 if(!req.headers.authorization?.startsWith('Dalveter '+key.id+'.')){res.writeHead(401);res.end();return}
 guest.emit('request',req,res)
})
app.maxConnections=16
const url='https://nimble-hedgehog-2471.a.tuna.free/v1/ask'
async function test(){
 let first
 async function post(q,auth){
 const body=JSON.stringify({question:q})
 const headers={'Content-Type':'application/json',Authorization:auth||key.sign(body)}
 first??=headers.Authorization
 const r=await fetch(url,{method:'POST',headers,body,redirect:'error',signal:AbortSignal.timeout(34000)})
 return [r.status,r.headers.get('content-type')?.includes('application/json')?await r.json():{}]
 }
 const qs=['Лещ','Серый журавль','Рысь','Как планировать маршрут?']
 for(const q of qs){
 const [status,b]=await post(q)
 console.log('result',status,b.ref,b.confirmed)
 assert.equal(status,200);assert.equal(b.ref,cards[lookup(q)][0]);assert(b.answer.includes('https://'))
 }
 assert.equal((await post(qs[0],first))[0],401)
 assert.equal((await post('Лещ','bad'))[0],401)
 assert.equal((await post('Лещ'))[0],429)
 console.log('HTTPS signatures + replay + quota PASS')
}
app.listen(11457,'127.0.0.1',()=>setTimeout(()=>test().catch(e=>{console.log('test failed',e.name,e.cause?.code);process.exitCode=1}).finally(()=>app.close()),11000))
setTimeout(()=>process.exit(2),105000).unref()
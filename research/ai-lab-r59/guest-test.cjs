const assert=require('node:assert/strict'),device=require('./device.cjs'),{gateway,lookup}=require('./lab.cjs')
async function run(){
 const admin=device(),guest=device(),q='Зачем слои одежды?',body=JSON.stringify({question:q})
 let calls=0
 const app=gateway([admin.id],async question=>{calls++;return [lookup(question)]},500,true)
 await new Promise(resolve=>app.listen(0,'127.0.0.1',resolve))
 async function ask(key,auth=key.sign(body)){
   const r=await fetch('http://127.0.0.1:'+app.address().port+'/v1/ask',{method:'POST',headers:{Authorization:auth,'Content-Type':'application/json'},body})
   if(r.ok)assert.equal((await r.json()).confirmed,true)
   return r.status
 }
 try{
   const first=guest.sign(body)
   assert.equal(await ask(guest,guest.sign('{}')),401)
   assert.equal(await ask(guest,first),200)
   assert.equal(await ask(guest,first),401)
   for(let i=0;i<3;i++)assert.equal(await ask(guest),200)
   assert.equal(await ask(guest),429)
   for(let i=0;i<16;i++)assert.equal(await ask(device()),200)
   assert.equal(await ask(device()),429)
   assert.equal(await ask(admin),200)
   assert.equal(calls,21)
   console.log('Guest access, replay, body integrity, device and shared quota, admin PASS')
 }finally{app.close()}
}
run().catch(e=>{console.error(e.name,e.message);process.exitCode=1})
const {spawn}=require('node:child_process'),{once}=require('node:events')
const fs=require('node:fs'),path=require('node:path'),os=require('node:os')
const assert=require('node:assert/strict'),device=require('./device.cjs')
const delay=require('node:timers/promises').setTimeout
async function run(){
 const probe=require('node:net').createServer()
 probe.listen(11451,'127.0.0.1')
 await once(probe,'listening')
 await new Promise(resolve=>probe.close(resolve))
 const dir=fs.mkdtempSync(path.join(os.tmpdir(),'r59-service-'))
 const key=device(),body=JSON.stringify({question:'Лещ'}),signature=key.sign(body)
 const url='http://127.0.0.1:11451/v1/ask'
 async function start(action){
   const child=spawn(process.execPath,[path.join(__dirname,'lab.cjs')],{
     env:{...process.env,DALVETER_REPLAY_DB:path.join(dir,'requests.sqlite'),DALVETER_GUESTS:'0',DALVETER_DEVICES:key.id},stdio:'ignore'})
   const exit=once(child,'exit')
   try{
     for(let i=0;i<60;i++){
       await delay(100)
       assert.equal(child.exitCode,null)
       try{
         const r=await fetch(url,{method:'POST',redirect:'error',signal:AbortSignal.timeout(1000)})
         await r.text()
         if(r.status===401){await action();return}
       }catch(e){if(e.cause?.code!=='ECONNREFUSED')throw e}
     }
     throw Error('start timeout')
   }finally{if(child.exitCode===null)child.kill();await exit}
 }
 async function ask(auth,status){
   const r=await fetch(url,{method:'POST',redirect:'error',signal:AbortSignal.timeout(32000),headers:{Authorization:auth,'Content-Type':'application/json'},body})
   assert.equal(r.status,status)
   const result=await r.json()
   if(status===200){assert.equal(result.ref,'fish-bream');assert.equal(result.confirmed,true)}
   console.log('verified',status)
 }
 try{
   await start(async()=>{await ask(device().sign(body),401);await ask(signature,200)})
   await start(async()=>{await ask(signature,401);await ask(key.sign(body),200)})
   console.log('PASS isolated gateway process restart')
 }finally{fs.rmSync(dir,{recursive:true,force:true})}
}
run().catch(e=>{console.log('FAIL',e.name,e.actual,e.expected);process.exitCode=1})
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path')
const {gateway,lookup}=require('./lab.cjs'),device=require('./device.cjs'),store=require('./replay.cjs')
async function run(){
 const dir=fs.mkdtempSync(path.join(require('node:os').tmpdir(),'r59-'))
 const file=path.join(dir,'test.sqlite'),key=device()
 const q='Лещ',body=JSON.stringify({question:q}),sig=key.sign(body)
 async function request(auth,ledger=store(file)){
   const app=gateway([key.id],async q=>[lookup(q)],1000,false,ledger)
   await new Promise(resolve=>app.listen(0,'127.0.0.1',resolve))
   try{
     const r=await fetch('http://127.0.0.1:'+app.address().port+'/v1/ask',{method:'POST',headers:{Authorization:auth,'Content-Type':'application/json'},body})
     await r.text()
     return r.status
   }finally{await new Promise(resolve=>app.close(resolve))}
 }
 try{
   assert.equal(await request(sig),200)
   assert.equal(await request(sig),401)
   assert.equal(await request(key.sign(body)),200)
   assert.equal(await request(key.sign(body),{claim(){throw Error()},close(){}}),503)
   const bytes=fs.readFileSync(file)
   for(const v of [q,key.id,sig])assert(!bytes.includes(Buffer.from(v)))
   const db=store(file)
   assert.equal(db.claim('test',10,1),200)
   assert.equal(db.claim('test',10,10),401)
   assert.equal(db.claim('test',20,11),200)
   db.close()
   console.log('PASS restart, fresh request, storage failure, privacy and expiry')
 }finally{fs.rmSync(dir,{recursive:true,force:true})}
}
run().catch(e=>{console.error(e.name);process.exitCode=1})
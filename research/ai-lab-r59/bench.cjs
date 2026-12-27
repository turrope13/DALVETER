const {gateway,select}=require('./lab.cjs'),crypto=require('crypto'),assert=require('assert/strict')
const keys=Array.from({length:5},()=>crypto.randomBytes(32).toString('hex'))
const qs=['Какое научное название у окуня?','Зачем слои одежды?','Как планировать маршрут?','Как наблюдать за животными?']
async function run(){
let app
async function start(p,ms){app=gateway(keys,p,ms);await new Promise(r=>app.listen(0,'127.0.0.1',r))}
async function ask(i,q=qs[0],key=keys[i]){
 const t=Date.now(),r=await fetch('http://127.0.0.1:'+app.address().port+'/v1/ask',{method:'POST',headers:{Authorization:'Bearer '+key,'Content-Type':'application/json'},body:JSON.stringify({question:q})})
 const b=await r.json();assert(!JSON.stringify(b).includes(key))
 return [r.status,Date.now()-t,b.ref||'-']
}
await start(()=>new Promise(()=>{}),50)
for(const [q,k,status] of [['x','bad',401],['x'.repeat(5000),keys[0],413],['x'.repeat(501),keys[0],400],['Можно ли есть гриб?',keys[0],200],[qs[0],keys[0],503],['x',keys[0],200],['x',keys[0],200],['x',keys[0],429]])assert.equal((await ask(0,q,k))[0],status)
app.close();console.log('controls PASS')
if(!process.argv.includes('--live'))return
for(let n of [1,2,5]){
 await start(select)
 const result=await Promise.all(keys.slice(0,n).map((_,i)=>ask(i)))
 const mem=(await (await fetch('http://127.0.0.1:11449/api/ps')).json()).models[0]
 console.log(JSON.stringify({n,result,modelMiB:Math.round(mem.size/1048576),nodeMiB:Math.round(process.memoryUsage().rss/1048576)}))
 app.close()
}
for(let i=0;i<4;i++){const [j,t,d]=await select(qs[i]);console.log('topic',i,j,'tok/s',Math.round(t*1e9/d))}
}
run().catch(e=>{console.log('failed',e.name);process.exit(1)})
const {gateway,select}=require('./lab.cjs'),crypto=require('crypto'),assert=require('assert/strict')
const device=require('./device.cjs'),keys=Array.from({length:5},device)
const qs=['Какое научное название у окуня?','Зачем слои одежды?','Как планировать маршрут?','Как наблюдать за животными?']
async function run(){
let app
async function start(p,ms){app=gateway(keys.map(k=>k.id),p,ms);await new Promise(r=>app.listen(0,'127.0.0.1',r))}
async function ask(i,q=qs[0],key=keys[i],auth){
 const t=Date.now(),r=await fetch('http://127.0.0.1:'+app.address().port+'/v1/ask',{method:'POST',headers:{Authorization:auth||(key.sign?key.sign(JSON.stringify({question:q})):'bad'),'Content-Type':'application/json'},body:JSON.stringify({question:q})})
 const b=await r.json();assert(!JSON.stringify(b).includes(key.id||"bad"))
 return [r.status,Date.now()-t,b.ref||'-',b.confirmed===true]
}
await start(async()=>[0])
const body=JSON.stringify({question:qs[0]}),signed=keys[0].sign(body)
for(const [q,a,status] of [[qs[1],signed,401],[qs[0],device().sign(body),401],[qs[0],keys[0].sign(body,1e9),401],[qs[0],signed,200],[qs[0],signed,401]])assert.equal((await ask(0,q,keys[0],a))[0],status)
app.close();console.log('device PASS')
await start(()=>new Promise(()=>{}),50)
for(const [q,k,status] of [['x','bad',401],['x'.repeat(5000),keys[0],413],['x'.repeat(501),keys[0],400],['Можно ли есть гриб?',keys[0],200],[qs[0],keys[0],503],['x',keys[0],200],['x',keys[0],200],['x',keys[0],429]])assert.equal((await ask(0,q,k))[0],status)
app.close();console.log('controls PASS')
let concurrent=0,peak=0
await start(async q=>{peak=Math.max(peak,++concurrent);await new Promise(r=>setTimeout(r,60));concurrent--;return [0]})
const six=await Promise.all([0,1,2,3,4,0].map(i=>ask(i)))
assert.equal(peak,1);assert.equal(six.filter(a=>a[0]===429).length,1)
assert.equal(six.filter(a=>a[0]===200).length,5)
app.close();console.log('queue PASS')
if(!process.argv.includes('--live'))return
for(let n of [1,2,5]){
 await start(select)
 const result=await Promise.all(keys.slice(0,n).map((_,i)=>ask(i,qs[i]||'Как наблюдать за дикими животными?')))
 const mem=(await (await fetch('http://127.0.0.1:11449/api/ps')).json()).models[0]
 console.log(JSON.stringify({n,result,modelMiB:Math.round(mem.size/1048576),nodeMiB:Math.round(process.memoryUsage().rss/1048576)}))
 const expected=['fish-perch-eu','gear-layering','guide-first-outing','guide-leave-no-trace','guide-leave-no-trace']
 result.forEach(([status,,ref],i)=>{assert.equal(status,200);assert.equal(ref,expected[i])})
 app.close()
}
for(const q of ['Цена билета?','Как приготовить суп?'])console.log('other',(await select(q))[0]);for(let i=0;i<4;i++){const [j,t,d]=await select(qs[i]);console.log('topic',i,j,'tok/s',Math.round(t*1e9/d))}
}
run().catch(e=>{console.log('failed',e.name);process.exit(1)})
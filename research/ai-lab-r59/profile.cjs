const {select,lookup,cards}=require('./lab.cjs')
async function run(){
 const pool=cards.slice(4).filter(c=>c[4])
 const times=[]
 let ok=0
 for(let i=0;i<13;i++){
   const q=pool[i*61][1],start=Date.now()
   const [id]=await select(q)
   if(i){times.push(Date.now()-start);if(id===lookup(q))ok++}
 }
 const info=await (await fetch('http://127.0.0.1:11449/api/ps')).json()
 const m=info.models.find(x=>x.name==='qwen2.5:1.5b')
 times.sort((a,b)=>a-b)
 console.log(JSON.stringify({profile:process.argv[2],matches:ok,total:12,medianMs:(times[5]+times[6])/2,maxMs:times[11],vramMiB:Math.round(m.size_vram/1048576),modelMiB:Math.round(m.size/1048576)}))
}
run().catch(e=>{console.log('profile failed',e.name);process.exitCode=1})
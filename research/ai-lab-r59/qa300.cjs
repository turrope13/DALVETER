const {select,cards,lookup}=require('./lab.cjs')
const assert=require('node:assert/strict')
async function run(){
 const pool=cards.slice(4).filter(c=>c[4])
 const delays=[],failed=[]
 let errors=0
 for(let i=0;i<300;i++){
   const row=pool[Math.floor(i*pool.length/300)]
   const q=['Расскажи про ','Научное название ','Покажи '][i%3]+row[1]+'?'
   assert.equal(cards[lookup(q)]?.[0],row[0])
   const start=Date.now()
   try{
     const [j]=await select(q)
     if(j===-1) failed.push(row[0])
     else assert.equal(cards[j][0],row[0])
   }catch(e){if(e.code==='ERR_ASSERTION'||++errors>4)throw e}
   delays.push(Date.now()-start)
   if(i%50===49)console.log('progress',i+1,failed.length,errors)
 }
 delays.sort((a,b)=>a-b)
 console.log(JSON.stringify({tested:300,exact:300-failed.length-errors,abstain:failed.length,errors,p50:delays[149],p95:delays[284],max:delays[299],sample:failed.slice(0,8)}))
}
run().catch(e=>{console.log(e.name);process.exitCode=1})
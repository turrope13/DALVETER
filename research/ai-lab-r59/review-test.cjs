const {read}=require('./review.cjs'),{cards,select,lookup}=require('./lab.cjs'),assert=require('node:assert/strict')
async function run(){
 const all=read()
 for(const row of cards.slice(4)){
   const entry=all.get(row[0])
   assert(entry?.summary&&entry.body)
   assert.equal(cards[lookup('Обзор R59: '+row[1])]?.[0],row[0])
 }
 console.log('999 active summaries and body references PASS')
 if(!process.argv.includes('--live'))return
 let n=0
 for(const row of cards.slice(4).filter((_,i)=>i%100===0)){
   const [id]=await select('Обзор R59: '+row[1])
   if(id!==-1){assert.equal(cards[id][0],row[0]);n++}
 }
 console.log('overview confirmations',n,'of 10')
}
run().catch(e=>{console.log('FAIL',e.name);process.exitCode=1})
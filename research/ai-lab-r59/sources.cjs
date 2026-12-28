const {lookup, gateway}=require('./lab.cjs')
const assert=require('node:assert/strict')
const questions=['Научное название окуня','Слои одежды','План маршрута','Наблюдение за животными']
const key=require('./device.cjs')()
const server=gateway([key.id],async q=>[lookup(q)])
server.listen(0,'127.0.0.1',async()=>{
 try {
 for(const [i,question] of questions.entries()){
 const response=await fetch('http://127.0.0.1:'+server.address().port+'/v1/ask',{method:'POST',headers:{'Content-Type':'application/json',Authorization:key.sign(JSON.stringify({question}))},body:JSON.stringify({question})})
 const {answer,ref}=await response.json()
 assert.equal(ref,['fish-perch-eu','gear-layering','guide-first-outing','guide-leave-no-trace'][i])
 assert(answer.includes('https://'))
 }
 for(const q of ['Где клюёт окунь?', 'Гриб съедобен?', 'План маршрута и слои одежды',''])assert.equal(lookup(q),-1)
 console.log('4 citations and 4 abstentions passed with stub')
 }finally{server.close()}
})
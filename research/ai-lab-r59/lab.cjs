const http=require('node:http'),crypto=require('node:crypto')
const cards=[["fish-perch-eu","Окунь речной","Perca fluviatilis","https://www.gbif.org/taxon/6V3PB"],["gear-layering","Одежда слоями для переменчивой погоды","Базовый слой отводит влагу, утепляющий удерживает тепло, наружный защищает от ветра и осадков.","https://www.rei.com/learn/expert-advice/layering-basics.html?related-style-id=203404"],["guide-first-outing","Первый выход: маршрут и план возврата","Оцени условия заранее, учти время возврата и держи группу вместе.","https://home.nps.gov/articles/hiking-safety.htm"],["guide-leave-no-trace","Бережное наблюдение за природой","Наблюдай через оптику, не приманивай животных кормом.","https://home.nps.gov/articles/000/wildlifewatching.htm"]]
const catalog=require('./catalog.cjs')
const findArticle=catalog.attach(cards,catalog.load())
const no='Недостаточно проверенных данных R59.'
function lookup(q){
 const article=findArticle(q.replace(/^Обзор R59: /,""))
 if(article>=0)return article
 const text=q.trim().toLowerCase().replace(/ё/g,'е').replace(/\s+/g,' ').replace(/[?.!]+$/,'')
 return [/^(?:(?:какое )?(?:латинское|научное) название (?:у )?(?:речного )?окуня|окунь(?: речной)? (?:по латыни|на латыни))$/u,/^(?:(?:зачем |зачем нужны |какие бывают |как подобрать )?слои одежды|одежда слоями|как одеваться слоями)$/u,/^(?:(?:как (?:планировать|спланировать|составить план) маршрута?|план маршрута|первый поход|как подготовиться к первому походу))$/u,/^(?:(?:как (?:правильно |безопасно )?наблюдать|наблюдение) за (?:дикими )?животными)$/u].findIndex(r=>r.test(text))
}
async function select(q,signal){
 const index=lookup(q)
 if(index<0)return [-1,0,0]
 const card=cards[index]
 if(q.startsWith("Обзор R59: "))return [await require("./review.cjs").review(card,signal)?index:-1,0,0]
 const prompt=index<4?q:card[4]?'Какое научное название у вида «'+card[1]+'»?':'Есть ли в справочнике статья «'+card[1]+'»?'
 const r=await fetch('http://127.0.0.1:11449/api/chat',{method:'POST',redirect:'error',headers:{'Content-Type':'application/json'},signal:signal||AbortSignal.timeout(25000),body:JSON.stringify({model:'qwen2.5:1.5b',stream:false,messages:[{role:'system',content:card[4]?'Copy the scientific name exactly as written after «Научное название:» and before the period. Return only the Latin name. Preserve spelling and case.':'Есть ли в справке полезная информация по теме вопроса? Ответь только ДА или НЕТ. Если данных нет, ответь НЕТ.'},{role:'user',content:card[4]?card[1]+'\n'+card[2]:'Вопрос: '+JSON.stringify(prompt)+'\nСправка: '+card.slice(1,3).join('. ')}],options:{temperature:0,num_gpu:0,num_thread:2,num_ctx:1024,num_predict:32}})})
 if(!r.ok)throw Error()
 const b=await r.json()
 if(!b.done)throw Error()
 const match=card[4]?b.message.content.trim()===card[4]:/^да[.!]?$/i.test(b.message.content.trim())
 return [match?index:-1,b.eval_count,b.eval_duration]
}
function cachedTaxonomy(pick){
 // Only fixed R59 taxonomy prompts are independent of wording. No user text retained.
 const confirmed=new Set()
 return async (question,signal)=>{
   const i=lookup(question)
   if(question.startsWith("Обзор R59: ")||i<4||!cards[i][4])return pick(question,signal)
   if(confirmed.has(i))return [i,0,0]
   const result=await pick(question,signal)
   if(result[0]===i&&!signal?.aborted)confirmed.add(i)
   return result
 }
}
function gateway(keys,pick=cachedTaxonomy(select),ms=27000,guests=false,replay=null){
 // Guest signatures prove key possession only. No account or app attestation.
 let reset=0,attempts=0,accepted=0
 function verifyKey(id){
   if(id.length!==124)return null
   try{
     const key=crypto.createPublicKey({key:Buffer.from(id,'base64'),type:'spki',format:'der'})
     return key.asymmetricKeyType==='ec'&&key.asymmetricKeyDetails.namedCurve==='prime256v1'&&key.export({type:'spki',format:'der'}).toString('base64')===id?key:null
   }catch{return null}
 }
 const allowed=new Map(),seen=new Map()
 for(const id of keys){
   const key=crypto.createPublicKey({key:Buffer.from(id,'base64'),type:'spki',format:'der'})
   if(key.asymmetricKeyType!=='ec'||key.asymmetricKeyDetails.namedCurve!=='prime256v1'||key.export({type:'spki',format:'der'}).toString('base64')!==id)throw Error('Invalid public key')
   allowed.set(id,key)
 }
 if(!guests&&!allowed.size)throw Error('No approved devices')
 let counts=new Map(),until=0,active=false
 const queue=[]
 function pump(){
   if(active||!queue.length)return
   const job=queue.shift()
   active=true
   job.started=true
   Promise.resolve().then(()=>pick(job.q,job.ctrl.signal))
     .then(([j])=>job.finish(j),()=>job.finish(-1))
     .finally(()=>{active=false;pump()})
 }
 const app=http.createServer({maxHeaderSize:4096,requestTimeout:8000,headersTimeout:5000,connectionsCheckingInterval:1000},async(req,res)=>{
 const send=(code,body={})=>{res.writeHead(code,{'Content-Type':'application/json','Cache-Control':'no-store','Connection':'close'});res.end(JSON.stringify(body))}
 if(req.method!=='POST'||req.url!='/v1/ask')return send(404)
 const h=req.headers
 const auth=/^Dalveter ([A-Za-z0-9+/=]+)\.(\d{10})\.([a-f0-9]{32})\.([A-Za-z0-9+/=]+)$/.exec(h.authorization||'')
 if(!auth)return send(401)
 const guest=!allowed.has(auth[1])
 if(guest&&!guests)return send(401)
 if(Date.now()>=reset){reset=Date.now()+60000;attempts=accepted=0}
 if(guest&&++attempts>120)return send(429)
 const verifier=guest?verifyKey(auth[1]):allowed.get(auth[1])
 if(!verifier)return send(401)
 const [,id,time,nonce,sig]=auth
 if(h.origin||h.cookie||h['transfer-encoding']||!/^application\/json(; charset=utf-8)?$/i.test(h['content-type']||''))return send(400)
 if(!(Number(h['content-length'])<=4096))return send(413)
 let q
 try{const chunks=[];for await(const p of req)chunks.push(p)
 const body=Buffer.concat(chunks),now=Math.floor(Date.now()/1000),tag=id+nonce
 for(const [k,end] of seen)if(end<now)seen.delete(k)
 if(Math.abs(now-Number(time))>60||seen.has(tag)||!crypto.verify('sha256',Buffer.concat([Buffer.from('DALVETER/v1/ask\n'+time+'\n'+nonce+'\n'),body]),verifier,Buffer.from(sig,'base64')))return send(401)
 if(seen.size>=4096)return send(429)
 if(replay){
   let status
   try{status=replay.claim(tag,Number(time)+60,now)}catch{return send(503)}
   if(status!==200)return send(status)
 }
 seen.set(tag,Number(time)+60)
 const s=new TextDecoder('utf-8',{fatal:true}).decode(body)
 const b=JSON.parse(s);q=b.question
 if(Object.keys(b).length!==1||typeof q!=='string'||!q.trim()||q.length>500||/[\x00-\x1f]/.test(q))return send(400)
 }catch{return send(400)}
 if(Date.now()>until){counts.clear();until=Date.now()+60000}
 if((counts.get(id)||0)>=4)return send(429)
 counts.set(id,(counts.get(id)||0)+1)
 const i=lookup(q)
 if(i<0)return send(200,{answer:no})
 if(guest&&++accepted>20)return send(429)
 if(active && queue.length>=4)return send(429)
 const [ref,title,fact,url]=cards[i]
 const job={q,ctrl:new AbortController(),started:false}
 let done=false
 function settle(j,closed=false){
   if(done)return
   done=true
   clearTimeout(timer)
   const pos=queue.indexOf(job)
   if(pos>=0)queue.splice(pos,1)
   if(j===null)job.ctrl.abort()
   if(closed)return
   if(j===null)return send(503)
   send(200,{answer:fact+'\nR59 · '+title+' · '+url,ref,confirmed:j===i})
 }
 job.finish=settle
 const timer=setTimeout(()=>settle(null),ms)
 res.once('close',()=>settle(null,true))
 queue.push(job)
 pump()
 })
 if(replay)app.once('close',()=>replay.close())
 app.maxConnections=16
 return app
}
module.exports={gateway,lookup,select,cards,cachedTaxonomy}
if(require.main===module)gateway((process.env.DALVETER_DEVICES||'').split(',').filter(Boolean),cachedTaxonomy(select),27000,process.env.DALVETER_GUESTS==='1',require('./replay.cjs')(process.env.DALVETER_REPLAY_DB)).listen(11451,'127.0.0.1')

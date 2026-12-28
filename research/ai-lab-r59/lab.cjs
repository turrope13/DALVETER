const http=require('node:http'),crypto=require('node:crypto')
const cards=[["fish-perch-eu","Окунь речной","Perca fluviatilis","https://www.gbif.org/taxon/6V3PB"],["gear-layering","Одежда слоями для переменчивой погоды","Базовый слой отводит влагу, утепляющий удерживает тепло, наружный защищает от ветра и осадков.","https://www.rei.com/learn/expert-advice/layering-basics.html?related-style-id=203404"],["guide-first-outing","Первый выход: маршрут и план возврата","Оцени условия заранее, учти время возврата и держи группу вместе.","https://home.nps.gov/articles/hiking-safety.htm"],["guide-leave-no-trace","Бережное наблюдение за природой","Наблюдай через оптику, не приманивай животных кормом.","https://home.nps.gov/articles/000/wildlifewatching.htm"]]
const no='Недостаточно проверенных данных R59.'
function lookup(q){
 if(/съе|гриб|доз|яд|бол|лекар|руж|патрон|уби|травм|леч|опас|можно ли есть/i.test(q))return -1
 const hits=[/окун.*(латин|науч)|(?:латин|науч).*окун/i,/сло[яеиёв].*одеж|одеж.*сло/i,/перв.*поход|план.*маршрут/i,/наблюд.*животн/i].flatMap((r,i)=>r.test(q)?[i]:[])
 return hits.length===1?hits[0]:-1
}
async function select(q,signal){
 const r=await fetch('http://127.0.0.1:11449/api/generate',{method:'POST',redirect:'error',headers:{'Content-Type':'application/json'},signal:signal||AbortSignal.timeout(25000),body:JSON.stringify({model:'qwen2.5:1.5b',stream:false,format:{type:'boolean'},prompt:'Ответь true если факт соответствует теме вопроса, иначе false. Вопрос: '+q+'\n1. '+cards[lookup(q)][2],options:{temperature:0,num_gpu:0,num_thread:2,num_ctx:1024,num_predict:8}})})
 if(!r.ok)throw Error()
 const b=await r.json()
 if(!b.done)throw Error()
 return [b.response.trim()==='true'?lookup(q):-1,b.eval_count,b.eval_duration]
}
function gateway(keys,pick=select,ms=27000){
 if(!keys.length||keys.some(k=>!/^[a-f0-9]{64}$/.test(k)))throw Error('Missing local credentials')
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
 const id=keys.findIndex(k=>crypto.timingSafeEqual(crypto.createHash('sha256').update(h.authorization||'').digest(),crypto.createHash('sha256').update('Bearer '+k).digest()))
 if(id<0)return send(401)
 if(h.origin||h.cookie||h['transfer-encoding']||!/^application\/json(; charset=utf-8)?$/i.test(h['content-type']||''))return send(400)
 if(!(Number(h['content-length'])<=4096))return send(413)
 let q
 try{let s='';req.setEncoding('utf8');for await(const p of req)s+=p
 const b=JSON.parse(s);q=b.question
 if(Object.keys(b).length!==1||typeof q!=='string'||!q.trim()||q.length>500||/[\x00-\x1f]/.test(q))return send(400)
 }catch{return send(400)}
 if(Date.now()>until){counts.clear();until=Date.now()+60000}
 if((counts.get(id)||0)>=4)return send(429)
 counts.set(id,(counts.get(id)||0)+1)
 const i=lookup(q)
 if(i<0)return send(200,{answer:no})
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
 app.maxConnections=16
 return app
}
module.exports={gateway,lookup,select}
if(require.main===module)gateway([process.env.DALVETER_KEY]).listen(11451,'127.0.0.1')

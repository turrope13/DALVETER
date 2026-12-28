const {spawn}=require('node:child_process'),path=require('node:path'),fs=require('node:fs')
const root=path.dirname(__dirname)
process.env.DALVETER_CONTENT=path.join(__dirname,'content.json')
process.env.DALVETER_R59_INDEX=path.join(__dirname,'index.json')
const {gateway,select,cachedTaxonomy,cards,lookup}=require('./lab.cjs')
const ledger=require('./replay.cjs')(path.join(__dirname,'replay.sqlite'))
const app=gateway([],cachedTaxonomy(select),27000,true,ledger)
let model,closing=false
function quit(){
 if(closing)return
 closing=true
 if(model&&model.exitCode===null)model.kill()
 process.exit(1)
}
process.on('SIGTERM',quit)
process.on('SIGINT',quit)
app.on('error',quit)
async function run(){
 model=spawn(path.join(root,'ollama','ollama.exe'),['serve'],{env:{...process.env,OLLAMA_HOST:'127.0.0.1:11449',OLLAMA_MODELS:path.join(root,'models'),OLLAMA_NO_CLOUD:'1',OLLAMA_NUM_PARALLEL:'1',CUDA_VISIBLE_DEVICES:'-1'},windowsHide:true,stdio:'ignore'})
 model.once('error',quit);model.once('exit',quit)
 for(let i=0;i<20;i++){
   await new Promise(r=>setTimeout(r,1000))
   try{
    const r=await fetch('http://127.0.0.1:11449/api/tags',{signal:AbortSignal.timeout(2000)})
    if((await r.json()).models.some(m=>m.name==='qwen2.5:1.5b')){
      app.listen(11451,'127.0.0.1')
      return
    }
   }catch{}
 }
 quit()
}
run().catch(quit)
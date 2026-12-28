const auth=require('child_process').execFileSync(process.argv[2],['-cp','.','ru.dikora.app.data.ai.Probe'],{encoding:'utf8'})
const app=require('./lab.cjs').gateway([auth.split(' ')[1].split('.')[0]])
app.listen(0,'127.0.0.1',async()=>{try{
 const r=await fetch('http://127.0.0.1:'+app.address().port+'/v1/ask',{method:'POST',headers:{Authorization:auth,'Content-Type':'application/json'},body:JSON.stringify({question:'Окунь'})})
 require('assert').equal(r.status,200);console.log('Java to gateway PASS')
}finally{app.close()}})
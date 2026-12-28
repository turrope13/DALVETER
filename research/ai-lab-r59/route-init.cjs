const fs=require('node:fs'),crypto=require('node:crypto')
if(!fs.existsSync('route.pem')){
 const k=crypto.generateKeyPairSync('ec',{namedCurve:'prime256v1'})
 fs.writeFileSync('route.pem',k.privateKey.export({type:'pkcs8',format:'pem'}),{flag:'wx',mode:0o600})
}
const pub=crypto.createPublicKey(fs.readFileSync('route.pem')).export({type:'spki',format:'der'})
console.log('SPKI',pub.toString('base64'))
console.log('route',crypto.createHash('sha256').update(pub).digest('hex').slice(0,40))
fetch('https://ntfy.sh/v1/health',{signal:AbortSignal.timeout(10000)}).then(r=>console.log('ntfy',r.status)).catch(e=>console.log(e.name))
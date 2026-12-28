const crypto=require('node:crypto')
function device(){
 const {publicKey,privateKey}=crypto.generateKeyPairSync('ec',{namedCurve:'prime256v1'})
 const id=publicKey.export({format:'der',type:'spki'}).toString('base64')
 return {id,sign(body,t=Math.floor(Date.now()/1000)){
 const nonce=crypto.randomBytes(16).toString('hex')
 const sig=crypto.sign('sha256',Buffer.from('DALVETER/v1/ask\n'+t+'\n'+nonce+'\n'+body),privateKey)
 return 'Dalveter '+[id,t,nonce,sig.toString('base64')].join('.')
 }}
}
module.exports=device
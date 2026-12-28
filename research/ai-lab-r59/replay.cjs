const {createHash}=require('node:crypto')
const {DatabaseSync}=require('node:sqlite')

// One record per verified request. No text, device key or Authorization header.
function replayStore(path){
 if(!path)throw Error('Missing replay database path')
 const db=new DatabaseSync(path)
 db.exec('PRAGMA synchronous=FULL; CREATE TABLE IF NOT EXISTS replay(tag BLOB PRIMARY KEY, expires INTEGER NOT NULL); CREATE INDEX IF NOT EXISTS expiry ON replay(expires)')
 const purge=db.prepare('DELETE FROM replay WHERE expires < ?')
 const insert=db.prepare('INSERT INTO replay(tag,expires) VALUES (?,?) ON CONFLICT(tag) DO NOTHING')
 const size=db.prepare('SELECT count(*) AS n FROM replay')
 return {
   claim(tag,expires,now){
     const hash=createHash('sha256').update(tag).digest()
     db.exec('BEGIN IMMEDIATE')
     try{
       purge.run(now)
       const status=size.get().n>=4096?429:insert.run(hash,expires).changes===1?200:401
       db.exec('COMMIT')
       return status
     }catch(e){db.exec('ROLLBACK');throw e}
   },
   close(){db.close()}
 }
}
module.exports=replayStore
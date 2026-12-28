const fs=require('node:fs'),path=require('node:path')
function index(catalog){
 if(catalog.revision!==59||catalog.articles.length!==1000)throw Error('R59 required')
 const seen=new Set(),records=[]
 for(const a of catalog.articles){
   if(seen.has(a.id))throw Error('Duplicate id')
   seen.add(a.id)
   if(a.isArchived||!['VERIFIED','PARTIALLY_VERIFIED'].includes(a.sourceStatus))continue
   const ev=a.evidence?.find(e=>e.kind==='TAXONOMY'&&e.sourceUrl?.startsWith('https://'))
   const tax=ev&&a.scientificName
   const url=tax?ev.sourceUrl:a.sourceUrl
   if(!url?.startsWith('https://'))continue
   records.push([a.id,a.title,tax?'Научное название: '+tax+'. Подтверждено только название.':'Карточка найдена. Для подробностей откройте статью и проверьте источник.',url,tax||'',...(a.synonyms||[])])
 }
 return records
}
function norm(q){return q.toLowerCase().replace(/ё/g,'е').trim().replace(/\s+/g,' ').replace(/[?.!]+$/,'')}
function attach(cards,rows){
 const names=new Map()
 for(const row of rows){
   const i=cards.push(row)-1
   for(const name of [row[1],...row.slice(4)].filter(Boolean)){
     const key=norm(name)
     names.set(key,names.has(key)&&names.get(key)!==i?-1:i)
   }
 }
 return q=>{
   const term=norm(q).replace(/^(?:расскажи про|что такое|кто такой|кто такая|научное название|латинское название|найди|покажи|вид) /,'')
   return names.get(term)??-1
 }
}
function load(){
 if(process.env.DALVETER_R59_INDEX)return JSON.parse(fs.readFileSync(process.env.DALVETER_R59_INDEX,'utf8'))
 return index(JSON.parse(fs.readFileSync(path.resolve(__dirname,'../../app/src/main/assets/knowledge/catalog-v1.json'),'utf8')))
}
module.exports={load,index,attach}

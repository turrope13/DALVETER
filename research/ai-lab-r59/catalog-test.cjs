const assert=require('node:assert/strict')
const {lookup,cards}=require('./lab.cjs')
const rows=cards.slice(4)
assert.equal(rows.length,999)
for(const [id,title,fact,url] of rows){
 assert.equal(cards[lookup(title)]?.[0],id)
 assert(url.startsWith('https://')&&fact.length>0)
}
assert.equal(rows.filter(row=>row[4]).length,822)
for(const q of ['Альпийский тритон','Можно ли есть неизвестный гриб?','рысь и лещ','нет такого вида'])assert.equal(lookup(q),-1)
assert.equal(cards[lookup('Расскажи про рысь?')][0],'mammal-eurasian-lynx')
console.log('999 active, 822 taxonomy, archive and unknowns PASS')
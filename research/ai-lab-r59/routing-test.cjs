const {cards,lookup}=require('./lab.cjs'),assert=require('node:assert/strict')
let names=0
for(const card of cards.slice(4)){
 for(const name of [card[1],...card.slice(4)].filter(Boolean)){
   assert.equal(cards[lookup(name)]?.[0],card[0])
   names++
 }
}
const negatives=['Как купить слои одежды?', 'Одежда слоями при травме', 'Какой план маршрута нужен для моего ребёнка?', 'Какой штраф за наблюдение за животными?','Какой план маршрута из Москвы в Казань?', 'Слои одежды и научное название окуня?','План маршрута и рысь','Где клюёт окунь?','Гриб съедобен?','План маршрута и слои одежды','Альпийский тритон']
for(const q of negatives)assert.equal(lookup(q),-1)
console.log('PASS names',names,'abstentions',negatives.length)
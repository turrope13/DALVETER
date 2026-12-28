const {select,cards}=require(process.argv[2]||'./lab.cjs')
const failed=['birds-black-woodpecker','mammals-squirrel','mammals-pine-marten','birds-grey-heron','fish-vendace','plants-wood-sorrel','plants-may-lily','birds-wren']
async function run(){
 const control=cards.slice(4).filter(c=>c[4]&&!failed.includes(c[0])).filter((_,i)=>i%36===0).slice(0,22)
 for(const group of [failed.map(id=>cards.find(c=>c[0]===id)),control]){
   let exact=0
   for(const c of group){
     const [j]=await select(c[1])
     if(cards[j]?.[0]===c[0])exact++
   }
   console.log('exact',exact,'total',group.length)
 }
}
run().catch(e=>{console.log(e.name);process.exitCode=1})
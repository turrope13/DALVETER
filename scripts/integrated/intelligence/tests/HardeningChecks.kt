package dalveter.intelligence

/** Reference search from 086: kept only as test oracle and benchmark comparator. */
internal class ReferenceIndex(articles: List<Article>) {
    private val entries = articles.map { Triple(it, tokens(it.title), Pair(it.tags.flatMap(::tokens).toSet(),tokens(it.excerpt))) }
    fun search(query: String, limit: Int): List<Hit> {
        val terms = tokens(query)
        return entries.mapNotNull { (a,title,rest) ->
            val score = terms.sumOf { term ->
                (if(title.any { match(term,it) }) 5 else 0) + (if(rest.first.any { match(term,it) }) 3 else 0) + (if(rest.second.any { match(term,it) }) 1 else 0)
            }
            if(score>0) Hit(a,score) else null
        }.sortedWith(compareByDescending<Hit>{it.score}.thenBy{it.article.id}).take(limit)
    }
}
fun hardeningChecks(): Int {
    var count=0
    fun v(name:String,ok:Boolean) { check(ok){"hardening $name"}; count++; println("PASS hardening $name") }
    val words=listOf("карта","карты","карте","картография","картыми","карто","картошка","картыс","компас","компасы","ёжик","ежик","12345","123456","сосна","аб","абв","abcdx","abcdy","море","лес","питание","как")
    val rng=java.util.Random(960L)
    fun text()=(0..rng.nextInt(8)).joinToString(" "){words[rng.nextInt(words.size)]}
    val articles=(0 until 360).map { Article("id-${it.toString().padStart(4,'0')}",text(),text(),setOf(text(),text())) }.shuffled(kotlin.random.Random(3))
    val reference=ReferenceIndex(articles); val index=LocalIndex(articles)
    for(q in words+listOf("карта карты","компас лес","КОМПАС","ёжик 12345","как что это"," ","неизвестно")) for(limit in listOf(1,5,50)) {
        v("equivalence ${q.take(30)} $limit",index.search(q,limit)==reference.search(q,limit))
    }
    for(i in 0 until 100) { val q=text(); val n=rng.nextInt(50)+1; v("random $i",index.search(q,n)==reference.search(q,n)) }
    val tags=mutableSetOf("компас")
    val immutable=LocalIndex(listOf(Article("x","Название","Описание",tags)))
    tags.clear(); v("defensive copy",immutable.search("компас").single().score==3)
    v("field union not doubled", LocalIndex(listOf(Article("x","карта карты","карта карты",setOf("карта","карты")))).search("карта").single().score==9)
    val catalog=EncyclopediaCatalog(listOf(CatalogRecord(Article("a","Компас полевой","Ориентирование"),"Источник",100,1)))
    val assistant=catalog.assistant()
    for(q in listOf("СОС","не\nмогу дышать","не\u00a0хватает воздуха","потерял сознание","не могу выбраться")) v("emergency variant $q",assistant.answer(q).intent==Intent.EMERGENCY)
    v("not sosna",assistant.answer("сосна").intent!=Intent.EMERGENCY)
    v("long query caution",assistant.answer("а".repeat(9000)+" SOS").text.contains("112"))
    v("catalog references equal",CatalogAssistant(catalog).answer("компас",110,20).references==catalog.search("компас",110,20))
    val dialogue=Dialogue(catalog,policy=DialoguePolicy(true,60))
    val execution=AssistantExecution(AssistantScreenWorker(dialogue))
    val ask=AssistantAction.Ask("компас"); val follow=AssistantAction.Ask("покажи результаты")
    fun result()=((execution.state() as ScreenState.Ready).result as ScreenResult.Answer).card
    val first=execution.begin(ask)!!; val second=execution.begin(follow)!!
    v("skip obsolete before execution",execution.execute(first,110,20)==ExecutionStatus.SUPERSEDED)
    v("new executed",execution.execute(second,110,20)==ExecutionStatus.DELIVERED)
    v("no invisible context",result().state==DialogueState.NO_CONTEXT)
    v("normal search",execution.execute(execution.begin(ask)!!,110,20)==ExecutionStatus.DELIVERED && dialogue.retainedCount()==1)
    v("normal follow",execution.execute(execution.begin(follow)!!,111,20)==ExecutionStatus.DELIVERED && result().state==DialogueState.RESULTS)
    execution.clear(); v("clear immediately idle",execution.state()==ScreenState.Idle)
    v("clear resets on worker",execution.execute(execution.begin(follow)!!,112,20)==ExecutionStatus.DELIVERED && result().state==DialogueState.NO_CONTEXT)
    v("error generic",execution.execute(execution.begin(ask)!!,-1,20)==ExecutionStatus.FAILED && execution.state() is ScreenState.Failed)
    v("error clears",dialogue.retainedCount()==0)
    val old=execution.begin(ask)!!; execution.close(); v("closed skip",execution.execute(old,112,20)==ExecutionStatus.SUPERSEDED)
    v("closed begin rejected",execution.begin(ask)==null); execution.cleanup(); v("closed cleanup",dialogue.retainedCount()==0)
    lateinit var busy: AssistantExecution; lateinit var replacement: ScreenJob
    val ranker=object: LocalRanker {
        override fun info()=LocalModelInfo("test",8192,1)
        override fun select(request: RankingRequest): String { replacement=busy.begin(follow)!!; return "1" }
    }
    val racing=Dialogue(catalog,ranker,DialoguePolicy(true,60)); busy=AssistantExecution(AssistantScreenWorker(racing))
    v("superseded during execution",busy.execute(busy.begin(ask)!!,110,20,modelPolicy=ModelPolicy(true,10))==ExecutionStatus.SUPERSEDED)
    v("discarded result clears context",racing.retainedCount()==0)
    v("replacement delivered",busy.execute(replacement,110,20)==ExecutionStatus.DELIVERED)
    v("replacement no invisible context",((busy.state() as ScreenState.Ready).result as ScreenResult.Answer).card.state==DialogueState.NO_CONTEXT)
    return count
}

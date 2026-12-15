import ru.dikora.app.data.core.*
import ru.dikora.app.data.ai.AiFollowUpPolicy
import java.nio.file.Files
import java.util.concurrent.CancellationException
private var passed=0
private fun test(name:String, block:()->Unit){block();passed++;println("PASS $name")}
private data class Row(val id:String,val state:String)
fun main(){
 test("complete zero"){check(homeEvidenceCount(true,0)==0)}
 test("partial zero unknown"){check(homeEvidenceCount(false,0)==null)}
 test("partial positive"){check(homeEvidenceCount(false,3)==3)}
 test("negative invalid"){check(homeEvidenceCount(true,-1)==null)}
 test("all safety zero"){check(homeSafetySignal(0,0,0)==0)}
 test("safety nonzero"){check(homeSafetySignal(0,1,0)==1&&homeSafetySignal(1,0,0)==1&&homeSafetySignal(0,0,1)==1)}
 test("safety unknown"){check(homeSafetySignal(0,null,0)==null&&homeSafetySignal(null,0,0)==null&&homeSafetySignal(0,0,null)==null)}
 test("safety no overflow"){check(homeSafetySignal(Int.MAX_VALUE,Int.MAX_VALUE,Int.MAX_VALUE)==1)}
 test("safety negative"){check(homeSafetySignal(0,-1,0)==null)}
 test("partial safety retains warnings"){check(smartTasks(null,0,0,0,0,2,3,safetyPartial=true).map{it.kind}==listOf(SmartTaskKind.RETURN_APPROACHING,SmartTaskKind.RETURN_TIME_MISSING,SmartTaskKind.SAFETY_UNAVAILABLE))}
 test("unavailable rejects stale warnings"){check(smartTasks(null,0,0,0,0,2,3).map{it.kind}==listOf(SmartTaskKind.SAFETY_UNAVAILABLE))}
 test("partial always warns"){check(smartTasks(0,0,0,0,0,0,0,safetyPartial=true).single().kind==SmartTaskKind.SAFETY_UNAVAILABLE)}
 test("field unavailable"){check(homeFieldPlanTarget(false,emptyList(),"p",emptyList())==null)}
 test("field multiple active"){check(homeFieldPlanTarget(true,listOf("a","b"),"p",listOf("q"))==null)}
 test("field blank active"){check(homeFieldPlanTarget(true,listOf(" "),"p",listOf("q"))==null)}
 test("field confirmed upcoming"){check(homeFieldPlanTarget(true,emptyList(),"p",emptyList())=="p")}
 test("field linked only"){check(homeFieldPlanTarget(true,listOf("a"),"p",listOf("q"))=="q")}
 test("field unlinked"){check(homeFieldPlanTarget(true,listOf("a"),"p",emptyList())==null)}
 test("field multiple linked"){check(homeFieldPlanTarget(true,listOf("a"),"p",listOf("q","r"))==null)}
 test("field blank target"){check(homeFieldPlanTarget(true,listOf("a"),"p",listOf(""))==null)}
 test("exact copies collapse"){val r=Row("a","active");val x=reviewOfflineRecords(listOf(r,r)){it.id};check(x.records==listOf(r)&&!x.hasIssues)}
 test("conflicting active and completed excluded"){val x=reviewOfflineRecords(listOf(Row("a","active"),Row("a","completed"),Row("b","active"))){it.id};check(x.records==listOf(Row("b","active"))&&x.conflictCount==1&&x.hasIssues)}
 test("blank owner"){val x=reviewOfflineRecords(listOf(Row(" ","active"))){it.id};check(x.records.isEmpty()&&x.blankCount==1)}
 test("degraded journal blocks create"){check(homeOutingMode(WorkspaceState.DEGRADED,emptyList())==HomeOutingMode.REVIEW)}
 test("context unknown safety review"){check(deriveWorkspaceContext(true,null,true,0,true,false,false).mode==WorkspaceMode.SAFETY_REVIEW)}
 test("context unknown planner"){check(deriveWorkspaceContext(true,0,true,0,false,false,false).mode==WorkspaceMode.UNKNOWN)}
 test("workspace empty defaults"){val x=readWorkspaceSettings(emptyMap<String,Any>());check(x.shortcuts==defaultWorkspaceShortcuts&&x.density==WorkspaceDensity.STANDARD)}
 test("workspace exact order"){val x=readWorkspaceSettings(mapOf("shortcuts" to "MAP,GEAR","density" to "COMFORT"));check(x.shortcuts==listOf(WorkspaceShortcut.MAP,WorkspaceShortcut.GEAR)&&x.density==WorkspaceDensity.COMFORT)}
 test("workspace wrong stored types"){check(runCatching{readWorkspaceSettings(mapOf("shortcuts" to 123))}.isFailure);check(runCatching{readWorkspaceSettings(mapOf("density" to true))}.isFailure)}
 val baseline=WorkspaceSettingsSnapshot("MAP,GEAR","STANDARD");val choice=listOf(WorkspaceShortcut.FIELD,WorkspaceShortcut.SAFETY)
 test("workspace unchanged edit"){check(workspaceSettingsEditAllowed(baseline,baseline.copy(),choice))}
 test("workspace stale order"){check(!workspaceSettingsEditAllowed(baseline,baseline.copy(shortcutsRaw="GEAR,MAP"),choice))}
 test("workspace stale density"){check(!workspaceSettingsEditAllowed(baseline,baseline.copy(densityRaw="COMFORT"),choice))}
 test("workspace raw differs despite equivalent decode"){check(!workspaceSettingsEditAllowed(baseline,baseline.copy(shortcutsRaw="MAP,UNKNOWN,GEAR"),choice))}
 test("workspace invalid edits"){check(!workspaceSettingsEditAllowed(baseline,baseline,emptyList())&&!workspaceSettingsEditAllowed(baseline,baseline,listOf(WorkspaceShortcut.MAP,WorkspaceShortcut.MAP)))}
 test("workspace seven tools"){check(!workspaceSettingsEditAllowed(baseline,baseline,WorkspaceShortcut.entries.take(7)))}
 test("workspace presets valid"){check(WorkspacePreset.entries.all{workspaceSettingsEditAllowed(baseline,baseline,it.shortcuts)})}
 test("workspace reorder"){check(moveWorkspaceShortcut(choice,1,-1)==choice.reversed())}
 test("workspace accessibility"){check(workspaceShortcutMinimumHeight(WorkspaceDensity.COMPACT,2f)>=80&&workspaceShortcutColumns(600f,2f,WorkspaceDensity.COMPACT)==1)}
 val dir=Files.createTempDirectory("cycle036").toFile()
 try{
 val a=dir.resolve("a").apply{mkdir()};val b=a.resolve("b").apply{mkdir()};val c=dir.resolve("c").apply{mkdir()};b.resolve("data").writeBytes(ByteArray(7));c.resolve("data").writeBytes(ByteArray(11))
 test("storage disjoint totals"){val x=inspectOptionalStorageBatch(listOf("a" to a,"c" to c)).map{it.second};check(summarizeStorageUsage(x)==StorageUsageSummary(18,true,0))}
 test("storage child not double counted"){val x=inspectOptionalStorageBatch(listOf("a" to a,"b" to b)).map{it.second};check(x[1].overlappingRoot&&!x[1].complete&&summarizeStorageUsage(x)==StorageUsageSummary(7,false,1))}
 test("storage parent after child"){val x=inspectOptionalStorageBatch(listOf("b" to b,"a" to a)).map{it.second};check(x[1].overlappingRoot&&summarizeStorageUsage(x).observedBytes==7L)}
 test("storage normalized root"){val x=inspectOptionalStorageBatch(listOf("a" to a,"alias" to a.resolve("../a"))).map{it.second};check(x[1].overlappingRoot&&x[1].observedBytes==0L)}
 test("storage sibling prefix"){val sibling=dir.resolve("ab").apply{mkdir()};check(inspectOptionalStorageBatch(listOf("a" to a,"ab" to sibling)).all{it.second.complete})}
 test("storage budget preserved"){check(inspectOptionalStorageBatch(listOf("a" to a,"c" to c),1).all{!it.second.complete&&it.second.entryLimitReached})}
 test("storage optional missing"){val x=inspectOptionalStorageBatch(listOf("absent" to dir.resolve("absent"),"c" to c)).map{it.second};check(x[0].complete&&x[0].observedBytes==0L&&x[1].complete)}
 test("storage cancellation"){val e=CancellationException();check(runCatching{inspectOptionalStorageBatch(listOf("a" to a)){throw e}}.exceptionOrNull()===e)}
 }finally{dir.deleteRecursively()}
 test("assistant explicit reset"){check(!AiFollowUpPolicy.isFollowUp("Сменим тему, а что там?"))}
 test("assistant reset not inherited"){check(AiFollowUpPolicy.previousTopic("Подробнее",listOf("Начнём заново"))==null)}
 test("assistant decomposed yo reset"){check(AiFollowUpPolicy.previousTopic("Подробнее",listOf("Начне\u0308м заново"))==null)}
 test("assistant negated old topic"){check(!AiFollowUpPolicy.isFollowUp("Не об этом"))}
 test("assistant normal resource question"){check(AiFollowUpPolicy.isFollowUp("Хватит ли её?"))}
 test("assistant decomposed object"){check(AiFollowUpPolicy.hasObjectReference("для не\u0308е"))}
 test("assistant reset only prefix"){check(AiFollowUpPolicy.isFollowUp("Расскажи о том, как сменить тему для неё"))}
 println("CYCLE036 PASS $passed")
}

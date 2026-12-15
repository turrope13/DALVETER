import ru.dikora.app.data.map.MapRemovalTransaction
import java.nio.file.Files

fun main() {
    var passed=0
    fun test(name:String, run:()->Unit) { run(); passed++; println("PASS $name") }
    test("index commit before destructive operation") {
        val events=mutableListOf<String>()
        MapRemovalTransaction.remove({events+="commit"},{events+="unlink";true},{events+="rollback"})
        check(events==listOf("commit","unlink"))
    }
    test("failed index commit never deletes map") {
        var deleted=false; var rollback=false
        check(runCatching{MapRemovalTransaction.remove({error("disk full")},{deleted=true;true},{rollback=true})}.isFailure)
        check(!deleted&&!rollback)
    }
    test("failed unlink restores old index") {
        var present=true
        check(runCatching{MapRemovalTransaction.remove({present=false},{false},{present=true})}.isFailure)
        check(present)
    }
    test("exception during unlink restores old index") {
        var present=true
        check(runCatching{MapRemovalTransaction.remove({present=false},{error("denied")},{present=true})}.isFailure)
        check(present)
    }
    test("rollback failure explicitly reported") {
        val e=runCatching{MapRemovalTransaction.remove({},{false},{error("disk full")})}.exceptionOrNull()!!
        check(e.message!!.contains("индекс не удалось восстановить") && e.cause!!.suppressed.size==1)
    }
    test("real map survives index failure") {
        val file=Files.createTempFile("dalveter-map-test", ".map").toFile()
        try {
            file.writeText("fixture")
            check(runCatching{MapRemovalTransaction.remove({error("index failure")},{file.delete()},{})}.isFailure)
            check(file.readText()=="fixture")
        } finally {file.delete()}
    }
    test("real map removed only after index commit") {
        val file=Files.createTempFile("dalveter-map-test", ".map").toFile()
        try {
            var indexed=true
            MapRemovalTransaction.remove({indexed=false},{check(!indexed);file.delete()},{indexed=true})
            check(!file.exists()&&!indexed)
        } finally {file.delete()}
    }
    println("Map removal: $passed scenarios")
}

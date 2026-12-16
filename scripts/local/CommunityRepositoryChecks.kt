import ru.dikora.app.data.community.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

private class MemoryStorage(var snapshot: CommunitySnapshot): CommunityStorage {
    var updates=0
    var uncertain=false
    var unreadable=false
    var afterUpdate: () -> Unit = {}
    override fun load(): CommunityLoadResult = if(unreadable) CommunityLoadResult.Failure("read") else CommunityLoadResult.Success(snapshot)
    override fun update(transform: (CommunitySnapshot)->CommunitySnapshot): CommunityWriteResult {
        updates++
        if(uncertain || unreadable) return CommunityWriteResult.Failure("write not confirmed",uncertain=uncertain)
        return try { snapshot=transform(snapshot);afterUpdate();CommunityWriteResult.Saved(snapshot) }
        catch(e: Exception){CommunityWriteResult.Failure(e.message ?: "failed")}
    }
}
fun main(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS $name")}
    val draft=CommunityDraft(id="test",title="Поход",body="Заметка",photoFileNames=listOf("one.img"))
    val initial=CommunitySnapshot(drafts=listOf(draft))
    val storage=MemoryStorage(initial)
    val photos=CommunityPhotoStore()
    val repo=CommunityRepository(storage,photos)
    val barrier=LocalRestoreWriteBarrier.instance
    fun reset(snapshot:CommunitySnapshot=initial){storage.snapshot=snapshot;storage.uncertain=false;storage.unreadable=false;storage.afterUpdate={};photos.beforeDelete={};photos.deleted.clear()}
    test("exclusive blocks all photo metadata operations before write") {
        reset();val n=storage.updates
        requireNotNull(barrier.tryExclusive()).use {
            check(repo.saveProfile(initial.profile.copy(avatarFileName="a.img")) is CommunityWriteResult.Failure)
            check(repo.saveDraft(draft.copy(photoFileNames=emptyList())) is CommunityWriteResult.Failure)
            check(repo.markReady(draft.id,true,true) is CommunityWriteResult.Failure)
            check(repo.duplicateDraft(draft.id) is CommunityWriteResult.Failure)
            check(repo.deleteDraft(draft.id) is CommunityWriteResult.Failure)
            check(!repo.discardUnreferencedPhoto("other.img"))
            check(storage.snapshot==initial && storage.updates==n && photos.deleted.isEmpty())
        }
    }
    test("admission held during confirmed save and cleanup"){
        reset();storage.afterUpdate={check(barrier.state().writers>0 && barrier.tryExclusive()==null)}
        photos.beforeDelete={check(barrier.state().writers>0 && barrier.tryExclusive()==null)}
        check(repo.saveDraft(draft.copy(photoFileNames=emptyList())) is CommunityWriteResult.Saved)
        check(photos.deleted==listOf("one.img"));requireNotNull(barrier.tryExclusive()).close()
    }
    test("shared avatar and draft file retained"){
        reset(initial.copy(profile=initial.profile.copy(avatarFileName="one.img")))
        check(repo.deleteDraft(draft.id) is CommunityWriteResult.Saved)
        check(photos.deleted.isEmpty() && !repo.discardUnreferencedPhoto("one.img"))
        check(repo.saveProfile(storage.snapshot.profile.copy(avatarFileName=null)) is CommunityWriteResult.Saved)
        check(photos.deleted==listOf("one.img"))
    }
    test("duplicate shares photos until last reference removed"){
        reset();check(repo.duplicateDraft(draft.id) is CommunityWriteResult.Saved)
        val copy=storage.snapshot.drafts.first{it.id!=draft.id}
        check(repo.deleteDraft(draft.id) is CommunityWriteResult.Saved && photos.deleted.isEmpty())
        check(repo.deleteDraft(copy.id) is CommunityWriteResult.Saved && photos.deleted==listOf("one.img"))
    }
    test("uncertain metadata and unreadable reference set never authorize deletion"){
        reset();storage.uncertain=true
        check(repo.saveDraft(draft.copy(photoFileNames=emptyList())) is CommunityWriteResult.Failure && photos.deleted.isEmpty())
        storage.unreadable=true;check(!repo.discardUnreferencedPhoto("other.img"))
        check(storage.snapshot==initial);requireNotNull(barrier.tryExclusive()).close()
    }
    test("cleanup cancellation releases admission"){
        reset();val cancelled=java.util.concurrent.CancellationException("fixture")
        photos.beforeDelete={throw cancelled}
        check(runCatching {repo.deleteDraft(draft.id)}.exceptionOrNull()===cancelled)
        check(photos.deleted.isEmpty());requireNotNull(barrier.tryExclusive()).close()
    }
    println("Community repository: "+passed+" scenarios")
}

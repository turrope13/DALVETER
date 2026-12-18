package ru.dikora.app.data.connect

import java.io.*
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.util.UUID
import java.security.MessageDigest

private val liveFilePattern = Regex("live-[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\\.gpx")
private const val CONNECT_BACKUP_MAGIC=0x44564331 // DVC1
const val CONNECT_BACKUP_MAX_BYTES=64L*1024*1024
const val CONNECT_MAX_SESSIONS=8
const val CONNECT_MAX_HISTORY_POINTS=100000

data class ConnectHistoryEntry(val key: String, val tracks: List<DogTrack>)
/** Local append-only GPX history. Legacy history.gpx is retained as session zero. */
class ConnectStore(private val root: File, private val protection: ConnectPreferencesProtection? = null) {
    companion object {
        private val lock=Any()
        private data class CountStamp(val size: Long, val modified: FileTime, val key: Any?, val points: Int)
        // Bounded metadata only: no coordinate arrays or credentials retained here.
        private val counts=object: LinkedHashMap<String,CountStamp>(64,0.75f,true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String,CountStamp>?) = size>512
        }
        private fun cacheKey(file: File)=file.absoluteFile.normalize().path
        private fun invalidate(file: File) { counts.remove(cacheKey(file)) }
        private fun invalidateTree(dir: File) { val prefix=cacheKey(dir)+File.separator; counts.keys.removeAll { it.startsWith(prefix) } }
    }
    // Admission precedes the shared store lock, including the legacy preference migration.
    private fun <T> writing(block: () -> T): T =
        withRestoreDocumentWrite({ error("Запись временно заблокирована.") }) { synchronized(lock) { block() } }

    /** Missing directories are empty; inaccessible directories and symbolic links are not. */
    private fun directoryEntries(dir: File): List<File> {
        val attributes = try {
            Files.readAttributes(dir.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: NoSuchFileException) {
            return emptyList()
        }
        require(attributes.isDirectory) { "Ожидается обычный каталог CONNECT" }
        return Files.newDirectoryStream(dir.toPath()).use { entries -> entries.map { it.toFile() } }
    }

    private fun directory(id: String): File {
        require(id.matches(Regex("[a-zA-Z0-9-]{1,64}")))
        // Check the root even when the requested profile does not exist.
        require(!Files.isSymbolicLink(root.toPath())) { "Недопустимый каталог CONNECT" }
        return File(root, id).also {
            require(!Files.isSymbolicLink(it.toPath())) { "Недопустимый каталог профиля" }
        }
    }

    fun profiles(): List<DogProfile> = synchronized(lock) {
        directoryEntries(root).filter { it.name.matches(Regex("[a-zA-Z0-9-]{1,64}")) }.map { dir ->
        require(Files.isDirectory(dir.toPath(), LinkOption.NOFOLLOW_LINKS)) { "Некорректный каталог профиля" }
        DataInputStream(ByteArrayInputStream(readBoundedProfile(File(dir,"profile.bin")))).use { input ->
            require(input.readInt()==1); DogProfile(dir.name,input.readUTF(),DeviceFamily.valueOf(input.readUTF()),input.readUTF()).also { require(input.read()==-1) { "Лишние данные профиля" } }
        }
    }.sortedBy { it.name.lowercase() } }
    private fun writeProfile(dir: File, dog: DogProfile) = atomic(File(dir,"profile.bin")) { stream -> DataOutputStream(stream).apply { writeInt(1); writeUTF(dog.name); writeUTF(dog.family.name); writeUTF(dog.model); flush() } }
    fun add(name: String, family: DeviceFamily, model: String): DogProfile = writing {
        require(profiles().size<50) { "Не более 50 профилей" }; val dog=DogProfile(UUID.randomUUID().toString(),name.trim(),family,model.trim())
        val dir=directory(dog.id); require(dir.mkdirs()); try { writeProfile(dir,dog) } catch(e: Exception) { dir.deleteRecursively(); throw e }; dog
    }
    fun edit(id: String,name: String,family: DeviceFamily,model: String): DogProfile = writing {
        val dir=directory(id); require(File(dir,"profile.bin").isFile); val dog=DogProfile(id,name.trim(),family,model.trim()); writeProfile(dir,dog); dog
    }
    /** Local-only configuration. Deliberately excluded from portable backups. */
    fun devicePreferences(id: String): ConnectDevicePreferences? = writing {
        val dir=directory(id); require(File(dir,"profile.bin").isFile)
        val file=File(dir,"device-preferences.bin")
        if(!file.exists()) null else {
            val bytes=readBoundedConnectFile(file, 4, PROTECTED_PREFS_LIMIT)
            if(java.nio.ByteBuffer.wrap(bytes).int==PROTECTED_PREFS_MAGIC) {
                val plain=requireNotNull(protection) { "Ключ настроек недоступен" }.open(id,bytes)
                try { decodeConnectPreferences(plain) } finally { plain.fill(0) }
            } else {
                try { decodeConnectPreferences(bytes).also { if(protection!=null) saveDevicePreferences(id,it) } }
                finally { bytes.fill(0) }
            }
        }
    }
    fun saveDevicePreferences(id: String, preferences: ConnectDevicePreferences) = writing {
        val dir=directory(id); require(File(dir,"profile.bin").isFile)
        val plain=encodeConnectPreferences(preferences)
        try {
            val bytes=protection?.seal(id,plain) ?: plain
            require(bytes.size<=PROTECTED_PREFS_LIMIT)
            atomic(File(dir,"device-preferences.bin")) { it.write(bytes) }
        } finally { plain.fill(0) }
    }
    fun clearDevicePreferences(id: String) = writing {
        val dir=directory(id); require(File(dir,"profile.bin").isFile)
        val file=File(dir,"device-preferences.bin"); if(file.exists()) check(file.delete())
    }
    private fun files(dir: File): List<File> = directoryEntries(dir).filter {
        it.name == "history.gpx" || it.name.matches(Regex("session-[0-9]{6}\\.gpx")) ||
            liveFilePattern.matches(it.name)
    }.onEach {
        require(Files.isRegularFile(it.toPath(), LinkOption.NOFOLLOW_LINKS)) { "Некорректный файл истории CONNECT" }
    }.sortedBy { it.name }

    private fun readFile(file: File, check: () -> Unit = {}) =
        Files.newInputStream(file.toPath(), LinkOption.NOFOLLOW_LINKS).use { readConnectBytes(it, check) }
    /** All app mutations hold lock and invalidate the entry. Metadata also detects ordinary external edits.
     * This cache is not an integrity guarantee against arbitrary modification of app-private files. */
    private fun pointCount(file: File): Int {
        val a=Files.readAttributes(file.toPath(),BasicFileAttributes::class.java,LinkOption.NOFOLLOW_LINKS)
        require(a.isRegularFile && a.size() in 1..CONNECT_MAX_BYTES.toLong())
        val key=cacheKey(file)
        counts[key]?.let { if(it.size==a.size() && it.modified==a.lastModifiedTime() && it.key==a.fileKey()) return it.points }
        val count=parseSavedDogGpx(readFile(file)).sumOf { it.pointCount }
        counts[key]=CountStamp(a.size(),a.lastModifiedTime(),a.fileKey(),count)
        return count
    }
    private fun rememberCount(file: File, count: Int) {
        val a=Files.readAttributes(file.toPath(),BasicFileAttributes::class.java,LinkOption.NOFOLLOW_LINKS)
        counts[cacheKey(file)]=CountStamp(a.size(),a.lastModifiedTime(),a.fileKey(),count)
    }
    private fun hash(bytes: ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
    fun importTrack(id: String, bytes: ByteArray, check: () -> Unit = {}): List<DogTrack> = writing {
        val dir=directory(id); require(File(dir,"profile.bin").isFile); val tracks=parseDogGpx(bytes,check); val existing=files(dir)
        val digest=hash(bytes); val old=mutableListOf<DogTrack>(); var duplicate=false
        existing.forEach { f -> check(); val original=readFile(f,check); if(hash(original).contentEquals(digest)) duplicate=true; old.addAll(parseSavedDogGpx(original,check)) }
        if(duplicate) return@writing old.toList()
        require(existing.size<CONNECT_MAX_SESSIONS) { "Лимит файлов истории достигнут" }; require(old.sumOf{it.pointCount}+tracks.sumOf{it.pointCount}<=CONNECT_MAX_HISTORY_POINTS) { "Лимит точек истории достигнут" }
        val next=(existing.mapNotNull{it.name.removePrefix("session-").removeSuffix(".gpx").toIntOrNull()}.maxOrNull()?:0)+1
        require(next<=999999); check(); atomic(File(dir,"session-%06d.gpx".format(java.util.Locale.ROOT,next))) { it.write(bytes) }; old+tracks
    }
    /** Atomic replacement of one explicitly started recording; a missing prior file is never recreated. */
    internal fun writeLiveRecording(id: String, sessionId: String, track: DogTrack, previousCount: Int, checkActive: () -> Unit = {}) = writing {
        checkActive()
        val dir=directory(id); require(File(dir,"profile.bin").isFile)
        val name="live-$sessionId.gpx"; require(liveFilePattern.matches(name))
        require(track.pointCount in 1..CONNECT_RECORDING_MAX_POINTS && track.pointCount==previousCount+1)
        val target=File(dir,name); val existing=files(dir)
        if(previousCount==0) { require(!target.exists() && existing.size<CONNECT_MAX_SESSIONS) }
        else { require(target.isFile && pointCount(target)==previousCount) }
        val otherPoints=existing.filter { it!=target }.sumOf { pointCount(it) }
        require(otherPoints+track.pointCount<=CONNECT_MAX_HISTORY_POINTS)
        val bytes=encodeLiveGpx(track); require(bytes.size<=CONNECT_MAX_BYTES)
        checkActive(); atomic(target) { it.write(bytes) }; rememberCount(target,track.pointCount)
    }
    fun entries(id: String, check: () -> Unit = {}): List<ConnectHistoryEntry> = synchronized(lock) { files(directory(id)).map { ConnectHistoryEntry(it.name,parseSavedDogGpx(readFile(it,check),check)) } }
    fun latestPosition(dog: DogProfile, check: () -> Unit = {}): HistoricalDogPosition? = synchronized(lock) {
        var latest: HistoricalDogPosition? = null
        for (file in files(directory(dog.id))) {
            check()
            val current = latestHistoricalPosition(dog, listOf(ConnectHistoryEntry(file.name, parseSavedDogGpx(readFile(file,check),check)))) ?: continue
            val before = latest?.point?.time
            val after = current.point.time
            if (latest == null || (before == null) || (after != null && !after.isBefore(before))) latest = current
        }
        latest
    }
    fun history(id: String, check: () -> Unit = {}): List<DogTrack> = entries(id,check).flatMap{it.tracks}
    fun export(id: String, key: String?=null): ByteArray? = synchronized(lock) { val all=files(directory(id)); val f=if(key==null) all.lastOrNull() else all.find{it.name==key}; f?.let{readFile(it)} }
    fun deleteEntry(id: String,key: String): Boolean = writing { val file=files(directory(id)).find { it.name==key } ?: return@writing false; check(file.delete()) { "Не удалось удалить файл истории" }; invalidate(file); true }
    fun delete(id: String) = writing { val dir=directory(id); if(dir.exists()) check(dir.deleteRecursively()) { "Не удалось удалить профиль" }; invalidateTree(dir) }
    /** Full local backup; excludes credentials and runtime telemetry. Caller must choose a private destination. */
    fun backup(output: OutputStream, check: () -> Unit = {}) = synchronized(lock) {
        val dogs=profiles(); require(dogs.size<=50)
        val entries=dogs.flatMap { dog ->
            val dir=directory(dog.id); val gp=files(dir)
            require(gp.size<=CONNECT_MAX_SESSIONS && history(dog.id,check).sumOf{it.pointCount}<=CONNECT_MAX_HISTORY_POINTS)
            (listOf(File(dir,"profile.bin"))+gp).map { dog.id+"/"+it.name to it }
        }
        require(entries.sumOf{it.second.length()}<=CONNECT_BACKUP_MAX_BYTES)
        val data=DataOutputStream(output); data.writeInt(CONNECT_BACKUP_MAGIC); data.writeInt(entries.size)
        var total=0L
        entries.forEach { (name,file) ->
            check(); val bytes=if(file.name=="profile.bin") readBoundedProfile(file) else readFile(file,check)
            total+=bytes.size; require(total<=CONNECT_BACKUP_MAX_BYTES)
            data.writeUTF(name); data.writeInt(bytes.size); data.write(hash(bytes)); data.write(bytes)
        }; data.flush()
    }
    /** Restore into an empty store only. Validate every entry in a private staging directory before commit. */
    fun restore(input: InputStream, check: () -> Unit = {}): List<DogProfile> = writing {
        require(directoryEntries(root).isEmpty()) { "Хранилище не пустое" }
        val parent=requireNotNull(root.absoluteFile.parentFile); require(parent.isDirectory || parent.mkdirs())
        val staging=Files.createTempDirectory(parent.toPath(),"connect-restore-").toFile()
        try {
            val data=DataInputStream(input); require(data.readInt()==CONNECT_BACKUP_MAGIC)
            val count=data.readInt(); require(count in 0..50*(CONNECT_MAX_SESSIONS+1))
            val seen=mutableSetOf<String>(); var total=0L
            repeat(count) {
                check(); val name=data.readUTF(); require((name.matches(Regex("[A-Za-z0-9-]{1,64}/(profile\\.bin|history\\.gpx|session-[0-9]{6}\\.gpx)")) || (name.count{it=='/'}==1 && name.substringBefore('/').matches(Regex("[A-Za-z0-9-]{1,64}")) && liveFilePattern.matches(name.substringAfter('/')))) && seen.add(name))
                val size=data.readInt(); val limit=if(name.endsWith("/profile.bin")) 1024 else CONNECT_MAX_BYTES
                require(size in 1..limit); total+=size; require(total<=CONNECT_BACKUP_MAX_BYTES)
                val digest=ByteArray(32); data.readFully(digest); val bytes=ByteArray(size); data.readFully(bytes)
                require(MessageDigest.isEqual(digest,hash(bytes))) { "Контрольная сумма не совпала" }
                val target = File(staging, name)
                val directory = requireNotNull(target.parentFile)
                require(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
                target.writeBytes(bytes)
            }
            require(data.read()==-1) { "Лишние данные в резервной копии" }
            val staged=ConnectStore(staging); val dogs=staged.profiles()
            require(dogs.size<=50 && dogs.size==staging.listFiles().orEmpty().size)
            dogs.forEach { dog ->
                check(); val dir=File(staging,dog.id)
                val gp=files(dir); require(gp.size<=CONNECT_MAX_SESSIONS && staged.history(dog.id,check).sumOf{it.pointCount}<=CONNECT_MAX_HISTORY_POINTS)
                DataInputStream(File(dir,"profile.bin").inputStream()).use { profile ->
                    require(profile.readInt()==1); profile.readUTF(); profile.readUTF(); profile.readUTF(); require(profile.read()==-1)
                }
            }
            check()
            require(directoryEntries(root).isEmpty()) { "Хранилище изменилось во время восстановления" }
            Files.move(staging.toPath(),root.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
            invalidateTree(root)
            dogs
        } finally { staging.deleteRecursively() }
    }
    private fun readBoundedProfile(file: File): ByteArray = readBoundedConnectFile(file, 1, 1024)
    private fun atomic(target: File, write: (FileOutputStream)->Unit) {
        require(!Files.isSymbolicLink(target.toPath())) { "Недопустимый файл CONNECT" }
        invalidate(target)
        val temp=File.createTempFile("connect-", ".tmp", target.parentFile)
        try { FileOutputStream(temp).use { write(it); it.fd.sync() }; Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING) } finally { temp.delete() }
    }
}

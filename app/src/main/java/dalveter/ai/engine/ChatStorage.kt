package dalveter.ai.engine

import java.io.*
import java.nio.file.*
import java.nio.charset.CodingErrorAction

/** Single-process private directory, supplied by host. No automatic persistence, backups or encryption. */
class ChatStorage(private val root: Path) {
    private val file = root.resolve("chat-v1.bin")
    init { Files.createDirectories(root); require(!Files.isSymbolicLink(root) && Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS)) }
    private fun writeString(out: DataOutputStream, text: String) {
        val encoded = Charsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(text))
        val data = ByteArray(encoded.remaining()); encoded.get(data); out.writeInt(data.size); out.write(data)
    }
    private fun readString(input: DataInputStream, maxChars: Int): String {
        val size=input.readInt(); require(size in 0..maxChars*4)
        val data=ByteArray(size); input.readFully(data)
        val value=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(data)).toString()
        require(value.length<=maxChars); return value
    }
    @Synchronized fun save(history: ChatHistory, consent: Boolean): Boolean {
        if (!consent) return false
        val h=history.detached(); val temp=Files.createTempFile(root,".chat-",".part")
        try {
            FileOutputStream(temp.toFile()).use { raw ->
                val out=DataOutputStream(BufferedOutputStream(raw))
                out.writeInt(0x44414931); writeString(out,h.id); out.writeInt(h.turns.size)
                for (turn in h.turns) {
                    writeString(out,turn.question); val a=turn.answer
                    out.writeBoolean(a!=null)
                    if(a!=null){ writeString(out,a.origin.name); writeString(out,a.text); writeString(out,a.modelId ?: ""); out.writeInt(a.sources.size); a.sources.forEach { writeString(out,it) } }
                }
                out.flush(); raw.fd.sync()
            }
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); return true
        } finally { Files.deleteIfExists(temp) }
    }
    @Synchronized fun load(consent: Boolean): ChatHistory? {
        if (!consent || !Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) return null
        require(Files.size(file) in 1..8_000_000)
        DataInputStream(BufferedInputStream(Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS))).use { input ->
            require(input.readInt()==0x44414931); val id=readString(input,64); val count=input.readInt(); require(count in 0..24)
            val turns=List(count){
                val question=readString(input,4096)
                val a=if(input.readBoolean()) {
                    val origin=AnswerOrigin.valueOf(readString(input,16)); val text=readString(input,65536); val model=readString(input,100).ifEmpty{null}
                    val n=input.readInt(); require(n in 0..16)
                    ChatAnswer(text,origin,model,List(n){readString(input,256)})
                } else null
                ChatTurn(question,a)
            }
            require(input.read()==-1); return ChatHistory(id,turns)
        }
    }
    @Synchronized fun clear(): Boolean = Files.deleteIfExists(file)
    /** Call on startup before any save; staging may contain private history after a crash. */
    @Synchronized fun recover(): Int {
        var n=0
        Files.newDirectoryStream(root,".chat-*.part").use { paths -> for(p in paths) if(!Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS) && Files.deleteIfExists(p)) n++ }
        return n
    }
}

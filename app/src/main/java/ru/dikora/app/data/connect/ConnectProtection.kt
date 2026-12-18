package ru.dikora.app.data.connect

import java.io.*
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val MAGIC=0x44564332 // DVC2
private const val ITERATIONS=600_000
private const val CHUNK=64*1024
private const val TAG=16
private const val MAX_PLAIN=CONNECT_BACKUP_MAX_BYTES+128*1024
private val random=SecureRandom()

/** Fixed versioned, bounded KDF parameters; never accept attacker-selected costs. */
private fun backupKey(password: CharArray,salt: ByteArray): SecretKey {
    require(password.size in 12..256) { "Пароль: 12–256 символов" }
    val spec=PBEKeySpec(password,salt,ITERATIONS,256)
    try {
        val raw=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        try { return SecretKeySpec(raw,"AES") } finally { raw.fill(0) }
    } finally { spec.clearPassword() }
}
private fun crypt(mode:Int,key:SecretKey,header:ByteArray,index:Int,size:Int,bytes:ByteArray):ByteArray {
    val nonce=ByteBuffer.allocate(12).put(header,20,8).putInt(index).array()
    return Cipher.getInstance("AES/GCM/NoPadding").run {
        init(mode,key,GCMParameterSpec(128,nonce)); updateAAD(header)
        updateAAD(ByteBuffer.allocate(8).putInt(index).putInt(size).array()); doFinal(bytes)
    }
}
/** An authenticated terminal record and EOF are required before the store commits. */
fun ConnectStore.backupEncrypted(output:OutputStream,password:CharArray,check:()->Unit={}) {
    check()
    val header=ByteBuffer.allocate(28).putInt(MAGIC).put(ByteArray(16).also(random::nextBytes)).put(ByteArray(8).also(random::nextBytes)).array()
    check()
    val key=backupKey(password,header.copyOfRange(4,20)); check()
    val data=DataOutputStream(output); data.write(header)
    val chunk=object:OutputStream(){
        val buffer=ByteArray(CHUNK); var used=0; var index=0; var total=0L
        fun record(){
            check(); total+=used; require(total<=MAX_PLAIN)
            val plain=buffer.copyOf(used)
            try { val encrypted=crypt(Cipher.ENCRYPT_MODE,key,header,index++,used,plain); data.writeInt(used); data.write(encrypted) }
            finally { plain.fill(0); buffer.fill(0); used=0 }
        }
        override fun write(b:Int){buffer[used++]=b.toByte(); if(used==CHUNK) record()}
        override fun write(b:ByteArray,off:Int,len:Int){
            require(off>=0 && len>=0 && off<=b.size-len); var pos=off; var left=len
            while(left>0){val n=minOf(left,CHUNK-used); b.copyInto(buffer,used,pos,pos+n); used+=n; pos+=n; left-=n; if(used==CHUNK) record()}
        }
        fun finish(){if(used>0) record(); record(); data.flush()}
    }
    try { backup(chunk,check); chunk.finish() } finally { chunk.buffer.fill(0) }
}
fun ConnectStore.restoreEncrypted(input:InputStream,password:CharArray,check:()->Unit={}):List<DogProfile> {
    check()
    val data=DataInputStream(input); val header=ByteArray(28); data.readFully(header)
    check()
    require(ByteBuffer.wrap(header).int==MAGIC) { "Неизвестный формат защищённой копии" }
    val key=backupKey(password,header.copyOfRange(4,20)); check()
    val plain=object:InputStream(){
        var buffer=ByteArray(0); var pos=0; var index=0; var total=0L; var done=false; var short=false
        fun next():Boolean {
            if(pos<buffer.size) return true
            buffer.fill(0); if(done) return false
            check(); val n=data.readInt(); require(n in 0..CHUNK && (!short || n==0)); total+=n; require(total<=MAX_PLAIN)
            val encrypted=ByteArray(n+TAG); data.readFully(encrypted)
            check()
            buffer=crypt(Cipher.DECRYPT_MODE,key,header,index++,n,encrypted); pos=0
            check()
            if(n==0){require(data.read()==-1); check(); done=true; return false}
            short=n<CHUNK; return true
        }
        override fun read():Int=if(next()) buffer[pos++].toInt() and 255 else -1
        override fun read(b:ByteArray,off:Int,len:Int):Int {
            require(off>=0 && len>=0 && off<=b.size-len); if(len==0)return 0; if(!next())return -1
            val n=minOf(len,buffer.size-pos); buffer.copyInto(b,off,pos,pos+n); pos+=n; return n
        }
    }
    try { return restore(plain,check) } finally { plain.buffer.fill(0) }
}

/** Platform-owned key; AAD binds each encrypted record to its profile ID. */
interface ConnectPreferencesProtection {
    fun seal(profileId:String,plain:ByteArray):ByteArray
    fun open(profileId:String,sealed:ByteArray):ByteArray
}
internal const val PROTECTED_PREFS_MAGIC=0x44565032 // DVP2
internal const val PROTECTED_PREFS_LIMIT=2048
class AesConnectPreferencesProtection(private val key:SecretKey):ConnectPreferencesProtection {
    private fun aad(id:String) = "DALVETER/preferences/v2/$id".toByteArray(Charsets.UTF_8)
    override fun seal(profileId:String,plain:ByteArray):ByteArray {
        require(plain.size in 1..CONNECT_PREFS_MAX_BYTES)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key)
        val iv=cipher.iv; require(iv.size==12); cipher.updateAAD(aad(profileId))
        return ByteBuffer.allocate(4+12+plain.size+TAG).putInt(PROTECTED_PREFS_MAGIC).put(iv).put(cipher.doFinal(plain)).array()
    }
    override fun open(profileId:String,sealed:ByteArray):ByteArray {
        require(sealed.size in 33..PROTECTED_PREFS_LIMIT && ByteBuffer.wrap(sealed).int==PROTECTED_PREFS_MAGIC)
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,sealed.copyOfRange(4,16))); updateAAD(aad(profileId)); doFinal(sealed,16,sealed.size-16)
        }
    }
}

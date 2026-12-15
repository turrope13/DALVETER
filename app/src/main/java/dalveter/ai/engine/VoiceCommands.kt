package dalveter.ai.engine

import java.util.Locale

enum class VoiceNavigation { OPEN_KNOWLEDGE, OPEN_MAP, OPEN_EQUIPMENT, OPEN_JOURNAL }
/** Exact navigation commands only. Neither arbitrary speech nor generated text dispatches an action. */
object VoiceCommands {
    fun suggest(transcript: String): VoiceNavigation? = when(transcript.trim().lowercase(Locale.ROOT).replace(Regex("[ \\t]+")," ")) {
        "открой энциклопедию" -> VoiceNavigation.OPEN_KNOWLEDGE
        "открой карту" -> VoiceNavigation.OPEN_MAP
        "открой снаряжение" -> VoiceNavigation.OPEN_EQUIPMENT
        "открой дневник" -> VoiceNavigation.OPEN_JOURNAL
        else -> null
    }
}
class VoiceProposal internal constructor(val command: VoiceNavigation)
/** Proposals must come from a user-reviewed transcript; confirm via explicit visible UI, never voice alone. */
class VoiceCommandGate {
    private var pending: VoiceProposal? = null
    @Synchronized fun propose(reviewedTranscript: String, explicitReview: Boolean): VoiceProposal? {
        pending=null
        if(!explicitReview) return null
        return VoiceCommands.suggest(reviewedTranscript)?.let { VoiceProposal(it).also { p -> pending=p } }
    }
    @Synchronized fun confirm(proposal: VoiceProposal, explicitUiConfirmation: Boolean): VoiceNavigation? {
        if(pending !== proposal) return null
        pending=null
        return if(explicitUiConfirmation) proposal.command else null
    }
    @Synchronized fun revoke() { pending=null }
}

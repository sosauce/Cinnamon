package com.sosauce.cinnamon.features.phone.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job

enum class CallTrigger { IMPLICIT, EXPLICIT, NUMBER_PICKER }

enum class CallConfirmationMode(val key: String) {
    OFF("off"),
    IMPLICIT_ONLY("implicit_only"),
    EVERY_CALL("every_call");

    fun needsConfirmation(trigger: CallTrigger) = when (this) {
        OFF -> false
        IMPLICIT_ONLY -> trigger == CallTrigger.IMPLICIT
        EVERY_CALL -> true
    }

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: OFF
    }
}

class CallConfirmation {
    class Prompt(val number: String, val simLabel: String?) {
        internal val answer = CompletableDeferred<Unit>()

        fun confirm() { answer.complete(Unit) }
        fun dismiss() { answer.cancel() }
    }

    private var activeCall: Job? = null
    private val _prompt = MutableStateFlow<Prompt?>(null)
    val prompt = _prompt.asStateFlow()

    // Call attempts run on the main thread, so activeCall needs no locking
    internal suspend fun begin(): Boolean {
        if (activeCall != null) return false
        activeCall = currentCoroutineContext().job
        return true
    }

    internal suspend fun awaitConfirmation(number: String, simLabel: String?) {
        val request = Prompt(number, simLabel)
        _prompt.value = request
        request.answer.await()
    }

    internal fun finish() {
        _prompt.value = null
        activeCall = null
    }

    fun cancel() {
        activeCall?.cancel()
    }
}

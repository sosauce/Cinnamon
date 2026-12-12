package com.sosauce.cinnamon.features.phone.domain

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

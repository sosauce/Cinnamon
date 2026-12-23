package com.sosauce.cinnamon.core.utils

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sosauce.cinnamon.R

enum class NotificationAction(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    REPLY(R.string.reply, R.drawable.reply),
    MARK_AS_READ(R.string.mark_as_read, R.drawable.delivered),
    COPY_CODE(R.string.copy_code_label, R.drawable.copy),
    DELETE(R.string.delete, R.drawable.delete_filled),
    ARCHIVE(R.string.archive, R.drawable.archive_filled);

    companion object {
        val DEFAULT = setOf(REPLY, MARK_AS_READ, COPY_CODE)
        fun fromKey(key: String) = entries.firstOrNull { it.name == key }
    }
}

const val MAX_NOTIFICATION_ACTIONS = 3

package com.walker.walkercapsule

import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * Shared call-log selection helpers for the Clear widget and the
 * Clear-call-log chooser screen. The screen only records the user's
 * choice; the widget executes the deletion.
 */
internal data class GroupEntry(val id: Long, val title: String, val ids: List<Long>)

internal const val CHOICE_ALL = "all"
internal const val CHOICE_NONAME = "noname"
internal const val CHOICE_GROUP_PREFIX = "group:"

internal fun hasPerm(context: Context, perm: String): Boolean =
    ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

internal fun numberKeys(raw: String?): Set<String> {
    val digits = raw.orEmpty().filter { it.isDigit() }
    if (digits.isEmpty()) return emptySet()
    return buildSet {
        add(digits)
        if (digits.length > 10) add(digits.takeLast(10))
    }
}

internal fun queryCallRows(context: Context): List<Pair<Long, String?>> {
    val rows = mutableListOf<Pair<Long, String?>>()
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER),
            null, null, null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
            val numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            while (cursor.moveToNext()) {
                rows += cursor.getLong(idIdx) to cursor.getString(numIdx)
            }
        }
    }
    return rows
}

internal fun queryCallIds(context: Context, selection: String): List<Long> {
    val ids = mutableListOf<Long>()
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID),
            selection, null, null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
            while (cursor.moveToNext()) ids += cursor.getLong(idIdx)
        }
    }
    return ids
}

internal fun unnamedSelection(): String =
    "${CallLog.Calls.CACHED_NAME} IS NULL OR ${CallLog.Calls.CACHED_NAME} = ''"

internal fun loadGroups(context: Context): List<GroupEntry> {
    val groups = mutableListOf<Pair<Long, String>>()
    runCatching {
        context.contentResolver.query(
            ContactsContract.Groups.CONTENT_URI,
            arrayOf(ContactsContract.Groups._ID, ContactsContract.Groups.TITLE),
            "${ContactsContract.Groups.DELETED} = 0",
            null, null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Groups._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(ContactsContract.Groups.TITLE)
            while (cursor.moveToNext()) {
                groups += cursor.getLong(idIdx) to (cursor.getString(titleIdx).orEmpty().ifBlank { "?" })
            }
        }
    }
    if (groups.isEmpty()) return emptyList()
    val rows = queryCallRows(context)
    return groups.map { (groupId, title) ->
        val keys = mutableSetOf<String>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "group_row_id = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(groupId.toString(), ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE),
                null,
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) keys += numberKeys(cursor.getString(numIdx))
            }
        }
        val ids = rows.filter { (_, number) -> numberKeys(number).any { it in keys } }.map { it.first }
        GroupEntry(groupId, title, ids)
    }.sortedBy { it.title.lowercase() }
}

internal fun deleteCallIds(context: Context, ids: List<Long>): Int {
    var deleted = 0
    for (chunk in ids.chunked(400)) {
        val placeholders = chunk.joinToString(",") { "?" }
        deleted += context.contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            "${CallLog.Calls._ID} IN ($placeholders)",
            chunk.map { it.toString() }.toTypedArray(),
        )
    }
    return deleted
}

/** Entry IDs for a saved widget choice, or null if a saved group no longer exists. */
internal fun idsForChoice(context: Context, choice: String): List<Long>? = when {
    choice == CHOICE_ALL -> queryCallIds(context, "1")
    choice == CHOICE_NONAME -> queryCallIds(context, unnamedSelection())
    choice.startsWith(CHOICE_GROUP_PREFIX) -> {
        val gid = choice.removePrefix(CHOICE_GROUP_PREFIX).toLongOrNull()
        loadGroups(context).firstOrNull { it.id == gid }?.ids
    }
    else -> null
}

/** Human label for a saved choice (for the widget arm toast), or null if it no longer exists. */
internal fun labelForChoice(context: Context, choice: String): String? = when {
    choice == CHOICE_ALL -> context.getString(R.string.choice_all_label)
    choice == CHOICE_NONAME -> context.getString(R.string.choice_noname_label)
    choice.startsWith(CHOICE_GROUP_PREFIX) -> {
        val gid = choice.removePrefix(CHOICE_GROUP_PREFIX).toLongOrNull()
        loadGroups(context).firstOrNull { it.id == gid }
            ?.let { context.getString(R.string.choice_group_label, it.title) }
    }
    else -> null
}

package com.omamoripet.shared.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement

/** [lossy] が true のとき、保存されていた内容の一部または全部が読めていない。 */
data class StoredList<T>(val items: List<T>, val lossy: Boolean)

/** 1件が読めなくても残りを失わないよう、要素ごとに復元する。 */
inline fun <reified T> decodeStoredList(raw: String?): StoredList<T> {
    if (raw == null) return StoredList(emptyList(), lossy = false)
    val array = runCatching { OmamoriJson.codec.parseToJsonElement(raw) as JsonArray }.getOrNull()
        ?: return StoredList(emptyList(), lossy = true)
    val items = array.mapNotNull { element ->
        runCatching { OmamoriJson.codec.decodeFromJsonElement<T>(element) }.getOrNull()
    }
    return StoredList(items, lossy = items.size != array.size)
}

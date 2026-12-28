package com.walker.walkercapsule.data.config

// Walker Capsule makes no network requests of its own: the upstream
// community-config fetch from sameerasw.com is disabled here (fetch
// always returns null). BROWSE_URL remains for the user-launched
// browser link from the gallery sheet.
object ConfigGallery {
    private const val BASE_URL = "https://sameerasw.com/essentials/configs"
    const val BROWSE_URL = "$BASE_URL?feature=Island"

    private const val MAX_ID_LENGTH = 64
    private val idPattern = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

    fun isValidId(id: String): Boolean = id.length <= MAX_ID_LENGTH && idPattern.matches(id)

    suspend fun fetch(id: String): String? = null
}

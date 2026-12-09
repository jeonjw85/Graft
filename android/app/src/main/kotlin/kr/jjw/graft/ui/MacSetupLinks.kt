package kr.jjw.graft.ui

/**
 * Where a phone-only user is sent to get the Mac half of Graft.
 *
 * The Android app cannot do anything on its own, so these links are part of the product, not just
 * the README. Keeping them in one object stops the two screens from drifting apart.
 */
object MacSetupLinks {
    const val Releases = "https://github.com/jeonjw85/Graft/releases/latest"

    /** The guide page matching the phone's language, with English as the fallback. */
    fun guideUrl(languageTag: String): String {
        val name = if (languageTag.startsWith("ko", ignoreCase = true)) "mac-setup.ko.md" else "mac-setup.md"
        return "https://github.com/jeonjw85/Graft/blob/main/docs/$name"
    }
}

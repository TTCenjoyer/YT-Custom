package pl.ttc.spokojny

data class ReleaseVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<ReleaseVersion> {
    override fun compareTo(other: ReleaseVersion): Int =
        compareValuesBy(this, other, ReleaseVersion::major, ReleaseVersion::minor, ReleaseVersion::patch)

    override fun toString() = "$major.$minor.$patch"

    companion object {
        fun parse(value: String): ReleaseVersion? {
            val match = Regex("^v?(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})$").matchEntire(value) ?: return null
            return ReleaseVersion(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
        }
    }
}

fun trustedUpdateUrl(value: String): Boolean {
    val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return false
    return uri.scheme == "https" && uri.host == "github.com" && uri.rawUserInfo == null &&
        uri.port == -1 && uri.path.startsWith("/TTCenjoyer/YT-Custom/releases/download/") &&
        uri.path.endsWith(".apk")
}

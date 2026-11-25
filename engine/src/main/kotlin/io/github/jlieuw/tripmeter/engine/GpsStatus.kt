package io.github.jlieuw.tripmeter.engine

enum class GpsStatus { READY, WEAK, NONE }

enum class LocationStatus { DISABLED, NOT_ASKED, DENIED, REDUCED, SEARCHING, UNAVAILABLE, OK, POOR }

fun gpsStatusOf(locationAvailable: Boolean, accuracyM: Double?, speedMps: Double?, fixAgeMs: Long?): GpsStatus {
    if (!locationAvailable || accuracyM == null || fixAgeMs == null) return GpsStatus.NONE
    val good = accuracyM <= 10.0
    if ((speedMps ?: 0.0) < 1.0) return if (good) GpsStatus.READY else GpsStatus.WEAK
    return when {
        fixAgeMs > 10_000 -> GpsStatus.NONE
        good && fixAgeMs <= 3_000 -> GpsStatus.READY
        else -> GpsStatus.WEAK
    }
}

fun liveLocationStatus(permission: LocationStatus?, accuracyM: Double?, speedMps: Double?, fixAgeMs: Long?): LocationStatus {
    if (permission != null) return permission
    if (accuracyM == null || fixAgeMs == null) return LocationStatus.SEARCHING
    if ((speedMps ?: 0.0) >= 1.0 && fixAgeMs > 10_000) return LocationStatus.UNAVAILABLE
    return if (accuracyM < 30.0) LocationStatus.OK else LocationStatus.POOR
}

import Darwin

/// The app's monotonic clock in milliseconds, the `nowMs` the engine expects.
///
/// `CLOCK_MONOTONIC_RAW` keeps counting while the device sleeps, so elapsed trip time stays right
/// when the phone is locked mid-trip. (`systemUptime` / `CLOCK_UPTIME_RAW` would stop during sleep.)
enum Clock {
    static func nowMs() -> Int64 {
        Int64(clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW) / 1_000_000)
    }
}

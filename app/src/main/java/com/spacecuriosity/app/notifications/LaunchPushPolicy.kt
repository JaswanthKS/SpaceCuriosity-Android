package com.spacecuriosity.app.notifications

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Launch alerts are sent by the SpaceCuriosity launch notifier on AWS as FCM data messages
 * (see spacecuriosity-site infra/aws/lambda/launch_notifier.py). These pure rules turn a
 * message into notification text, using the real time left when the message arrives.
 */
internal data class LaunchPush(
    val type: String,
    val stage: String,
    val launchId: String,
    val title: String,
    val provider: String,
    val launchAtMillis: Long,
    val previousLaunchAtMillis: Long?,
    val precision: String,
    val status: String,
    val url: String
)

internal object LaunchPushPolicy {
    const val TYPE_REMINDER = "launch_reminder"
    const val TYPE_MOVED = "launch_moved"
    const val TYPE_TEST = "launch_test"
    private const val SITE_ORIGIN = "https://www.spacecuriosity.com/"
    private const val LATE_LIMIT_MILLIS = 30 * 60 * 1000L

    fun isLaunchMessage(data: Map<String, String>): Boolean = data["type"]?.startsWith("launch_") == true

    fun parse(data: Map<String, String>): LaunchPush? {
        val type = data["type"] ?: return null
        if (type !in setOf(TYPE_REMINDER, TYPE_MOVED, TYPE_TEST)) return null
        val launchAt = data["launch_at_ms"]?.toLongOrNull() ?: 0L
        if (type != TYPE_TEST && (launchAt <= 0L || data["title"].isNullOrBlank())) return null
        return LaunchPush(
            type = type,
            stage = data["stage"].orEmpty(),
            launchId = data["launch_id"].orEmpty(),
            title = data["title"].orEmpty().take(200),
            provider = data["provider"].orEmpty().take(120),
            launchAtMillis = launchAt,
            previousLaunchAtMillis = data["previous_launch_at_ms"]?.toLongOrNull(),
            precision = data["precision"].orEmpty(),
            status = data["status"].orEmpty().ifBlank { "Not reported" }.take(80),
            url = data["url"]?.takeIf { it.startsWith(SITE_ORIGIN) } ?: "${SITE_ORIGIN}launch-schedule/"
        )
    }

    /** Hour-precision times come from the provider rounded to the hour; the real time may differ. */
    fun isApproximate(push: LaunchPush): Boolean = push.precision == "hour"

    /** Drops a message that arrives long after its launch time. */
    fun shouldShow(push: LaunchPush, nowMillis: Long): Boolean =
        push.type == TYPE_TEST || nowMillis - push.launchAtMillis <= LATE_LIMIT_MILLIS

    fun headline(push: LaunchPush, nowMillis: Long): String {
        val remaining = push.launchAtMillis - nowMillis
        return when {
            push.type == TYPE_TEST -> "Test launch alert"
            push.type == TYPE_MOVED -> "New launch time"
            push.stage == "liftoff" || remaining <= 30_000L -> if (isApproximate(push)) "Launch expected now" else "Launch time"
            isApproximate(push) -> "Launch in about ${timeLeftLabel(remaining)}"
            else -> "Launch in ${timeLeftLabel(remaining)}"
        }
    }

    /** formatTime receives the time and whether to say "around" instead of "at". */
    fun body(push: LaunchPush, nowMillis: Long, formatTime: (Long, Boolean) -> String): String {
        val around = isApproximate(push)
        val name = if (push.provider.isNotBlank() && !push.title.contains(push.provider)) "${push.title} (${push.provider})" else push.title
        val remaining = push.launchAtMillis - nowMillis
        return when {
            push.type == TYPE_TEST -> "Launch alerts from SpaceCuriosity reach this phone."
            push.type == TYPE_MOVED -> {
                val was = push.previousLaunchAtMillis?.let { " (was ${formatTime(it, false)})" }.orEmpty()
                "$name now lifts off ${formatTime(push.launchAtMillis, around)}$was. Status: ${push.status}."
            }
            push.stage == "liftoff" || remaining <= 30_000L ->
                if (around) "$name is expected to lift off around now. The exact time isn't published. Status: ${push.status}."
                else "$name is scheduled to lift off now. Status: ${push.status}."
            else -> "$name lifts off ${formatTime(push.launchAtMillis, around)}. Status: ${push.status}."
        }
    }

    /** "24 hours", "1 hour", "10 minutes", "1 minute", or the real time left for a late message. */
    fun timeLeftLabel(remainingMillis: Long): String {
        val totalMinutes = ((remainingMillis + 30_000L) / 60_000L).coerceAtLeast(1L)
        if (totalMinutes < 60) return plural(totalMinutes, "minute")
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            minutes == 0L -> plural(hours, "hour")
            hours >= 6 -> plural(if (minutes >= 30) hours + 1 else hours, "hour")
            else -> "${plural(hours, "hour")} ${plural(minutes, "minute")}"
        }
    }

    /** "today at 9:00 AM", "tomorrow around 6:25 PM", "Fri, Dec 11 at 9:00 AM". */
    fun formatWhen(
        millis: Long,
        nowMillis: Long,
        around: Boolean = false,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val date = Instant.ofEpochMilli(millis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val time = (if (around) "around " else "at ") + DateTimeFormatter.ofPattern("h:mm a", locale).format(date)
        return when (date.toLocalDate()) {
            today -> "today $time"
            today.plusDays(1) -> "tomorrow $time"
            today.minusDays(1) -> "yesterday $time"
            else -> DateTimeFormatter.ofPattern("EEE, MMM d", locale).format(date) + " $time"
        }
    }

    private fun plural(value: Long, unit: String) = if (value == 1L) "1 $unit" else "$value ${unit}s"
}

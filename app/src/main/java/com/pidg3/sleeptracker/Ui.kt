package com.pidg3.sleeptracker

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.format.DateTimeFormatter

private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE d")

/** Right-hand edge of the nightly bars. Longer nights fill the bar. */
private val BAR_MAX: Duration = Duration.ofHours(10)

/** The app is always dark, so the clock and navigation icons must be light even in light mode. */
fun ComponentActivity.darkEdgeToEdge() = enableEdgeToEdge(
    statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
)

@Composable
fun SleepTheme(content: @Composable () -> Unit) {
    val background = colorResource(R.color.background)
    val ink = colorResource(R.color.ink)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = colorResource(R.color.moon),
            onPrimary = background,
            background = background,
            onBackground = ink,
            surface = background,
            onSurface = ink,
            onSurfaceVariant = colorResource(R.color.ink_muted),
        ),
    ) {
        Surface(Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun MessageScreen(
    title: String,
    body: String? = null,
    action: Pair<String, () -> Unit>? = null,
    secondAction: Pair<String, () -> Unit>? = null,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        body?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        action?.let { (label, onClick) -> Button(onClick) { Text(label) } }
        secondAction?.let { (label, onClick) -> TextButton(onClick) { Text(label) } }
    }
}

@Composable
fun StatsScreen(
    stats: SleepStats,
    notice: String?,
    openOura: () -> Unit,
    /** Null if access to older data is already allowed, or this phone doesn't offer it. */
    allowHistory: (() -> Unit)?,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Text("$GOAL_YEAR average", color = muted)
        Text(
            stats.yearAverage?.pretty() ?: "No nights yet",
            fontSize = if (stats.yearAverage == null) 36.sp else 64.sp,
            lineHeight = 72.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(goalLine(stats))
        if (stats.yearNights > 0) {
            Spacer(Modifier.height(4.dp))
            Text(nightsLine(stats), color = muted, style = MaterialTheme.typography.bodyMedium)
        }

        SectionDivider()
        AverageRow("${GOAL_YEAR - 1} average", stats.previousYearAverage)
        Text(
            when (stats.previousYearNights) {
                0 -> "No nights from ${GOAL_YEAR - 1} in Health Connect"
                1 -> "1 night recorded"
                else -> "${stats.previousYearNights} nights recorded"
            },
            color = muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        allowHistory?.let {
            Text(
                "Only the last 30 days are shared. Allow past data to fill in the rest of ${GOAL_YEAR - 1}.",
                Modifier.padding(top = 12.dp),
            )
            Button(it, Modifier.padding(top = 12.dp)) { Text("Allow past data") }
        }

        SectionDivider()
        AverageRow("Last 7 days", stats.weekAverage)
        Spacer(Modifier.height(16.dp))
        stats.week.forEach { NightRow(it) }
        Text(
            "The line marks 8 hours. Time asleep only, naps included.",
            Modifier.padding(top = 8.dp),
            color = muted,
            style = MaterialTheme.typography.bodySmall,
        )

        val message = notice
            ?: if (stats.lastNightMissing) "Last night isn't here yet. Open Oura to sync it." else null
        message?.let {
            Spacer(Modifier.height(32.dp))
            Text(it)
            Button(openOura, Modifier.padding(top = 12.dp)) { Text("Open Oura") }
        }
    }
}

@Composable
private fun SectionDivider() =
    HorizontalDivider(
        Modifier.padding(vertical = 24.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
    )

@Composable
private fun AverageRow(label: String, average: Duration?) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            Modifier.weight(1f).alignByBaseline(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            average?.pretty() ?: "–",
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun goalLine(stats: SleepStats): String {
    val average = stats.yearAverage ?: return "Goal: ${GOAL.toHours()}h a night"
    val gap = average - GOAL
    // Averages are shown in whole minutes, rounded down, so compare them the same way.
    val minutes = average.toMinutes() - GOAL.toMinutes()
    return when {
        gap.isNegative -> "${Duration.ofMinutes(-minutes).short()} a night short of 8h"
        minutes == 0L -> "Right on your 8h goal"
        else -> "${Duration.ofMinutes(minutes).short()} a night over your 8h goal"
    }
}

private fun nightsLine(stats: SleepStats): String {
    val nights = "${stats.yearNights} ${if (stats.yearNights == 1) "night" else "nights"}"
    val missing = if (stats.yearMissing > 0) ", ${stats.yearMissing} not recorded" else ""
    val needed = stats.neededAverage
        ?.takeIf { stats.balance.isNegative }
        // Rounded up, so that sleeping this much really is enough.
        ?.let { ". Average ${it.plusSeconds(59).pretty()} from here to finish on 8h" }
        .orEmpty()
    return nights + missing + needed
}

private fun Duration.short() = if (toHours() == 0L) "${toMinutes()}m" else pretty()

@Composable
private fun NightRow(night: Night) {
    val line = MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            night.day.format(DAY_FORMAT),
            Modifier.width(64.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier
                .weight(1f)
                .height(36.dp)
                .drawWithContent {
                    drawContent()
                    val x = size.width * (GOAL.toMinutes().toFloat() / BAR_MAX.toMinutes())
                    drawLine(line.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            night.asleep?.let {
                Box(
                    Modifier
                        .fillMaxWidth((it.toMinutes().toFloat() / BAR_MAX.toMinutes()).coerceIn(0f, 1f))
                        .height(14.dp)
                        .background(
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp),
                        ),
                )
            }
        }
        Text(
            night.asleep?.pretty() ?: "–",
            Modifier.width(72.dp),
            textAlign = TextAlign.End,
        )
    }
}

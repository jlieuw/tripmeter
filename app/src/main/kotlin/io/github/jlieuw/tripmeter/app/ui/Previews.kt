package io.github.jlieuw.tripmeter.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.jlieuw.tripmeter.app.ui.modes.AverageSpeedMode
import io.github.jlieuw.tripmeter.app.ui.modes.LiaisonMode
import io.github.jlieuw.tripmeter.app.ui.modes.LiaisonUi
import io.github.jlieuw.tripmeter.app.ui.modes.TripUi
import io.github.jlieuw.tripmeter.app.ui.modes.TripmeterMode
import io.github.jlieuw.tripmeter.app.ui.theme.TripmeterTheme

private val t1 = TripUi("Trip 1", "12.34", "km", hint = "Lang drukken om te resetten")
private val t2 = TripUi("Trip 2", "105.07", "km", paused = true, reversed = true)
private val liaison = LiaisonUi("10:15", "1h 5m 30s", "11:20:30", "12:34", countdownSet = true, recommended = "62.5",
    idealDistance = "30.00", idealDistanceUnit = "km", schedule = "OP TIJD", scheduleDetail = "0:38 te vroeg", scheduleOff = false,
)

private const val PORTRAIT = "spec:width=411dp,height=891dp"
private const val LANDSCAPE = "spec:width=891dp,height=411dp"

@Composable
private fun Tripmeter() = TripmeterTheme { TripmeterMode(t1, t2, "87.4", "km/u") }

@Composable
private fun Average() = TripmeterTheme { AverageSpeedMode(t1, t2, "52.3", "87.4", "km/u") }

@Composable
private fun Liaison() = TripmeterTheme { LiaisonMode(liaison, t1, t2, "52.3", "87.4", "km/u", {}) }

@Composable
private fun LiaisonPenalty() = TripmeterTheme {
    LiaisonMode(liaison.copy(schedule = "10 VROEG", scheduleDetail = "9:42 te vroeg", scheduleOff = true), t1, t2, "52.3", "87.4", "km/u", {})
}

@Preview(name = "Tripmeter portrait", device = PORTRAIT, showBackground = true)
@Composable
fun TripmeterPortraitPreview() = Tripmeter()

@Preview(name = "Tripmeter landscape", device = LANDSCAPE, showBackground = true)
@Composable
fun TripmeterLandscapePreview() = Tripmeter()

@Preview(name = "Average portrait", device = PORTRAIT, showBackground = true)
@Composable
fun AveragePortraitPreview() = Average()

@Preview(name = "Average landscape", device = LANDSCAPE, showBackground = true)
@Composable
fun AverageLandscapePreview() = Average()

@Preview(name = "Liaison portrait", device = PORTRAIT, showBackground = true)
@Composable
fun LiaisonPortraitPreview() = Liaison()

@Preview(name = "Liaison landscape", device = LANDSCAPE, showBackground = true)
@Composable
fun LiaisonLandscapePreview() = Liaison()

@Preview(name = "Liaison penalty portrait", device = PORTRAIT, showBackground = true)
@Composable
private fun LiaisonPenaltyPortrait() = LiaisonPenalty()

@Preview(name = "Liaison penalty landscape", device = LANDSCAPE, showBackground = true)
@Composable
private fun LiaisonPenaltyLandscape() = LiaisonPenalty()

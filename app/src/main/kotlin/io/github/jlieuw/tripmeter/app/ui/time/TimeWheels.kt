package io.github.jlieuw.tripmeter.app.ui.time

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged

private val ItemHeight = 56.dp

/** Virtual length of every wheel: the range repeats, so scrolling wraps (59 → 00 → 01). */
internal const val WHEEL_ITEM_COUNT = 120_000

/** Virtual index of [value] in a block near the middle, so the wheel can turn many times both ways. */
internal fun wheelStartIndex(value: Int, range: IntRange): Int {
    val count = range.last - range.first + 1
    val middle = WHEEL_ITEM_COUNT / 2
    return middle - middle % count + (value.coerceIn(range) - range.first)
}

/** Value shown at virtual [index]. */
internal fun wheelValueAt(index: Int, range: IntRange): Int =
    range.first + Math.floorMod(index, range.last - range.first + 1)

/** Vertical snapping number wheel that wraps around; the centre of three visible rows is the selection. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumberWheel(
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    format: String = "%02d",
) {
    // The top visible row is one above the selected (centre) row.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = wheelStartIndex(value, range) - 1)
    val selectedIndex by remember {
        derivedStateOf {
            val half = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.div(2) ?: Int.MAX_VALUE
            state.firstVisibleItemIndex + 1 + if (state.firstVisibleItemScrollOffset > half) 1 else 0
        }
    }
    val onChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { wheelValueAt(selectedIndex, range) }.distinctUntilChanged().collect { onChange(it) }
    }
    Box(modifier.height(ItemHeight * 3), contentAlignment = Alignment.Center) {
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(WHEEL_ITEM_COUNT) { i ->
                val n = wheelValueAt(i, range)
                Box(Modifier.height(ItemHeight).width(72.dp), contentAlignment = Alignment.Center) {
                    val selected = i == selectedIndex
                    Text(
                        format.format(n),
                        fontFamily = FontFamily.Monospace,
                        fontSize = if (selected) 36.sp else 26.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        color = if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WheelRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
private fun Colon() = Text(":", fontSize = 32.sp, fontWeight = FontWeight.Bold)

/** HH : MM : SS wheels (00-23 / 00-59 / 00-59). */
@Composable
fun HmsWheels(h: Int, m: Int, s: Int, onChange: (h: Int, m: Int, s: Int) -> Unit) {
    var ch by remember { mutableIntStateOf(h) }
    var cm by remember { mutableIntStateOf(m) }
    var cs by remember { mutableIntStateOf(s) }
    WheelRow {
        NumberWheel(0..23, h, { ch = it; onChange(ch, cm, cs) })
        Colon()
        NumberWheel(0..59, m, { cm = it; onChange(ch, cm, cs) })
        Colon()
        NumberWheel(0..59, s, { cs = it; onChange(ch, cm, cs) })
    }
}

/** HH : MM wheels (00-23 / 00-59). */
@Composable
fun HmWheels(h: Int, m: Int, onChange: (h: Int, m: Int) -> Unit) {
    var ch by remember { mutableIntStateOf(h) }
    var cm by remember { mutableIntStateOf(m) }
    WheelRow {
        NumberWheel(0..23, h, { ch = it; onChange(ch, cm) })
        Colon()
        NumberWheel(0..59, m, { cm = it; onChange(ch, cm) })
    }
}

/** Duration wheels: hours 0-23 (unpadded), minutes and seconds 00-59. */
@Composable
fun DurationWheels(h: Int, m: Int, s: Int, onChange: (h: Int, m: Int, s: Int) -> Unit) {
    var ch by remember { mutableIntStateOf(h) }
    var cm by remember { mutableIntStateOf(m) }
    var cs by remember { mutableIntStateOf(s) }
    WheelRow {
        NumberWheel(0..23, h, { ch = it; onChange(ch, cm, cs) }, format = "%d")
        Text("h", fontSize = 20.sp)
        NumberWheel(0..59, m, { cm = it; onChange(ch, cm, cs) })
        Text("m", fontSize = 20.sp)
        NumberWheel(0..59, s, { cs = it; onChange(ch, cm, cs) })
        Text("s", fontSize = 20.sp)
    }
}

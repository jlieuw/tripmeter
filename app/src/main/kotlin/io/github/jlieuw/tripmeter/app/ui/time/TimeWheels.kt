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
import androidx.compose.foundation.lazy.itemsIndexed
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

/** Vertical snapping number wheel; the centre of three visible rows is the selection. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumberWheel(
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    format: String = "%02d",
) {
    val count = range.last - range.first + 1
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (value - range.first).coerceIn(0, count - 1))
    val selectedIndex by remember {
        derivedStateOf {
            val half = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.div(2) ?: Int.MAX_VALUE
            (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > half) 1 else 0)
                .coerceIn(0, count - 1)
        }
    }
    val onChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { selectedIndex }.distinctUntilChanged().collect { onChange(range.first + it) }
    }
    Box(modifier.height(ItemHeight * 3), contentAlignment = Alignment.Center) {
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { Box(Modifier.height(ItemHeight)) }
            itemsIndexed((range.first..range.last).toList()) { i, n ->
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
            item { Box(Modifier.height(ItemHeight)) }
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

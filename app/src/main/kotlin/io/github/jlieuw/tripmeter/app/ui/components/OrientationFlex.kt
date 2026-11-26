package io.github.jlieuw.tripmeter.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Stacks [first] over [second] when the area is taller than wide, otherwise places them side by side, with a thin line between. */
@Composable
fun OrientationFlex(
    modifier: Modifier = Modifier,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier) {
        if (maxHeight > maxWidth) {
            Column(Modifier.fillMaxSize()) {
                first(Modifier.weight(1f).fillMaxSize())
                HLine()
                second(Modifier.weight(1f).fillMaxSize())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                first(Modifier.weight(1f).fillMaxSize())
                VLine()
                second(Modifier.weight(1f).fillMaxSize())
            }
        }
    }
}

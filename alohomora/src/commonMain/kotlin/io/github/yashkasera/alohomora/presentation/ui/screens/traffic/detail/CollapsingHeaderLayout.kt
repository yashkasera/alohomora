package io.github.yashkasera.alohomora.presentation.ui.screens.traffic.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch

// The body is a lazy list, so it cannot sit in a scrolling page at its full length. It gets the
// page's height instead, and scrolling it up first pushes the header off the top.
@Composable
internal fun CollapsingHeaderLayout(
    modifier: Modifier = Modifier,
    header: @Composable ColumnScope.() -> Unit,
    body: @Composable () -> Unit,
) {
    val page = rememberScrollState()
    val scope = rememberCoroutineScope()
    val collapseFirst = remember(page) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (available.y < 0) Offset(0f, -page.dispatchRawDelta(-available.y)) else Offset.Zero
        }
    }
    BoxWithConstraints(modifier) {
        val viewport = maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .nestedScroll(collapseFirst)
                .verticalScroll(page),
        ) {
            header()
            // Searching the body gives it the whole page, with the keyboard up.
            Box(
                Modifier
                    .heightIn(max = viewport)
                    .onFocusChanged { if (it.hasFocus) scope.launch { page.animateScrollTo(page.maxValue) } },
            ) {
                body()
            }
        }
    }
}

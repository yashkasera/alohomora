package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import io.github.yashkasera.alohomora.ui.theme.dimens
import kotlinx.coroutines.launch

// The body is a lazy list, so it cannot sit in a scrolling page at its full length. It gets the
// page's height instead, and scrolling it up first pushes the header off the top.
@Composable
fun CollapsingHeaderLayout(
    modifier: Modifier = Modifier,
    header: @Composable ColumnScope.() -> Unit,
    body: @Composable (expandBody: () -> Unit) -> Unit,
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
            // Only search expands the body. A click that starts a text selection focuses the body,
            // and letting that scroll the page moved the rows under the cursor.
            val expandBody: () -> Unit = { scope.launch { page.animateScrollTo(page.maxValue) } }
            // The gap is inside the viewport height, so it stays under the tabs once the header is gone.
            Box(
                Modifier
                    .heightIn(max = viewport)
                    .padding(top = MaterialTheme.dimens.margin.md)
                    .then(KeepPageStill),
            ) {
                body(expandBody)
            }
        }
    }
}

private object KeepPageStill : ModifierNodeElement<KeepPageStillNode>() {
    override fun create() = KeepPageStillNode()
    override fun update(node: KeepPageStillNode) = Unit
    override fun hashCode(): Int = 0
    override fun equals(other: Any?): Boolean = other === this
}

private class KeepPageStillNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = Unit
}

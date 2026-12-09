package io.github.yashkasera.alohomora.presentation.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import platform.UIKit.UIModalPresentationAutomatic
import platform.UIKit.UIModalPresentationFormSheet
import platform.UIKit.UIModalPresentationPageSheet
import platform.UIKit.UIViewController

// A sheet starts below the status bar, but a host that puts the console in one with
// `.ignoresSafeArea()` still hands Compose the window's top inset, a status bar's worth of blank space.
@Composable
internal actual fun hostConsumedInsets(): WindowInsets {
    val controller = LocalUIViewController.current
    val top = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    return remember(controller, top) { SheetTopInsets(controller, top) }
}

// Read at layout rather than composition: the controller is only attached to its presenter by then.
private class SheetTopInsets(
    private val controller: UIViewController,
    private val top: WindowInsets,
) : WindowInsets {
    // Leaves room under the sheet's grabber, which UIKit draws over the content.
    override fun getTop(density: Density): Int =
        if (controller.isInSheet()) {
            (top.getTop(density) - with(density) { GRABBER_CLEARANCE.roundToPx() }).coerceAtLeast(0)
        } else {
            0
        }
    override fun getBottom(density: Density): Int = 0
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int = 0
    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int = 0
}

private val GRABBER_CLEARANCE = 12.dp

private fun UIViewController.isInSheet(): Boolean {
    var root = this
    while (true) root = root.parentViewController ?: break
    if (root.presentingViewController == null) return false
    return root.modalPresentationStyle in setOf(
        UIModalPresentationPageSheet,
        UIModalPresentationFormSheet,
        UIModalPresentationAutomatic,
    )
}

@Composable
internal actual fun Modifier.dismissKeyboardOnTapOutside(): Modifier {
    val focusManager = LocalFocusManager.current
    return pointerInput(focusManager) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            if (down.isConsumed) return@awaitEachGesture
            val up = waitForUpOrCancellation(PointerEventPass.Final) ?: return@awaitEachGesture
            if (!up.isConsumed) focusManager.clearFocus()
        }
    }
}

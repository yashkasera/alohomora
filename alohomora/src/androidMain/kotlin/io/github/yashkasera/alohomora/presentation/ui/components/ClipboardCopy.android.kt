package io.github.yashkasera.alohomora.presentation.ui.components

import android.os.Build

internal actual val systemConfirmsCopy: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

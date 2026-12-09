package io.github.yashkasera.alohomora.presentation.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.icons.Copy
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.theme.dimens

@Composable
internal fun CopyIconButton(
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AlohomoraIconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Copy,
            contentDescription = description,
            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
        )
    }
}

package io.github.yashkasera.alohomora.presentation.ui.screens.error.list

import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import io.github.yashkasera.alohomora.common.countLabel
import io.github.yashkasera.alohomora.common.exceptionMessage
import io.github.yashkasera.alohomora.common.groupedByCause
import io.github.yashkasera.alohomora.common.ErrorGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.exceptionTypeName
import io.github.yashkasera.alohomora.presentation.ui.components.ClearAllAction
import io.github.yashkasera.alohomora.presentation.ui.components.LoadMoreNearEnd
import io.github.yashkasera.alohomora.ui.components.AlohomoraCard
import io.github.yashkasera.alohomora.ui.components.AlohomoraCardDefaults
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraSearchTextField
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.EmptyState
import io.github.yashkasera.alohomora.ui.components.ScrollToTopButton
import io.github.yashkasera.alohomora.ui.components.fabClearanceItem
import io.github.yashkasera.alohomora.ui.components.rememberViewedStateColors
import io.github.yashkasera.alohomora.ui.icons.AlertTriangle
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens
import org.koin.compose.viewmodel.koinViewModel
import io.github.yashkasera.alohomora.presentation.ui.components.ConsoleScaffold

@Composable
internal fun ErrorScreen(
    onBackClick: () -> Unit,
    onNavigateToError: (errorId: Long) -> Unit,
) {
    val viewModel = koinViewModel<ErrorViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    ConsoleScaffold(
        topBar = {
            AlohomoraTopBar(
                title = "Errors",
                subtitle = if (state.errors.isEmpty()) null else countLabel(state.totalCount, "occurrence").uppercase(),
                navigationIcon = {
                    AlohomoraIconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag(AlohomoraTestTags.Chrome.BACK),
                    ) {
                        Icon(Icons.ArrowLeft, contentDescription = "back")
                    }
                },
                actions = {
                    ClearAllAction(
                        noun = "errors",
                        hasItems = state.errors.isNotEmpty(),
                        onConfirm = { viewModel.clearAllErrors() },
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(),
            ) {
                // No in-content title: the top bar already says "Errors". This screen was
                // the only one repeating its own name, which cost a third of the viewport.
                AlohomoraSearchTextField(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onSearchQueryChange(it) },
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = MaterialTheme.dimens.margin.md)
                        .testTag(AlohomoraTestTags.Chrome.SEARCH),
                )

            }

            if (!state.loaded) {
                // Nothing until the first query answers.
            } else if (state.errors.isEmpty()) {
                EmptyState(
                    icon = Icons.AlertTriangle,
                    title = "No Errors Recorded",
                    subtitle = "Error reports will appear here when exceptions occur",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val listState = rememberLazyListState()
                val groups = remember(state.errors) { state.errors.groupedByCause() }
                LoadMoreNearEnd(listState, onLoadMore = viewModel::loadMore)
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(AlohomoraTestTags.Errors.LIST),
                        contentPadding = PaddingValues(MaterialTheme.dimens.margin.md),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                    ) {
                        items(groups, key = { it.latest.id }) { group ->
                            ErrorListItem(
                                group = group,
                                onClick = {
                                    viewModel.markViewed(group.ids)
                                    onNavigateToError(group.latest.id)
                                },
                                modifier = Modifier.testTag(AlohomoraTestTags.Errors.item(group.latest.id)),
                            )
                        }
                        fabClearanceItem()
                    }
                    ScrollToTopButton(listState)
                }
            }
        }
    }
}

@Composable
private fun ErrorListItem(
    group: ErrorGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = group.latest
    val viewedColors = rememberViewedStateColors(
        isViewed = group.isViewed,
        unviewedContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f),
        unviewedTitleColor = MaterialTheme.colorScheme.error,
    )

    AlohomoraCard(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = AlohomoraCardDefaults.colors(
            containerColor = viewedColors.containerColor.value,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.dimens.margin.md),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(MaterialTheme.dimens.icon.xl)
                    .background(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AlertTriangle,
                    contentDescription = null,
                    modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                    tint = MaterialTheme.colorScheme.error,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = error.exceptionTypeName(),
                        style = MaterialTheme.typography.titleMedium,
                        color = viewedColors.titleColor.value,
                    )
                    if (group.count > 1) {
                        AlohomoraChip(label = "×${group.count}", uppercase = false)
                    }
                    if (group.isFatal) {
                        AlohomoraChip(
                            label = "FATAL",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                error.exceptionMessage()?.let { message ->
                    Spacer(Modifier.height(MaterialTheme.dimens.margin.xs))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(MaterialTheme.dimens.margin.xs))

                Text(
                    text = error.place ?: "Unknown location",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(MaterialTheme.dimens.margin.sm))

                Text(
                    text = DateUtils.format(error.time, DateUtils.Format.MONTH_DAY_TIME),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun errorGroup(
    id: Long,
    reason: String?,
    place: String?,
    time: Long,
    isViewed: Boolean = false,
    isFatal: Boolean = false,
    count: Int = 1,
) = ErrorGroup(
    latest = Error(id = id, reason = reason, place = place, time = time, isViewed = isViewed, isFatal = isFatal),
    ids = listOf(id),
    count = count,
    isViewed = isViewed,
    isFatal = isFatal,
)

@Preview
@Composable
private fun ErrorListItemFatalPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ErrorListItem(
                group = errorGroup(
                    id = 1,
                    reason = "java.lang.NullPointerException: Attempt to invoke method on null reference",
                    place = "com.example.app.MainActivity.onCreate(MainActivity.kt:42)",
                    time = 1724234567000L,
                    isFatal = true,
                    count = 3,
                ),
                onClick = {},
                modifier = Modifier.padding(MaterialTheme.dimens.margin.md),
            )
        }
    }
}

@Preview
@Composable
private fun ErrorListItemNoPlacePreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ErrorListItem(
                group = errorGroup(
                    id = 2,
                    reason = "IllegalStateException: Fragment not attached",
                    place = null,
                    time = 1724234567000L,
                ),
                onClick = {},
                modifier = Modifier.padding(MaterialTheme.dimens.margin.md),
            )
        }
    }
}

@Preview
@Composable
private fun ErrorListItemViewedPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ErrorListItem(
                group = errorGroup(
                    id = 3,
                    reason = "java.lang.NullPointerException: Attempt to invoke method on null reference",
                    place = "com.example.app.UserRepository.fetchUser(UserRepository.kt:88)",
                    time = 1724234567000L,
                    isViewed = true,
                ),
                onClick = {},
                modifier = Modifier.padding(MaterialTheme.dimens.margin.md),
            )
        }
    }
}

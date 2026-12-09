package io.github.yashkasera.alohomora.presentation.ui.screens.githistory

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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.data.model.GitHistoryCommit
import io.github.yashkasera.alohomora.presentation.ui.components.CopyIconButton
import io.github.yashkasera.alohomora.presentation.ui.components.rememberClipboardCopy
import io.github.yashkasera.alohomora.ui.components.AlohomoraCard
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.EmptyState
import io.github.yashkasera.alohomora.ui.components.ScrollToTopButton
import io.github.yashkasera.alohomora.ui.components.fabClearanceItem
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.GitGraph
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens
import org.koin.compose.viewmodel.koinViewModel
import io.github.yashkasera.alohomora.presentation.ui.components.ConsoleScaffold

@Composable
internal fun GitHistoryScreen(
    onBackClick: () -> Unit,
) {
    val viewModel = koinViewModel<GitHistoryViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboardCopy = rememberClipboardCopy()

    ConsoleScaffold(
        snackbarHost = { SnackbarHost(clipboardCopy.snackbarHostState) },
        topBar = {
            AlohomoraTopBar(
                title = "Git History",
                subtitle = "SHOWING LAST ${state.commits.size} COMMITS",
                navigationIcon = {
                    AlohomoraIconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag(AlohomoraTestTags.Chrome.BACK),
                    ) {
                        Icon(Icons.ArrowLeft, contentDescription = "back")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (state.commits.isEmpty() && !state.isLoading) {
                EmptyState(
                    icon = Icons.GitGraph,
                    title = "No Commits Available",
                    subtitle = "Commit history will appear here",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val listState = rememberLazyListState()
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(AlohomoraTestTags.GitHistory.LIST),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                        contentPadding = PaddingValues(MaterialTheme.dimens.margin.md),
                    ) {
                        items(state.commits, key = { it.sha }) { commit ->
                            CommitListItem(
                                commit = commit,
                                onCopySha = { clipboardCopy.copy(commit.sha) },
                                modifier = Modifier.testTag(
                                    AlohomoraTestTags.GitHistory.commit(commit.sha),
                                ),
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
private fun CommitListItem(
    commit: GitHistoryCommit,
    onCopySha: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconTint = MaterialTheme.colorScheme.tertiary

    AlohomoraCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.dimens.margin.lg),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(MaterialTheme.dimens.icon.xl)
                    .background(iconTint.copy(alpha = 0.12f), MaterialShapes.Clover4Leaf.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.GitGraph,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = commit.message,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = commit.sha.take(7),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CopyIconButton(
                            description = "Copy commit hash",
                            onClick = onCopySha,
                            modifier = Modifier.size(MaterialTheme.dimens.icon.standard),
                        )
                    }
                    Text(
                        text = commit.author,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))

                Text(
                    text = DateUtils.format(
                        commit.timestamp,
                        DateUtils.Format.READABLE_DATE_TIME,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview
@Composable
private fun CommitListItemPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            ) {
                CommitListItem(
                    onCopySha = {},
                    commit = GitHistoryCommit(
                        sha = "a1b2c3d4e5f6789",
                        author = "Yash Kasera",
                        message = "feat(cache): add SharedPreferences registration API and write support",
                        timestamp = 1724198400000L,
                    ),
                )
                CommitListItem(
                    onCopySha = {},
                    commit = GitHistoryCommit(
                        sha = "f9e8d7c6b5a4321",
                        author = "Jane Doe",
                        message = "fix: resolve crash on empty database query result",
                        timestamp = 1724112000000L,
                    ),
                )
            }
        }
    }
}

@Preview
@Composable
private fun CommitListItemLongMessagePreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CommitListItem(
                    onCopySha = {},
                commit = GitHistoryCommit(
                    sha = "deadbeef01234567890abcdef",
                    author = "A Very Long Author Name That Should Truncate Gracefully",
                    message = "refactor(auth): migrate from legacy session token storage to encrypted " +
                        "shared preferences with automatic key rotation and backward compatibility shim " +
                        "for pre-v2 sessions that have not yet been upgraded",
                    timestamp = 1724025600000L,
                ),
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
            )
        }
    }
}

package io.github.yashkasera.alohomora.presentation.ui.screens.cache

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.yashkasera.alohomora.common.countLabel
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.epochMillisOrNull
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yashkasera.alohomora.domain.model.CacheEntry
import io.github.yashkasera.alohomora.domain.model.CacheSource
import io.github.yashkasera.alohomora.domain.model.CacheType
import io.github.yashkasera.alohomora.presentation.ui.components.KeyValueDetailsSheet
import io.github.yashkasera.alohomora.presentation.ui.components.NoMatchesState
import io.github.yashkasera.alohomora.ui.components.AlohomoraCard
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraSearchTextField
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.EmptyState
import io.github.yashkasera.alohomora.ui.components.ScrollToTopButton
import io.github.yashkasera.alohomora.ui.components.fabClearanceItem
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.Database
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Key
import io.github.yashkasera.alohomora.ui.icons.RefreshCw
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CacheScreen(
    onBackClick: () -> Unit,
) {
    val viewModel: CacheViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val totalSize = remember(state.entries) { viewModel.getTotalSize() }

    Scaffold(
        topBar = {
            AlohomoraTopBar(
                title = "Cache",
                subtitle = countLabel(state.totalEntries, "key").uppercase(),
                navigationIcon = {
                    AlohomoraIconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag(AlohomoraTestTags.Chrome.BACK),
                    ) {
                        Icon(Icons.ArrowLeft, contentDescription = "Back")
                    }
                },
                actions = {
                    AlohomoraIconButton(onClick = viewModel::refresh) {
                        Icon(
                            imageVector = Icons.RefreshCw,
                            contentDescription = "Refresh",
                            modifier = Modifier.size(MaterialTheme.dimens.icon.standard),
                        )
                    }
                },
            )
        },
        bottomBar = {
            CacheFooter(
                modifier = Modifier
                    .padding(
                        horizontal = MaterialTheme.dimens.margin.lg,
                        vertical = MaterialTheme.dimens.margin.sm,
                    )
                    .testTag(AlohomoraTestTags.Cache.FOOTER),
                totalEntries = state.totalEntries,
                filteredCount = state.filteredCount,
                totalSize = totalSize,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AlohomoraSearchTextField(
                modifier = Modifier
                    .padding(horizontal = MaterialTheme.dimens.margin.md)
                    .testTag(AlohomoraTestTags.Chrome.SEARCH),
                query = state.searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
            )

            if (state.entries.isEmpty() && state.isLoading) {
                // Nothing until the first load answers.
            } else if (state.entries.isEmpty()) {
                EmptyState(
                    icon = Icons.Database,
                    title = "No Preferences Found",
                    subtitle = "Preference stores from your app will appear here",
                )
            } else if (state.filteredEntries.isEmpty()) {
                NoMatchesState(
                    title = "No Matching Keys",
                    onClearFilters = { viewModel.onSearchQueryChange("") },
                )
            } else {
                PreferencesList(entries = state.filteredEntries)
            }
        }
    }
}

@Composable
private fun PreferencesList(
    entries: List<CacheEntry>,
) {
    val listState = rememberLazyListState()
    var openEntry by remember { mutableStateOf<CacheEntry?>(null) }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(AlohomoraTestTags.Cache.LIST),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
            contentPadding = PaddingValues(MaterialTheme.dimens.margin.md),
        ) {
            items(
                items = entries,
                key = { "${it.source.name}_${it.key}" },
            ) { entry ->
                PreferenceItem(
                    entry = entry,
                    onClick = { openEntry = entry },
                    modifier = Modifier.testTag(AlohomoraTestTags.Cache.item(entry.key)),
                )
            }
            fabClearanceItem()
        }
        ScrollToTopButton(listState)
    }
    // A row shows two lines of the value; this is the only place to read or copy all of it.
    openEntry?.let { entry ->
        KeyValueDetailsSheet(
            title = entry.key,
            subtitle = entry.storeName,
            entries = listOf(
                "Value" to if (entry.isEncrypted) "[encrypted]" else entry.value,
                "Type" to entry.type.displayLabel(),
            ),
            onDismiss = { openEntry = null },
        )
    }
}

@Composable
private fun PreferenceItem(
    entry: CacheEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlohomoraCard(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.dimens.margin.lg),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val iconTint = if (entry.isEncrypted) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.primary
            }
            Box(
                modifier = Modifier
                    .size(MaterialTheme.dimens.icon.xl)
                    .background(iconTint.copy(alpha = 0.12f), MaterialShapes.PuffyDiamond.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Key,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = entry.key,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))

                    AlohomoraChip(label = entry.type.displayLabel())
                }

                entry.storeName?.let { store ->
                    Text(
                        text = store,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

                val valueColor = when (entry.type) {
                    CacheType.BOOLEAN -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                val displayValue = if (entry.isEncrypted) {
                    "[encrypted]"
                } else {
                    entry.value
                }

                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = valueColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // A caption, never a replacement: the raw value is what gets edited.
                val asDate = remember(entry.value) {
                    if (entry.isEncrypted) null else epochMillisOrNull(entry.value)
                }
                asDate?.let { millis ->
                    Text(
                        text = DateUtils.format(millis, DateUtils.Format.ISO_DATE_TIME),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CacheFooter(
    modifier: Modifier = Modifier,
    totalEntries: Int,
    filteredCount: Int,
    totalSize: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = MaterialTheme.dimens.margin.md,
                vertical = MaterialTheme.dimens.margin.xs,
            )
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val entriesText = if (filteredCount != totalEntries) {
            "$filteredCount of ${countLabel(totalEntries, "key")} ($totalSize)"
        } else {
            "${countLabel(totalEntries, "key")} ($totalSize)"
        }
        Text(
            text = entriesText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview
@Composable
private fun PreferenceItemPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
            ) {
                PreferenceItem(
                    onClick = {},
                    entry = CacheEntry(
                        key = "user_auth_token",
                        value = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY...",
                        type = CacheType.STRING,
                        source = CacheSource.SHARED_PREFERENCES,
                    ),
                )
                PreferenceItem(
                    onClick = {},
                    entry = CacheEntry(
                        key = "dark_mode_enabled",
                        value = "true",
                        type = CacheType.BOOLEAN,
                        source = CacheSource.SHARED_PREFERENCES,
                    ),
                )
                PreferenceItem(
                    onClick = {},
                    entry = CacheEntry(
                        key = "encrypted_api_key",
                        value = "[encrypted]",
                        type = CacheType.STRING,
                        source = CacheSource.ENCRYPTED_SHARED_PREFERENCES,
                        isEncrypted = true,
                    ),
                )
                PreferenceItem(
                    onClick = {},
                    entry = CacheEntry(
                        key = "launch_count",
                        value = "42",
                        type = CacheType.INT,
                        source = CacheSource.SHARED_PREFERENCES,
                    ),
                )
            }
        }
    }
}

@Preview
@Composable
private fun CacheFooterPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
            ) {
                CacheFooter(
                    modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                    totalEntries = 128,
                    filteredCount = 128,
                    totalSize = "4.2 KB",
                )
                CacheFooter(
                    modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                    totalEntries = 128,
                    filteredCount = 12,
                    totalSize = "4.2 KB",
                )
            }
        }
    }
}


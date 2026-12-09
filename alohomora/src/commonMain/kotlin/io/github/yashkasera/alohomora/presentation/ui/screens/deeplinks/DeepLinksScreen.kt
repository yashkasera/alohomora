package io.github.yashkasera.alohomora.presentation.ui.screens.deeplinks

import io.github.yashkasera.alohomora.common.deeplink.deepLinkOriginLabel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.countLabel
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkOrigin
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit
import io.github.yashkasera.alohomora.ui.components.AlohomoraCard
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilledButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextField
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.ConfirmationBottomSheet
import io.github.yashkasera.alohomora.ui.components.ConfirmationConfig
import io.github.yashkasera.alohomora.ui.components.fabClearanceItem
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Play
import io.github.yashkasera.alohomora.ui.icons.Trash
import io.github.yashkasera.alohomora.ui.icons.X
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens
import org.koin.compose.viewmodel.koinViewModel
import io.github.yashkasera.alohomora.presentation.ui.components.ConsoleScaffold

@Composable
internal fun DeepLinksScreen(onBackClick: () -> Unit) {
    val viewModel = koinViewModel<DeepLinksViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    ConsoleScaffold(
        topBar = {
            AlohomoraTopBar(
                title = "Deep Links",
                subtitle = state.history.takeIf { it.isNotEmpty() }
                    ?.let { countLabel(it.size, "link").uppercase() },
                navigationIcon = {
                    AlohomoraIconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag(AlohomoraTestTags.Chrome.BACK),
                    ) {
                        Icon(Icons.ArrowLeft, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.history.isNotEmpty()) {
                        AlohomoraIconButton(
                            onClick = { viewModel.showClearConfirmation(true) },
                            modifier = Modifier.testTag(AlohomoraTestTags.DeepLinks.CLEAR),
                        ) {
                            Icon(Icons.Trash, contentDescription = "Clear history")
                        }
                    }
                },
            )
        },
    ) { padding ->
        DeepLinksContent(
            state = state,
            onInputChange = viewModel::setInput,
            onOpen = viewModel::open,
            onFill = viewModel::setInput,
            onFillSaved = viewModel::fill,
            onRemove = viewModel::remove,
            modifier = Modifier.padding(padding),
        )
    }

    if (state.showClearConfirmation) {
        ConfirmationBottomSheet(
            config = ConfirmationConfig(
                title = "Clear Deep Link History",
                message = "Removes every link from this app's history, on the desktop too.",
                confirmButtonText = "Clear All",
                dismissButtonText = "Cancel",
                isDestructive = true,
            ),
            onConfirm = viewModel::clearHistory,
            onDismiss = { viewModel.showClearConfirmation(false) },
        )
    }
}

@Composable
private fun DeepLinksContent(
    state: DeepLinksState,
    onInputChange: (String) -> Unit,
    onOpen: (String) -> Unit,
    onFill: (String) -> Unit,
    onFillSaved: (DeepLinkDef) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(AlohomoraTestTags.DeepLinks.LIST),
        contentPadding = PaddingValues(MaterialTheme.dimens.margin.md),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
    ) {
        item(key = "input") {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm)) {
                AlohomoraTextField(
                    value = state.input,
                    onValueChange = onInputChange,
                    placeholder = "app://path?param=value",
                    isError = state.error != null,
                    supportingText = state.error,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { onOpen(state.input) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(AlohomoraTestTags.DeepLinks.INPUT),
                )
                AlohomoraFilledButton(
                    text = "Open",
                    onClick = { onOpen(state.input) },
                    enabled = state.input.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(AlohomoraTestTags.DeepLinks.OPEN),
                )
            }
        }

        if (state.catalog.isNotEmpty()) {
            item(key = "saved_header") { SectionLabel("SAVED ON DESKTOP") }
            items(state.catalog, key = { "saved_${it.id}" }) { def ->
                SavedRow(def = def, onClick = { onFillSaved(def) })
            }
        }

        item(key = "history_header") { SectionLabel("HISTORY") }
        if (state.history.isEmpty()) {
            item(key = "history_empty") {
                Text(
                    text = "Links opened here or from the desktop appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.history, key = { "visit_${it.url}" }) { visit ->
            VisitRow(
                visit = visit,
                onClick = { onFill(visit.url) },
                onOpen = { onOpen(visit.url) },
                onRemove = { onRemove(visit.url) },
            )
        }
        fabClearanceItem()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(top = MaterialTheme.dimens.margin.sm),
    )
}

@Composable
private fun SavedRow(def: DeepLinkDef, onClick: () -> Unit) {
    AlohomoraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(AlohomoraTestTags.DeepLinks.saved(def.id)),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(MaterialTheme.dimens.margin.md),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
            ) {
                Text(
                    text = def.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AlohomoraChip(label = def.module)
            }
            Text(
                text = def.uriTemplate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VisitRow(
    visit: DeepLinkVisit,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    AlohomoraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(AlohomoraTestTags.DeepLinks.visit(visit.url)),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = MaterialTheme.dimens.margin.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = MaterialTheme.dimens.margin.md),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
            ) {
                Text(
                    text = visit.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${DateUtils.format(visit.openedAtMillis, DateUtils.Format.MONTH_DAY_TIME)} · " +
                        deepLinkOriginLabel(visit.origin),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                visit.error?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            AlohomoraIconButton(onClick = onOpen) {
                Icon(
                    Icons.Play,
                    contentDescription = "Open again",
                    modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                )
            }
            AlohomoraIconButton(onClick = onRemove) {
                Icon(
                    Icons.X,
                    contentDescription = "Remove from history",
                    modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                )
            }
        }
    }
}

@Preview
@Composable
private fun DeepLinksContentPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            DeepLinksContent(
                state = DeepLinksState(
                    input = "fampay://kyc/verify",
                    history = listOf(
                        DeepLinkVisit("fampay://home", 1_796_816_069_608L, DeepLinkOrigin.DESKTOP),
                        DeepLinkVisit("fampay://nope", 1_796_816_000_000L, error = "No app handles this link"),
                    ),
                    catalog = listOf(
                        DeepLinkDef("kyc", "KYC verify", "onboarding", uriTemplate = "fampay://kyc/{step}"),
                    ),
                ),
                onInputChange = {},
                onOpen = {},
                onFill = {},
                onFillSaved = {},
                onRemove = {},
            )
        }
    }
}

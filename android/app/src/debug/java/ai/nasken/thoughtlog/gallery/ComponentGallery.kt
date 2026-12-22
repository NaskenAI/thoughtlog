package ai.nasken.thoughtlog.gallery

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.BadgeTone
import ai.nasken.thoughtlog.ui.components.ConfirmationDialog
import ai.nasken.thoughtlog.ui.components.DayHeader
import ai.nasken.thoughtlog.ui.components.EntryCard
import ai.nasken.thoughtlog.ui.components.EntryChooserContent
import ai.nasken.thoughtlog.ui.components.EntryType
import ai.nasken.thoughtlog.ui.components.LabelBadge
import ai.nasken.thoughtlog.ui.components.MoodChip
import ai.nasken.thoughtlog.ui.components.NewEntryButton
import ai.nasken.thoughtlog.ui.components.NoticeBanner
import ai.nasken.thoughtlog.ui.components.NoticeTone
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.components.ThoughtLogBottomBar
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.navigation.TopLevelTab
import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density

/** The two font scales of the gallery: 100%, and 200%, the largest the design doc asks for. */
private const val NORMAL_FONT_SCALE = 1f
private const val LARGE_FONT_SCALE = 2f

/** One part of the gallery: a component in the states worth seeing, under its name. */
internal class GallerySection(@param:StringRes val name: Int, val content: @Composable () -> Unit)

/**
 * Every component of task C1, in the states worth seeing. The gallery screen shows them, and
 * ComponentGalleryTest checks each one in light and dark, at 100% and 200% font.
 */
internal val GALLERY_SECTIONS: List<GallerySection> = listOf(
    GallerySection(R.string.gallery_top_app_bar) {
        Column {
            ThoughtLogTopAppBar(title = stringResource(R.string.journal_title), onHelp = {})
            ThoughtLogTopAppBar(title = stringResource(R.string.help_title), onBack = {})
        }
    },
    GallerySection(R.string.gallery_bottom_bar) {
        Column {
            TopLevelTab.entries.forEach { tab ->
                ThoughtLogBottomBar(selected = tab, onSelect = {})
            }
        }
    },
    GallerySection(R.string.gallery_new_entry_button) {
        FlowRow(
            modifier = Modifier.padding(horizontal = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            NewEntryButton(onClick = {})
            NewEntryButton(onClick = {}, expanded = false)
        }
    },
    GallerySection(R.string.gallery_entry_card) { EntryCards() },
    GallerySection(R.string.gallery_day_header) {
        Column {
            DayHeader(title = stringResource(R.string.day_today), count = 3)
            DayHeader(title = stringResource(R.string.day_yesterday), count = 1)
        }
    },
    GallerySection(R.string.gallery_entry_chooser) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            EntryChooserContent(onWrite = {}, onPhoto = {}, onVoice = {}, onUploadPdf = {})
            EntryChooserContent(onWrite = {})
        }
    },
    GallerySection(R.string.gallery_label_badges) {
        FlowRow(
            modifier = Modifier.padding(horizontal = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            LabelBadge(text = stringResource(R.string.badge_private), icon = R.drawable.ic_lock)
            LabelBadge(
                text = stringResource(R.string.badge_edited_by_you),
                tone = BadgeTone.Author,
            )
            LabelBadge(
                text = stringResource(R.string.badge_added_by_you),
                tone = BadgeTone.Author,
            )
        }
    },
    GallerySection(R.string.gallery_mood_chips) {
        FlowRow(
            modifier = Modifier.padding(horizontal = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            listOf(
                R.string.mood_very_low,
                R.string.mood_low,
                R.string.mood_okay,
                R.string.mood_good,
                R.string.mood_very_good,
            ).forEach { mood ->
                MoodChip(label = stringResource(mood))
            }
        }
    },
    GallerySection(R.string.gallery_notice_banners) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            NoticeBanner(
                text = stringResource(R.string.gallery_notice_offline),
                tone = NoticeTone.Amber,
            )
            NoticeBanner(
                text = stringResource(R.string.gallery_notice_summary_failed),
                actionLabel = stringResource(R.string.gallery_notice_try_again),
                onAction = {},
            )
        }
    },
    GallerySection(R.string.gallery_confirmation_dialog) { DeleteDialogSample() },
)

/**
 * Debug builds only: every component of task C1 on one screen, opened from the "Components"
 * icon. Two switches show it in the dark theme and at 200% font, whatever the phone is set to.
 */
@Composable
fun ComponentGallery(modifier: Modifier = Modifier) {
    var dark by rememberSaveable { mutableStateOf(false) }
    var largeFont by rememberSaveable { mutableStateOf(false) }
    val fontScale = if (largeFont) LARGE_FONT_SCALE else NORMAL_FONT_SCALE
    val density = Density(LocalDensity.current.density, fontScale)
    CompositionLocalProvider(LocalDensity provides density) {
        ThoughtLogTheme(darkTheme = dark) {
            Scaffold(
                modifier = modifier,
                topBar = { ThoughtLogTopAppBar(title = stringResource(R.string.gallery_title)) },
            ) { innerPadding ->
                // The padding is taken from the window insets, so the bars of the sections
                // below do not add the status bar or the navigation bar a second time.
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .consumeWindowInsets(innerPadding),
                    contentPadding = innerPadding,
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    item {
                        Column {
                            SwitchRow(R.string.gallery_dark_theme, dark) { dark = it }
                            SwitchRow(R.string.gallery_large_font, largeFont) { largeFont = it }
                        }
                    }
                    items(GALLERY_SECTIONS) { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            Text(
                                text = stringResource(section.name),
                                modifier = Modifier
                                    .padding(horizontal = Spacing.m)
                                    .semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            section.content()
                        }
                    }
                }
            }
        }
    }
}

/** A label and a switch; the whole row is one toggle, so it is easy to hit and to hear. */
@Composable
private fun SwitchRow(
    @StringRes label: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = Spacing.m),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(label), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Four entry cards: with everything, with a long text, a voice entry, Kannada and English. */
@Composable
private fun EntryCards() {
    val time = stringResource(R.string.gallery_time)
    val short = stringResource(R.string.gallery_preview_short)
    Column(
        modifier = Modifier.padding(horizontal = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.cardGap),
    ) {
        EntryCard(
            type = EntryType.TYPED,
            time = time,
            preview = short,
            onClick = {},
            mood = stringResource(R.string.mood_okay),
            isPrivate = true,
            waitingToUpload = true,
        )
        EntryCard(
            type = EntryType.TYPED,
            time = time,
            preview = stringResource(R.string.gallery_preview_long),
            onClick = {},
        )
        EntryCard(type = EntryType.VOICE, time = time, preview = short, onClick = {})
        EntryCard(
            type = EntryType.TYPED,
            time = time,
            preview = stringResource(R.string.gallery_preview_mixed),
            onClick = {},
        )
    }
}

/**
 * A button that opens the delete dialog, and the dialog's texts below it. The dialog has its
 * own window, so the pictures and the gallery test see its texts here.
 */
@Composable
private fun DeleteDialogSample() {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.gallery_dialog_title)
    val text = stringResource(R.string.gallery_dialog_text)
    val delete = stringResource(R.string.gallery_dialog_delete)
    Column(
        modifier = Modifier.padding(horizontal = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        PrimaryButton(text = stringResource(R.string.gallery_dialog_open), onClick = {
            open = true
        })
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(R.string.dialog_cancel),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = delete,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelLarge,
        )
    }
    if (open) {
        ConfirmationDialog(
            title = title,
            text = text,
            confirmLabel = delete,
            onConfirm = { open = false },
            onDismiss = { open = false },
            destructive = true,
        )
    }
}

package com.application.bibleapp.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.MAX_MEMORY_LEVEL
import com.application.bibleapp.data.model.MemoryStatus
import com.application.bibleapp.data.model.MemoryVerse
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.data.model.showsIntroduction
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.displayDate

/*
 * Today's verse to memorize (#502): its card on the Memorize tab, the card for an empty list, and
 * the page after today's verse in the practice feed.
 */

/**
 * "Today's verse to memorize" on the Memorize tab (#502): the verse, its level and game, whether
 * it's due, the streak, and Play. On primaryContainer, like the banners; its pairs are in
 * ThemePaletteContrastTest. A landscape phone puts Play beside the text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DailyVerseCard(
    verse: MemoryVerse,
    text: String,
    reference: String,
    versionLabel: String,
    game: PracticeGame,
    due: Boolean,
    done: Boolean,
    streakDays: Int,
    onPlay: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val compact = isCompactHeight()
    Surface(
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        val details: @Composable ColumnScope.() -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.memorize_daily_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                if (streakDays > 0) StreakLabel(streakDays)
            }
            if (text.isNotBlank()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                    maxLines = if (compact) 2 else 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(text = "$reference · $versionLabel", style = MaterialTheme.typography.bodyMedium)
            Text(text = dailyLevelLine(verse, game), style = MaterialTheme.typography.titleSmall)
        }
        val state: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (done) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = when {
                        done -> stringResource(R.string.memorize_daily_done)
                        due -> stringResource(R.string.memorize_daily_due)
                        else -> verse.nextReviewAt?.let { stringResource(R.string.memorize_daily_next_review, displayDate(it)) }.orEmpty()
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        val play: @Composable () -> Unit = {
            if (done) {
                // A primary border: outline is too faint on primaryContainer (ThemePaletteContrastTest).
                OutlinedButton(onClick = onPlay, border = BorderStroke(1.dp, colors.primary)) {
                    Text(stringResource(R.string.memorize_daily_play_again))
                }
            } else {
                Button(onClick = onPlay) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = Spacing.sm).size(18.dp))
                    Text(stringResource(R.string.memorize_daily_play))
                }
            }
        }
        if (compact) {
            Row(
                modifier = Modifier.padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    details()
                    state()
                }
                play()
            }
        } else {
            Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                details()
                // The due state beside Play; a FlowRow, so a long translation's button drops
                // below rather than squeezing it.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    state()
                    play()
                }
            }
        }
    }
}

/** "Level 3 of 5 · Unscramble", "New · Read and listen", or "Memorized · Lamp: all words". */
@Composable
private fun dailyLevelLine(verse: MemoryVerse, game: PracticeGame): String {
    val status = when {
        verse.status == MemoryStatus.MEMORIZED -> stringResource(R.string.memorize_status_memorized)
        verse.status == MemoryStatus.NEW && verse.level == 0 -> stringResource(R.string.memorize_status_new)
        else -> stringResource(R.string.practice_level, verse.level.coerceIn(0, MAX_MEMORY_LEVEL), MAX_MEMORY_LEVEL)
    }
    // A passage never practiced opens on "Read and listen" (#479), so that's what it plays first.
    val gameName = stringResource(if (showsIntroduction(verse, game, learn = false)) R.string.practice_game_read else practiceGameName(game))
    return "$status · $gameName"
}

/** The Memorize tab with an empty list (#502): how to add a verse, and Home's verse of the day in one tap. */
@Composable
internal fun DailyVerseEmptyCard(onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                text = stringResource(R.string.memorize_daily_title),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                modifier = Modifier.semantics { heading() }
            )
            Text(text = stringResource(R.string.memorize_daily_empty), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAdd, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.sm).size(18.dp))
                Text(stringResource(R.string.memorize_daily_add_votd))
            }
        }
    }
}

/**
 * The page after today's verse in the daily feed (#502). Once it has passed: that it's done, the
 * streak, where the verse stands now, when tomorrow's is picked, and the next due verse. Before
 * that (swiped up to early): that it isn't done yet, with the way back to it. Either way the rest
 * of the list is a swipe up.
 */
@Composable
internal fun DailyDonePage(
    done: Boolean,
    verse: MemoryVerse?,
    text: String,
    reference: String?,
    streakDays: Int,
    nextReference: String?,
    onBackToToday: () -> Unit,
    onNext: () -> Unit,
    onDone: () -> Unit
) {
    val compact = isCompactHeight()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(if (compact) Spacing.sm else Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (done) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(if (compact) 32.dp else 48.dp)
            )
            Text(
                text = stringResource(R.string.practice_daily_done_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            if (text.isNotBlank() && !compact) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (streakDays > 0) StreakLabel(streakDays)
            if (verse != null && reference != null) {
                val now = remember { System.currentTimeMillis() }
                Text(
                    text = summaryLine(reference, verse, now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = stringResource(R.string.practice_daily_tomorrow),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (nextReference != null) {
                Button(onClick = onNext) { Text(stringResource(R.string.practice_daily_next_verse, nextReference)) }
            } else {
                Button(onClick = onDone) { Text(stringResource(R.string.practice_done)) }
            }
        } else {
            Text(
                text = stringResource(R.string.practice_daily_not_done),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Button(onClick = onBackToToday) { Text(stringResource(R.string.practice_daily_back)) }
        }
        if (nextReference != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.practice_daily_swipe_rest),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.practice_daily_extra),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

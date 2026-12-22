package com.application.bibleapp.components

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Abc
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiObjects
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight

/**
 * What a Memorize game says about itself (#476): [hint], the one line shown above its controls
 * for its first few plays; [steps] and [pass], the "How to play" sheet. One entry per
 * [PracticeGame]: the `when` in [gameHelp] has no else, so a new game doesn't build without one.
 */
class GameHelp(
    val icon: ImageVector,
    @StringRes val hint: Int,
    @ArrayRes val steps: Int,
    @StringRes val pass: Int
)

fun gameHelp(game: PracticeGame): GameHelp = when (game) {
    PracticeGame.READ_AND_LISTEN -> GameHelp(
        Icons.Outlined.Headphones, R.string.practice_read_instructions, R.array.practice_help_read_steps, R.string.practice_help_read_pass
    )
    PracticeGame.FILL_THE_GAPS -> GameHelp(
        Icons.Outlined.Extension, R.string.practice_gaps_instructions, R.array.practice_help_gaps_steps, R.string.practice_help_gaps_pass
    )
    PracticeGame.PUT_IN_ORDER -> GameHelp(
        Icons.Outlined.SwapVert, R.string.practice_order_instructions, R.array.practice_help_order_steps, R.string.practice_help_order_pass
    )
    PracticeGame.UNSCRAMBLE -> GameHelp(
        Icons.Outlined.Shuffle, R.string.practice_unscramble_instructions, R.array.practice_help_unscramble_steps, R.string.practice_help_unscramble_pass
    )
    PracticeGame.FIRST_LETTERS -> GameHelp(
        Icons.Outlined.Abc, R.string.practice_letters_instructions, R.array.practice_help_letters_steps, R.string.practice_help_self_check_pass
    )
    PracticeGame.LAMP -> GameHelp(
        Icons.Outlined.EmojiObjects, R.string.practice_lamp_instructions, R.array.practice_help_lamp_steps, R.string.practice_help_lamp_pass
    )
    PracticeGame.FADING_WORDS -> GameHelp(
        Icons.Outlined.VisibilityOff, R.string.practice_fading_instructions, R.array.practice_help_fading_steps, R.string.practice_help_self_check_pass
    )
    PracticeGame.TYPE_FROM_MEMORY -> GameHelp(
        Icons.Outlined.Keyboard, R.string.practice_type_instructions, R.array.practice_help_type_steps, R.string.practice_help_type_pass
    )
    PracticeGame.WHICH_REFERENCE -> GameHelp(
        Icons.Outlined.Bookmarks, R.string.practice_reference_instructions, R.array.practice_help_reference_steps, R.string.practice_help_reference_pass
    )
}

/**
 * "How to play" for one game (#476), opened from the `?` on every game. It only explains: the
 * game under it keeps its place, and no game has a timer to pause.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HowToPlaySheet(game: PracticeGame, gameName: String, onDismiss: () -> Unit) {
    val help = gameHelp(game)
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl, vertical = Spacing.sm)
                .padding(bottom = if (isCompactHeight()) Spacing.sm else Spacing.xl)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(help.icon, contentDescription = null, tint = colors.primary)
                Text(
                    text = stringResource(R.string.practice_how_to_play, gameName),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primary,
                    modifier = Modifier.semantics { heading() }
                )
            }
            stringArrayResource(help.steps).forEachIndexed { i, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Box(
                        modifier = Modifier.size(28.dp).background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${i + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimaryContainer
                        )
                    }
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(top = Spacing.xs)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(help.pass),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(top = Spacing.xs)
                )
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
                Text(stringResource(R.string.practice_help_close))
            }
        }
    }
}

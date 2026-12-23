package com.application.bibleapp.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.ChapterGap
import com.application.bibleapp.ui.theme.Spacing

/**
 * Under a chapter whose text is short in this version (#538): right after its last verse, where
 * the missing ones would be, and above the translation's credit. Quiet like the credit, since
 * it's about the text rather than something to act on. A chapter the version doesn't have at all
 * (#552) shows only this, under its heading.
 */
@Composable
fun ChapterGapNote(gap: ChapterGap, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = modifier.padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (gap.chapterMissing) NoteLine(stringResource(R.string.reader_chapter_not_in_version), color)
        if (gap.versesMissing) NoteLine(stringResource(R.string.reader_missing_verses), color)
        gap.missingChapter?.let { NoteLine(stringResource(R.string.reader_missing_chapter, it), color) }
    }
}

@Composable
private fun NoteLine(text: String, color: Color) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // Decorative: the sentence says it all.
        Icon(Icons.Outlined.Info, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

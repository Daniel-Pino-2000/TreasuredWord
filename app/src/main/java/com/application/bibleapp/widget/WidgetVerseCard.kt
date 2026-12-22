package com.application.bibleapp.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.color.DynamicThemeColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.application.bibleapp.R

/** The small button at the end of a widget's title row: the daily verse's "Share image" (#256),
 *  the memorize widget's hint toggle (#364). */
internal class WidgetTitleButton(@DrawableRes val icon: Int, val description: String, val onClick: Action)

/** The memorize widget's status chip (#463): "Due today" stands out ([emphasized], in primary),
 *  "Done for today" ([done], with a check), "Next review …" and "Memorized" are quieter. */
internal class WidgetStatusChip(val label: String, val emphasized: Boolean, val done: Boolean)

/** The streak chip (#463): [longLabel] ("6 days in a row") when the row has room, else the
 *  number alone beside the flame, with [longLabel] read out. */
internal class WidgetStreakChip(val days: Int, val longLabel: String)

/** A filled button at the end of the reference row (#463): the memorize widget's Practice. */
internal class WidgetAction(val label: String, @DrawableRes val icon: Int, val onClick: Action)

/**
 * A verse widget's card (#463): the app mark and title row, for the memorize widget a row of
 * status chips, the verse fitted to the widget's size (#272), and the reference with its version
 * label, in the colors of [colors] (#333). Shared by the daily verse widget (#245) and the
 * "Verse to memorize" widget (#364); [fitWidgetVerse] measures this exact layout (its spacing
 * constants are this card's), so change both together.
 */
@Composable
internal fun WidgetVerseCard(
    title: String,
    text: String,
    reference: String,
    versionLabel: String?,
    fontScale: Float,
    colors: WidgetColorSource,
    onClick: Action,
    titleButton: WidgetTitleButton?,
    status: WidgetStatusChip? = null,
    streak: WidgetStreakChip? = null,
    action: WidgetAction? = null
) {
    val size = LocalSize.current
    val context = LocalContext.current
    val autoSize = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    // Measured as the TextView draws it (#272): Android 8+'s XML layout has no font padding.
    val layout = fitWidgetVerse(
        text, size, fontScale, autoSize, StaticLayoutVerseMeasurer(context, includePad = !autoSize),
        hasChips = status != null || streak != null, hasAction = action != null
    )
    val showAction = action != null && layout.showTitle
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .then(
                // Android 12+'s standard widget corners; older launchers draw their own frame.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    GlanceModifier.cornerRadius(android.R.dimen.system_app_widget_background_radius)
                } else {
                    GlanceModifier
                }
            )
            .background(GlanceTheme.colors.primaryContainer)
            // Less at the top with the title row, whose button (#256) is taller than the title:
            // the title still sits where it did, and the verse loses less room.
            .padding(
                start = PADDING_HORIZONTAL,
                end = PADDING_HORIZONTAL,
                top = (if (layout.showTitle) PADDING_TOP_WITH_TITLE_DP else PADDING_VERTICAL_DP).dp,
                bottom = (if (showAction) PADDING_BOTTOM_WITH_ACTION_DP else PADDING_VERTICAL_DP).dp
            )
            .clickable(onClick)
    ) {
        if (layout.showTitle) {
            // The title row carries the button, so it's hidden with the title at the smallest
            // sizes, where there's no room.
            Row(
                modifier = GlanceModifier.fillMaxWidth().height(TITLE_ROW_HEIGHT_DP.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The app mark (#463): the launcher icon's book, as in the notification.
                Image(
                    provider = ImageProvider(R.drawable.ic_notification_daily_verse),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                    modifier = GlanceModifier.size(16.dp)
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = title,
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                if (titleButton != null) {
                    Box(
                        modifier = GlanceModifier
                            .size(TITLE_ROW_HEIGHT_DP.dp)
                            .cornerRadius((TITLE_ROW_HEIGHT_DP / 2).dp)
                            .clickable(titleButton.onClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(titleButton.icon),
                            contentDescription = titleButton.description,
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                            modifier = GlanceModifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(GlanceModifier.height(TITLE_GAP_DP.dp))
        }
        if (layout.showChips) {
            WidgetChipRow(status, streak, size.width.value - 2 * WIDGET_PADDING_HORIZONTAL_DP)
            Spacer(GlanceModifier.height(CHIPS_GAP_DP.dp))
        }
        if (layout.autoSize && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Android 8+: an autosizing TextView, so the launcher sizes the real text to the
            // real room (#272): a short verse grows to fill a big widget, a long one shrinks
            // before it's cut. maxLines lets it end with "…" if the room is less than measured.
            val views = RemoteViews(context.packageName, R.layout.widget_daily_verse_text).apply {
                setTextViewText(R.id.widget_verse_text, layout.text)
                setInt(R.id.widget_verse_text, "setMaxLines", layout.maxLines)
                // The same color as the title and reference, which Glance draws. Always set,
                // never left to the layout: the launcher reuses the view, so a color set for
                // the previous theme would stay (#333). With the wallpaper's colors (Android
                // 12+), the layout's resource, the same system color Glance uses. With the
                // app's theme following the phone on Android 12+, both its light and dark
                // colors, so it switches with the phone as Glance's text does. Otherwise one
                // fixed color: below Android 12 Glance fixes its own (light or dark) too.
                // SDK_INT compared directly, not through a local copy: lint can't follow one
                // and flags these calls as unguarded (#357).
                if (colors is WidgetColorSource.Wallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setColorStateList(R.id.widget_verse_text, "setTextColor", R.color.widget_verse_text)
                } else if (colors is WidgetColorSource.Palette && colors.isDark == null &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ) {
                    setColorInt(
                        R.id.widget_verse_text, "setTextColor",
                        colors.palette.colorScheme(isDark = false).onPrimaryContainer.toArgb(),
                        colors.palette.colorScheme(isDark = true).onPrimaryContainer.toArgb()
                    )
                } else {
                    setTextColor(R.id.widget_verse_text, GlanceTheme.colors.onPrimaryContainer.getColor(context).toArgb())
                }
            }
            AndroidRemoteViews(remoteViews = views, modifier = GlanceModifier.fillMaxWidth().defaultWeight())
        } else {
            // Android 7 has no autosizing in widgets: the largest size that holds the verse.
            Text(
                text = layout.text,
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimaryContainer,
                    fontSize = layout.fontSizeSp.sp,
                    fontFamily = FontFamily.Serif
                ),
                maxLines = layout.maxLines,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight()
            )
        }
        Spacer(GlanceModifier.height(REFERENCE_GAP_DP.dp))
        // The reference on its own line, the version label after it in a lighter weight (#463),
        // and the action at the end. A narrow widget drops the label rather than cut it.
        val rowWidth = size.width.value - 2 * WIDGET_PADDING_HORIZONTAL_DP
        val showLabel = !versionLabel.isNullOrBlank() && reference.isNotBlank() && (!showAction || action == null ||
            textWidthDp(context, reference, 13f, bold = true) + textWidthDp(context, " · $versionLabel", 13f, bold = false) +
            ACTION_GAP_DP + actionWidthDp(context, action.label) <= rowWidth)
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = reference,
                    style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                if (showLabel) {
                    Text(
                        text = " · $versionLabel",
                        style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Normal),
                        maxLines = 1
                    )
                }
            }
            if (showAction && action != null) {
                Spacer(GlanceModifier.width(ACTION_GAP_DP.dp))
                WidgetActionButton(action)
            }
        }
    }
}

/** The status and streak chips (#463), side by side. The streak shortens to its number when the
 *  row is too narrow for both, as in a long-worded translation ([streakFitsInFull]). */
@Composable
private fun WidgetChipRow(status: WidgetStatusChip?, streak: WidgetStreakChip?, widthDp: Float) {
    val context = LocalContext.current
    val statusWidth = status?.let { chipWidthDp(context, it.label, hasIcon = it.done) } ?: 0f
    val fit = if (streak == null) {
        ChipRowFit.STATUS_ONLY
    } else {
        chipRowFit(
            statusWidthDp = statusWidth,
            longStreakWidthDp = chipWidthDp(context, streak.longLabel, hasIcon = true),
            shortStreakWidthDp = chipWidthDp(context, streak.days.toString(), hasIcon = true),
            availableDp = widthDp
        )
    }
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (status != null) {
            val background = if (status.emphasized) GlanceTheme.colors.primary else GlanceTheme.colors.surface
            val content = if (status.emphasized) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurface
            // Too wide even beside the short streak: it takes the room that's left and ends in "…",
            // so the streak still shows.
            val squeezed = fit == ChipRowFit.SQUEEZED || (streak == null && statusWidth > widthDp)
            WidgetChip(background, if (squeezed) GlanceModifier.defaultWeight() else GlanceModifier) {
                if (status.done) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_check),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                        modifier = GlanceModifier.size(CHIP_ICON_DP.dp)
                    )
                    Spacer(GlanceModifier.width(CHIP_ICON_GAP_DP.dp))
                }
                Text(text = status.label, style = TextStyle(color = content, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            }
        }
        if (streak != null) {
            if (status != null) Spacer(GlanceModifier.width(CHIP_SPACING_DP.dp))
            WidgetChip(GlanceTheme.colors.surface, GlanceModifier.semantics { contentDescription = streak.longLabel }) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_streak),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                    modifier = GlanceModifier.size(CHIP_ICON_DP.dp)
                )
                Spacer(GlanceModifier.width(CHIP_ICON_GAP_DP.dp))
                Text(
                    text = if (fit == ChipRowFit.FULL) streak.longLabel else streak.days.toString(),
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
            }
        }
    }
}

/** A pill (#463): a tinted rounded shape behind its content, so it's round below Android 12 too,
 *  where Glance's cornerRadius does nothing. */
@Composable
private fun WidgetChip(color: ColorProvider, modifier: GlanceModifier = GlanceModifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(color))
            .padding(horizontal = CHIP_PADDING_HORIZONTAL_DP.dp, vertical = CHIP_PADDING_VERTICAL_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** The reference row's filled button (#463), primary like the app's own buttons. */
@Composable
private fun WidgetActionButton(action: WidgetAction) {
    Row(
        modifier = GlanceModifier
            .height(ACTION_HEIGHT_DP.dp)
            .background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
            .padding(start = ACTION_PADDING_START_DP.dp, end = ACTION_PADDING_END_DP.dp)
            .clickable(action.onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(action.icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
            modifier = GlanceModifier.size(ACTION_ICON_DP.dp)
        )
        Spacer(GlanceModifier.width(ACTION_ICON_GAP_DP.dp))
        Text(
            text = action.label,
            style = TextStyle(color = GlanceTheme.colors.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
    }
}

/** A chip's width in dp with [label] at 12sp: its padding, and the icon when it has one. */
private fun chipWidthDp(context: Context, label: String, hasIcon: Boolean): Float =
    2 * CHIP_PADDING_HORIZONTAL_DP + textWidthDp(context, label, 12f, bold = true) +
        if (hasIcon) CHIP_ICON_DP + CHIP_ICON_GAP_DP else 0f

/** The Practice button's width in dp with [label]: its padding, icon and 13sp text. */
private fun actionWidthDp(context: Context, label: String): Float =
    ACTION_PADDING_START_DP + ACTION_ICON_DP + ACTION_ICON_GAP_DP + textWidthDp(context, label, 13f, bold = true) + ACTION_PADDING_END_DP

/** [text]'s width in dp at [sizeSp], scaled by the phone's font size as the widget's text is.
 *  Medium weight is measured as bold, a little wider, so a fit is never too tight. */
private fun textWidthDp(context: Context, text: String, sizeSp: Float, bold: Boolean): Float {
    val metrics = context.resources.displayMetrics
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, metrics)
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
    return paint.measureText(text) / metrics.density
}

private const val ACTION_GAP_DP = 8f
private const val ACTION_PADDING_START_DP = 10f
private const val ACTION_PADDING_END_DP = 14f
private const val ACTION_ICON_DP = 18f
private const val ACTION_ICON_GAP_DP = 4f

/** The wallpaper's colors (Material You), or the app's color theme (#333): fixed to light or
 *  dark when the app is, both otherwise so Glance follows the phone's mode. */
internal fun WidgetColorSource.glanceColors(): ColorProviders = when (this) {
    WidgetColorSource.Wallpaper -> DynamicThemeColorProviders
    is WidgetColorSource.Palette -> if (isDark == null) {
        ColorProviders(light = palette.colorScheme(isDark = false), dark = palette.colorScheme(isDark = true))
    } else {
        ColorProviders(palette.colorScheme(isDark))
    }
}

private val PADDING_HORIZONTAL = WIDGET_PADDING_HORIZONTAL_DP.dp

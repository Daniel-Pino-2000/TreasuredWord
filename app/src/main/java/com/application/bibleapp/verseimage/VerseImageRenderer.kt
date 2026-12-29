package com.application.bibleapp.verseimage

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.SuperscriptSpan
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.application.bibleapp.ui.theme.VerseImageDecoration
import com.application.bibleapp.ui.theme.VerseImagePhotoLook
import com.application.bibleapp.ui.theme.VerseImageLook
import kotlin.math.roundToInt

/** The app's name in the corner of a verse image. A name, so never translated. */
private const val MARK = "TreasuredWord"

/** Peak opacity of [VerseImageDecoration.GLOW]'s white glow; VerseImageStyleContrastTest
 *  checks the text against the background with it at full strength. */
const val VERSE_IMAGE_GLOW_ALPHA = 0x1F

/**
 * Draws a verse image (#254) with Android's own Canvas and StaticLayout rather than by capturing
 * a composable, so the very same code can draw it anywhere: the editor's preview (which is the
 * saved image, not a look-alike), a share, or a background job with no screen at all. Sizes are
 * designed for 1080 px wide and scale with [width].
 *
 * Text is set in the system serif, which falls back to the phone's own fonts for Korean, Chinese
 * and the other scripts the app is translated into. The verse is as large as fits; see
 * [fitVerseImage]. The license notice is never cut, since a picture can't carry a link to it
 * (#606, docs/bible-licensing.md). Call it off the main thread: a story-size image is a few dozen milliseconds.
 */
object VerseImageRenderer {

    /**
     * [forWallpaper] (#255) keeps the verse smaller and in the upper part of the screen, below the
     * clock and above where the home screen's icons and dock sit, and leaves out the mark, which
     * would end up behind the dock.
     *
     * [photo] (#257) replaces the style's background: cropped to fill the image, under a dark
     * layer, with white text and no decoration, so the verse reads on any photo.
     */
    fun render(
        content: VerseImageContent,
        options: VerseImageOptions,
        width: Int = options.format.width,
        height: Int = options.format.height,
        forWallpaper: Boolean = false,
        photo: Bitmap? = null
    ): Bitmap {
        val bitmap = createBitmap(width, height)
        draw(Canvas(bitmap), content, options, width, height, forWallpaper, photo)
        return bitmap
    }

    /**
     * The very image [render] makes, at [width] pixels instead of the format's own (#597). It's
     * laid out at the format's size and scaled as it's drawn, so the lines break in the same
     * places and the text stays sharp; laying it out again at another size could round differently.
     */
    fun renderScaled(content: VerseImageContent, options: VerseImageOptions, width: Int): Bitmap {
        val format = options.format
        val scale = width / format.width.toFloat()
        val bitmap = createBitmap(width, (format.height * scale).roundToInt())
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        draw(canvas, content, options, format.width, format.height, forWallpaper = false, photo = null)
        return bitmap
    }

    /** The colors and decoration an image is drawn with: its style's, or white on a photo. */
    private class Look(val text: Int, val accent: Int, val secondary: Int, val decoration: VerseImageDecoration?)

    private fun draw(
        canvas: Canvas,
        content: VerseImageContent,
        options: VerseImageOptions,
        width: Int,
        height: Int,
        forWallpaper: Boolean,
        photo: Bitmap?
    ) {
        val style = options.look
        val look = if (photo != null) {
            Look(VerseImagePhotoLook.TEXT, VerseImagePhotoLook.TEXT, VerseImagePhotoLook.TEXT, decoration = null)
        } else {
            Look(style.text, style.accent, style.secondary, style.decoration)
        }
        val scale = width / 1080f
        val w = width.toFloat()
        val h = height.toFloat()

        if (photo != null) {
            drawPhoto(canvas, photo, w, h)
        } else {
            drawBackground(canvas, style, w, h)
            drawFrameDecoration(canvas, style, w, h, scale)
        }

        val block = measure(content, options, look, width, height, forWallpaper)
        val margin = block.margin
        val quoteSize = QUOTE_SIZE * scale
        val centerX = w / 2f
        var y = block.top

        block.label?.let {
            drawLayout(canvas, it, margin, y)
            y += it.height + GAP_LABEL * scale
        }
        if (block.quoteHeight > 0f) {
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = look.accent
                typeface = Typeface.SERIF
                textSize = quoteSize
                textAlign = if (options.centered) Paint.Align.CENTER else Paint.Align.LEFT
            }
            // The glyph sits high in its line, so its baseline goes a little below the reserved band.
            canvas.drawText("“", if (options.centered) centerX else margin, y + quoteSize * 0.72f, quotePaint)
            y += block.quoteHeight
        }
        if (block.dividerSpace > 0f) {
            drawDivider(canvas, look.accent, if (options.centered) centerX else margin, y + block.dividerSpace / 2f, scale, options.centered)
            y += block.dividerSpace
        }
        drawLayout(canvas, block.verse, margin, y)
        y += block.verse.height
        if (block.dividerSpace > 0f) {
            drawDivider(canvas, look.accent, if (options.centered) centerX else margin, y + block.dividerSpace / 2f, scale, options.centered)
            y += block.dividerSpace
        }
        y += GAP_CREDIT * scale
        drawLayout(canvas, block.credit, margin, y)
        y += block.credit.height
        block.notice?.let {
            y += GAP_NOTICE * scale
            drawLayout(canvas, it, margin, y)
        }

        if (options.showMark && !forWallpaper) {
            val markPaint = sansPaint(look.secondary, 28f * scale, medium = true, letterSpacing = 0.04f).apply {
                textAlign = Paint.Align.CENTER
            }
            // Between the text block's margin and the frame/corner decorations (48 px in), so it
            // touches neither.
            canvas.drawText(MARK, centerX, h - MARK_BASELINE * scale, markPaint)
        }
    }

    /**
     * The text block, measured and placed: what [draw] draws from [top] down. Internal so a device
     * test can check that nothing is cut and nothing overlaps (#606).
     */
    internal class Block(
        val label: StaticLayout?,
        val verse: StaticLayout,
        val credit: StaticLayout,
        val notice: StaticLayout?,
        val quoteHeight: Float,
        val dividerSpace: Float,
        val margin: Float,
        val top: Float,
        val height: Float,
        /** Where the block has to stay: between the margins, or a wallpaper's part of the screen. */
        val bandTop: Float,
        val bandBottom: Float
    )

    /** [measure] with the style's own colors, for the tests; colors never change the layout. */
    internal fun measure(
        content: VerseImageContent,
        options: VerseImageOptions,
        width: Int = options.format.width,
        height: Int = options.format.height,
        forWallpaper: Boolean = false
    ): Block {
        val style = options.look
        val look = Look(style.text, style.accent, style.secondary, style.decoration)
        return measure(content, options, look, width, height, forWallpaper)
    }

    private fun measure(
        content: VerseImageContent,
        options: VerseImageOptions,
        look: Look,
        width: Int,
        height: Int,
        forWallpaper: Boolean
    ): Block {
        val scale = width / 1080f
        val h = height.toFloat()
        val margin = 108f * scale
        val contentWidth = (width - 2 * margin).toInt()
        val alignment = if (options.centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL

        // Everything around the verse, measured first so the verse gets the rest of the height.
        val label = content.label?.takeIf { options.showLabel }?.let { text ->
            layout(text, sansPaint(look.accent, 32f * scale, medium = true, letterSpacing = 0.06f), contentWidth, alignment)
        }
        val credit = layout(
            content.creditLine, sansPaint(look.secondary, 36f * scale, medium = true), contentWidth, alignment
        )
        val noticeText = content.notice?.takeIf { it.isNotBlank() }
        // Always every line of it: the licenses ask for the whole notice (#606).
        val notices = mutableMapOf<Float, StaticLayout>()
        fun notice(size: Float): StaticLayout? = noticeText?.let { text ->
            notices.getOrPut(size) { layout(text, sansPaint(look.secondary, size * scale), contentWidth, alignment) }
        }

        val bandTop = if (forWallpaper) h * WALLPAPER_BAND_TOP else margin
        // The band the block is centered in: the whole image inside the margins (the mark sits in
        // the bottom one), or a wallpaper's upper part. A little more room at the bottom when the
        // mark is shown, so a full image's reference never runs into it.
        fun bandBottom(fit: VerseImageFit): Float = when {
            forWallpaper -> h * (if (fit.tallBand) WALLPAPER_TALL_BAND_BOTTOM else WALLPAPER_BAND_BOTTOM)
            options.showMark -> h - margin - 28f * scale
            else -> h - margin
        }
        fun quoteHeight(fit: VerseImageFit): Float =
            if (fit.decorated && look.decoration == VerseImageDecoration.QUOTE_MARK) QUOTE_SIZE * scale * 0.5f else 0f
        fun dividerSpace(fit: VerseImageFit): Float =
            if (fit.decorated && look.decoration == VerseImageDecoration.DIVIDERS) 56f * scale else 0f
        fun fixedHeight(fit: VerseImageFit): Float =
            (label?.height?.plus(GAP_LABEL * scale) ?: 0f) +
                quoteHeight(fit) +
                dividerSpace(fit) * 2 +
                GAP_CREDIT * scale + credit.height +
                (notice(fit.noticeSize)?.height?.plus(GAP_NOTICE * scale) ?: 0f)
        fun availableHeight(fit: VerseImageFit): Float = bandBottom(fit) - bandTop - fixedHeight(fit)

        val verseText = verseText(content, options, look.accent)
        val versePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.text
            typeface = Typeface.SERIF
        }
        // A tall image (story, wallpaper) has room for a larger verse than a square one.
        val maxSize = when {
            forWallpaper -> 64f
            h / width >= 1.6f -> 95f
            else -> 76f
        }
        // Each size is laid out once, however many ways of fitting are tried.
        val verseHeights = mutableMapOf<Float, Int>()
        val fit = fitVerseImage(maxSize, hasNotice = noticeText != null, canGrowBand = forWallpaper) { candidate ->
            val verseHeight = verseHeights.getOrPut(candidate.verseSize) {
                versePaint.textSize = candidate.verseSize * scale
                layout(verseText, versePaint, contentWidth, alignment).height
            }
            verseHeight <= availableHeight(candidate)
        }
        versePaint.textSize = fit.verseSize * scale
        val verse = if (fit.fits) {
            layout(verseText, versePaint, contentWidth, alignment)
        } else {
            // Too long even at the smallest size (the editor stops before this): cut it with "…"
            // rather than drawing over the reference. Only here: the last line gets no extra
            // spacing, so a line count worked out from the spacing would cut a text that fits.
            val lineHeight = versePaint.fontSpacing * LINE_SPACING
            val maxLines = (availableHeight(fit) / lineHeight).toInt().coerceAtLeast(1)
            layout(verseText, versePaint, contentWidth, alignment, maxLines = maxLines)
        }

        val blockHeight = fixedHeight(fit) + verse.height
        return Block(
            label = label,
            verse = verse,
            credit = credit,
            notice = notice(fit.noticeSize),
            quoteHeight = quoteHeight(fit),
            dividerSpace = dividerSpace(fit),
            margin = margin,
            top = bandTop + (bandBottom(fit) - bandTop - blockHeight) / 2f,
            height = blockHeight,
            bandTop = bandTop,
            bandBottom = bandBottom(fit)
        )
    }

    /** The verses as one paragraph, each number a small superscript in the accent color. */
    private fun verseText(content: VerseImageContent, options: VerseImageOptions, numberColor: Int): CharSequence {
        val numbered = options.showVerseNumbers && content.hasSeveralVerses
        val builder = SpannableStringBuilder()
        content.lines.forEachIndexed { index, line ->
            if (index > 0) builder.append(' ')
            if (numbered) {
                val start = builder.length
                builder.append(line.number.toString())
                val end = builder.length
                builder.setSpan(SuperscriptSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.setSpan(RelativeSizeSpan(0.6f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.setSpan(ForegroundColorSpan(numberColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.append(' ')
            }
            builder.append(line.text.trim())
        }
        return builder
    }

    /** [photo] scaled to fill the image and centered (the edges that don't fit are cut), under
     *  the dark layer that keeps white text readable on it. */
    private fun drawPhoto(canvas: Canvas, photo: Bitmap, w: Float, h: Float) {
        val fill = maxOf(w / photo.width, h / photo.height)
        val drawnWidth = photo.width * fill
        val drawnHeight = photo.height * fill
        val left = (w - drawnWidth) / 2f
        val top = (h - drawnHeight) / 2f
        canvas.drawBitmap(
            photo, null, RectF(left, top, left + drawnWidth, top + drawnHeight),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        canvas.drawColor((VerseImagePhotoLook.SCRIM_ALPHA shl 24) or 0x000000)
    }

    private fun drawBackground(canvas: Canvas, style: VerseImageLook, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (style.hasGradient) {
            paint.shader = LinearGradient(0f, 0f, 0f, h, style.background, style.backgroundEnd, Shader.TileMode.CLAMP)
        } else {
            paint.color = style.background
        }
        canvas.drawRect(0f, 0f, w, h, paint)
        if (style.decoration == VerseImageDecoration.GLOW) {
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f, h / 2f, maxOf(w, h) * 0.6f,
                    (VERSE_IMAGE_GLOW_ALPHA shl 24) or 0xFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, glow)
        }
    }

    /** The decorations that hug the edges rather than the text. */
    private fun drawFrameDecoration(canvas: Canvas, style: VerseImageLook, w: Float, h: Float, scale: Float) {
        val inset = 48f * scale
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.accent
            this.style = Paint.Style.STROKE
            strokeWidth = 3f * scale
            strokeCap = Paint.Cap.ROUND
        }
        when (style.decoration) {
            VerseImageDecoration.FRAME -> {
                canvas.drawRoundRect(RectF(inset, inset, w - inset, h - inset), 28f * scale, 28f * scale, stroke)
            }
            VerseImageDecoration.CORNERS -> {
                val length = 72f * scale
                // top-left, top-right, bottom-left, bottom-right
                canvas.drawLine(inset, inset, inset + length, inset, stroke)
                canvas.drawLine(inset, inset, inset, inset + length, stroke)
                canvas.drawLine(w - inset, inset, w - inset - length, inset, stroke)
                canvas.drawLine(w - inset, inset, w - inset, inset + length, stroke)
                canvas.drawLine(inset, h - inset, inset + length, h - inset, stroke)
                canvas.drawLine(inset, h - inset, inset, h - inset - length, stroke)
                canvas.drawLine(w - inset, h - inset, w - inset - length, h - inset, stroke)
                canvas.drawLine(w - inset, h - inset, w - inset, h - inset - length, stroke)
            }
            else -> Unit
        }
    }

    private fun drawDivider(canvas: Canvas, color: Int, x: Float, y: Float, scale: Float, centered: Boolean) {
        val half = 44f * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeWidth = 2.5f * scale
            strokeCap = Paint.Cap.ROUND
        }
        if (centered) canvas.drawLine(x - half, y, x + half, y, paint) else canvas.drawLine(x, y, x + half * 2, y, paint)
    }

    private fun sansPaint(color: Int, size: Float, medium: Boolean = false, letterSpacing: Float = 0f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (medium) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.SANS_SERIF
            this.letterSpacing = letterSpacing
        }

    // Layout.BREAK_STRATEGY_HIGH_QUALITY is the same value as LineBreaker's, which lint asks for
    // but only exists from API 29 (minSdk is 24).
    @SuppressLint("WrongConstant")
    private fun layout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        maxLines: Int = Int.MAX_VALUE
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(alignment)
        .setLineSpacing(0f, LINE_SPACING)
        .setIncludePad(false)
        .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
        .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        .setMaxLines(maxLines)
        .setEllipsize(if (maxLines == Int.MAX_VALUE) null else TextUtils.TruncateAt.END)
        .build()

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.withTranslation(x, y) { layout.draw(this) }
    }

    private const val LINE_SPACING = 1.32f

    /** A wallpaper's verse sits between these fractions of the screen height (#255). */
    private const val WALLPAPER_BAND_TOP = 0.2f
    private const val WALLPAPER_BAND_BOTTOM = 0.58f

    /** Lower only when a long notice leaves the verse no room on a wide screen, such as a tablet's
     *  or an open foldable's; still above the dock (#606). */
    private const val WALLPAPER_TALL_BAND_BOTTOM = 0.8f

    // Sizes at 1080 px wide.
    private const val QUOTE_SIZE = 190f
    private const val GAP_LABEL = 28f
    private const val GAP_CREDIT = 44f
    private const val GAP_NOTICE = 20f

    /** The mark's baseline, from the bottom edge. */
    private const val MARK_BASELINE = 74f
}

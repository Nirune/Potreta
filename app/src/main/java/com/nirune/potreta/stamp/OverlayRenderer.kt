package com.nirune.potreta.stamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.nirune.potreta.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Draws the stamp directly onto the photo canvas, at the template's own spot or at a user chosen
 * [StampPlacement].
 * Every size is relative to u = photo width / 1086, capped on short photos so
 * the whole block never takes more than MAX_STAMP_HEIGHT_FRACTION of the height.
 */
object OverlayRenderer {

    private const val BASE_WIDTH = 1086f

    private const val YELLOW = 0xFFF5B800.toInt()
    private const val PILL_TEXT = 0xFF0B4DB5.toInt()
    private const val SHADOW_COLOR = 0xAA000000.toInt()
    private const val CODE_ALPHA = 235
    private const val DIVIDER_ALPHA = 110

    private const val BOTTOM_MARGIN_BASE = 108f
    private const val PILL_HEIGHT = 70f
    private const val PILL_GAP_ABOVE_DATE = 30f
    private const val SHIELD_SIZE = 38f

    /** Max share of the photo height the stamp block may occupy. */
    const val MAX_STAMP_HEIGHT_FRACTION = 0.34f

    private const val ADDRESS_TEXT_UNITS = 27f
    private const val DATE_TEXT_UNITS = 32f
    private const val MIN_ADDRESS_FONT_PX = 12f
    private const val DIVIDER_GAP_UNITS = 42f
    private const val ADDRESS_BOTTOM_GAP_UNITS = 18f
    private const val DATE_GAP_UNITS = 14f

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        date: String,
        address: String?,
        code: String,
        template: StampTemplate = StampTemplate.KLASIK,
        stampTimeMillis: Long = 0L,
        sourceBitmap: Bitmap? = null,
        iconContext: Context? = null,
        watermark: Boolean = false,
        note: String = "",
        placement: StampPlacement? = null
    ) {
        if (width <= 0 || height <= 0) return
        val content = StampContent(time, date, address, code, template, stampTimeMillis, iconContext)
        val bounds = placement?.let { measureBounds(width, height, content) }
        if (placement == null || bounds == null) {
            drawTemplate(canvas, width, height, content, sourceBitmap)
        } else {
            val placed = placement.resolve(bounds.width(), bounds.height(), width, height)
            val matrix = Matrix().apply {
                setTranslate(-bounds.left, -bounds.top)
                postScale(placed.scale, placed.scale)
                postTranslate(placed.left, placed.top)
            }
            canvas.save()
            canvas.concat(matrix)
            drawTemplate(canvas, width, height, content, sourceBitmap, compact = true, matrix = matrix)
            canvas.restore()
        }
        // The REC tag belongs to the frame, not to the movable block.
        if (template == StampTemplate.VHS) drawVhsRec(canvas, width, height)
        if (watermark) drawWatermark(canvas, width, height, iconContext)
        if (note.isNotBlank()) drawNote(canvas, width, height, note.trim(), template)
    }

    /** The movable stamp block on its own transparent layer, plus the area it covers. */
    class StampLayer(val bitmap: Bitmap, val bounds: RectF)

    /** Renders only the movable block, for the position editor. Null when nothing is visible. */
    fun layer(
        width: Int,
        height: Int,
        time: String,
        date: String,
        address: String?,
        code: String,
        template: StampTemplate,
        stampTimeMillis: Long,
        iconContext: Context?
    ): StampLayer? {
        if (width <= 0 || height <= 0) return null
        val content = StampContent(time, date, address, code, template, stampTimeMillis, iconContext)
        val bounds = measureBounds(width, height, content) ?: return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        drawTemplate(Canvas(bitmap), width, height, content, null, compact = true)
        return StampLayer(bitmap, bounds)
    }

    private class StampContent(
        val time: String,
        val date: String,
        val address: String?,
        val code: String,
        val template: StampTemplate,
        val stampTimeMillis: Long,
        val iconContext: Context?
    )

    private const val MEASURE_EDGE = 480f
    /** Faint shadows and fades below this alpha do not count as part of the block. */
    private const val MEASURE_ALPHA = 24

    /** Draws the block small and off screen, then finds the rectangle of visible pixels. */
    private fun measureBounds(width: Int, height: Int, content: StampContent): RectF? {
        val k = min(1f, MEASURE_EDGE / max(width, height))
        val w = ceil(width * k).toInt().coerceAtLeast(1)
        val h = ceil(height * k).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(k, k)
        drawTemplate(canvas, width, height, content, null, compact = true)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.recycle()
        var left = w
        var top = h
        var right = -1
        var bottom = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (pixels[y * w + x] ushr 24 > MEASURE_ALPHA) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    bottom = y
                }
            }
        }
        if (right < 0) return null
        return RectF(left / k, top / k, min(width.toFloat(), (right + 1) / k), min(height.toFloat(), (bottom + 1) / k))
    }

    private const val NOTE_TEXT = 30f
    private const val NOTE_MARGIN = 36f
    private const val NOTE_TOP = 44f
    /** VHS keeps its REC tag in the top left corner, so the note starts below it. */
    private const val NOTE_TOP_VHS = 124f

    /**
     * Free text label shared by every template. It sits in the top left corner, except for
     * Minimal Corner whose stamp is at the top, where it moves to the bottom left.
     */
    private fun drawNote(
        canvas: Canvas,
        width: Int,
        height: Int,
        note: String,
        template: StampTemplate
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = NOTE_TEXT * u
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val padH = 18f * u
        val padV = 12f * u
        val bar = 6f * u
        val left = NOTE_MARGIN * u
        val maxText = width * 0.62f - padH * 2f - bar
        val lines = wrapText(note, textPaint, maxText, 3)
        if (lines.isEmpty()) return
        val metrics = textPaint.fontMetrics
        val lineH = metrics.descent - metrics.ascent
        val boxW = bar + padH * 2f + lines.maxOf { textPaint.measureText(it) }
        val boxH = padV * 2f + lineH * lines.size
        val top = when (template) {
            StampTemplate.MINIMAL_CORNER ->
                height - min(BOTTOM_MARGIN_BASE * u, height * 0.075f) - boxH
            StampTemplate.VHS -> NOTE_TOP_VHS * u
            else -> NOTE_TOP * u
        }
        val box = RectF(left, top, left + boxW, top + boxH)
        val radius = 12f * u
        val clip = Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) }
        canvas.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 0, 0, 0) })
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawRect(left, top, left + bar, top + boxH, Paint().apply { color = YELLOW })
        canvas.restore()
        lines.forEachIndexed { i, line ->
            canvas.drawText(line, left + bar + padH, top + padV + lineH * i - metrics.ascent, textPaint)
        }
    }

    private const val WATERMARK_ALPHA = 170
    private const val WATERMARK_ICON = 36f
    private const val WATERMARK_TEXT = 27f
    private const val WATERMARK_RIGHT = 36f

    /** Small Potreta mark (app icon silhouette and name) in the bottom right corner. */
    private fun drawWatermark(canvas: Canvas, width: Int, height: Int, iconContext: Context?) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)
        val bottom = height - min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val centerY = bottom - 15f * u
        val right = width - WATERMARK_RIGHT * u

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = WATERMARK_TEXT * u
            color = Color.argb(WATERMARK_ALPHA, 255, 255, 255)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(3f * u, 0f, 1f * u, Color.argb(110, 0, 0, 0))
        }
        val label = "Potreta"
        val textWidth = textPaint.measureText(label)
        val metrics = textPaint.fontMetrics
        val textLeft = right - textWidth
        canvas.drawText(label, textLeft, centerY - (metrics.ascent + metrics.descent) / 2f, textPaint)

        // The launcher vector is 108 units wide and its artwork sits in x 30..78, y 31..76.
        val drawable = iconContext?.getDrawable(R.drawable.ic_launcher_monochrome) ?: return
        val k = WATERMARK_ICON * u / 48f
        val iconRight = textLeft - 10f * u
        val artLeft = iconRight - 48f * k
        val artTop = centerY - 22.5f * k
        drawable.setBounds(
            (artLeft - 30f * k).toInt(),
            (artTop - 31f * k).toInt(),
            (artLeft - 30f * k + 108f * k).toInt(),
            (artTop - 31f * k + 108f * k).toInt()
        )
        drawable.setTint(Color.argb(WATERMARK_ALPHA, 255, 255, 255))
        drawable.draw(canvas)
    }

    /**
     * [compact] keeps full width decorations within the block, so it can be moved. [matrix] is the
     * move applied to the canvas, which the glass templates need to blur the right part of the photo.
     */
    private fun drawTemplate(
        canvas: Canvas,
        width: Int,
        height: Int,
        content: StampContent,
        sourceBitmap: Bitmap?,
        compact: Boolean = false,
        matrix: Matrix? = null
    ) {
        if (width <= 0 || height <= 0) return
        val time = content.time
        val date = content.date
        val address = content.address
        val code = content.code
        val template = content.template
        val stampTimeMillis = content.stampTimeMillis
        val iconContext = content.iconContext
        if (template == StampTemplate.LIQUID_GLASS) {
            drawLiquidGlass(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                sourceBitmap = sourceBitmap,
                matrix = matrix
            )
            return
        }
        if (template == StampTemplate.PURE_GLASS) {
            drawPureGlass(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                sourceBitmap = sourceBitmap,
                iconContext = iconContext,
                matrix = matrix
            )
            return
        }
        if (template == StampTemplate.EDITORIAL) {
            drawEditorial(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                iconContext = iconContext
            )
            return
        }
        if (template == StampTemplate.CLASSIC_GREEN) {
            drawClassicGreen(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                iconContext = iconContext
            )
            return
        }
        if (template == StampTemplate.VHS) {
            drawVhs(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis
            )
            return
        }
        if (template == StampTemplate.MINIMAL_CORNER) {
            drawMinimalCorner(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                iconContext = iconContext
            )
            return
        }
        if (template == StampTemplate.HUD) {
            drawHud(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                iconContext = iconContext
            )
            return
        }
        val u = resolveScale(width, height, address)

        val bottomMargin = minOf(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val bottomCenterY = height - bottomMargin
        val dividerY = bottomCenterY - DIVIDER_GAP_UNITS * u

        val hasAddress = !address.isNullOrBlank()

        var addressTop = 0f
        var addressBottom = 0f
        var addressLayout: StaticLayout? = null

        if (hasAddress) {
            val layout = buildAddressLayout(address!!, u, width)
            addressLayout = layout
            addressBottom = dividerY - ADDRESS_BOTTOM_GAP_UNITS * u
            addressTop = addressBottom - layout.height
        }

        val datePaint = whiteTextPaint(DATE_TEXT_UNITS * u, bold = true, alpha = 255, withShadow = true, u = u)
        val dateMetrics = datePaint.fontMetrics
        val dateBaseline = if (hasAddress) {
            addressTop - DATE_GAP_UNITS * u
        } else {
            dividerY - ADDRESS_BOTTOM_GAP_UNITS * u - DATE_GAP_UNITS * u
        }
        val dateTop = dateBaseline + dateMetrics.ascent

        // When the stack is taller than the photo (very short panorama), slide the
        // whole block down instead of clipping the pill at the top edge.
        val pillTop = dateTop - PILL_GAP_ABOVE_DATE * u - PILL_HEIGHT * u
        var shift = 0f
        if (pillTop < 0f) {
            val roomBelow = (bottomMargin - SHIELD_SIZE / 2f * u).coerceAtLeast(0f)
            shift = minOf(-pillTop, roomBelow)
        }

        canvas.save()
        if (shift > 0f) canvas.translate(0f, shift)

        if (addressLayout != null) {
            canvas.save()
            canvas.translate(60f * u, addressTop)
            addressLayout.draw(canvas)
            canvas.restore()
        }

        canvas.drawText(date, 60f * u, dateBaseline, datePaint)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = YELLOW }
        val barBottom = if (hasAddress) addressBottom else dateBaseline + dateMetrics.descent
        canvas.drawRoundRect(
            RectF(27f * u, dateTop, 33f * u, barBottom),
            3f * u,
            3f * u,
            barPaint
        )

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(DIVIDER_ALPHA, 255, 255, 255)
            strokeWidth = 1.5f * u
            style = Paint.Style.STROKE
        }
        val dividerRight = if (compact) {
            val codeWidth = whiteTextPaint(27f * u, bold = false, alpha = CODE_ALPHA, withShadow = false, u = u)
                .measureText("${StampFormat.codeLabel()}: $code")
            val addressWidth = addressLayout?.let { layout ->
                (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) }
            } ?: 0f
            min(width - 25f * u, maxOf(83f * u + codeWidth, 60f * u + datePaint.measureText(date), 60f * u + addressWidth))
        } else {
            width - 25f * u
        }
        canvas.drawLine(27f * u, dividerY, dividerRight, dividerY, dividerPaint)

        drawBottomRow(canvas, width, bottomCenterY, u, code)

        drawTimePill(canvas, dateTop, u, time)

        canvas.restore()
    }

    /**
     * u = min(width / 1086, MAX * height / blockUnits), never below the size that
     * keeps the address font at MIN_ADDRESS_FONT_PX.
     */
    fun resolveScale(width: Int, height: Int, address: String?): Float {
        if (width <= 0 || height <= 0) return 1f
        val upper = width / BASE_WIDTH
        var u = upper
        var iteration = 0
        while (iteration < 4) {
            val block = blockUnits(address, width, height, u)
            if (block <= 0f) break
            val capped = min(upper, MAX_STAMP_HEIGHT_FRACTION * height / block)
            if (capped <= 0f) break
            u = capped
            iteration++
        }
        val floor = MIN_ADDRESS_FONT_PX / ADDRESS_TEXT_UNITS
        return max(floor, min(upper, u))
    }

    /** Height from the bottom edge to the top of the pill, in units of u. */
    fun blockUnits(address: String?, width: Int, height: Int, u: Float): Float {
        val marginUnits = min(BOTTOM_MARGIN_BASE, height * 0.075f / u)
        val addressUnits = if (address.isNullOrBlank()) {
            0f
        } else {
            buildAddressLayout(address, u, width).height / u
        }
        val dateAscentUnits = whiteTextPaint(
            DATE_TEXT_UNITS * u,
            bold = true,
            alpha = 255,
            withShadow = true,
            u = u
        ).fontMetrics.ascent / u
        return marginUnits +
            DIVIDER_GAP_UNITS +
            ADDRESS_BOTTOM_GAP_UNITS +
            addressUnits +
            DATE_GAP_UNITS +
            (-dateAscentUnits) +
            PILL_GAP_ABOVE_DATE +
            PILL_HEIGHT
    }

    private fun buildAddressLayout(address: String, u: Float, width: Int): StaticLayout {
        val text = address.replace('\n', ' ').trim()
        val paint = whiteTextPaint(ADDRESS_TEXT_UNITS * u, bold = false, alpha = 255, withShadow = true, u = u)
        val maxWidth = min(560f * u, width - 85f * u).toInt().coerceAtLeast(1)
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxWidth)
            .setLineSpacing(0f, 1.1f)
            .setMaxLines(4)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
    }

    private fun drawTimePill(canvas: Canvas, dateTop: Float, u: Float, time: String) {
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 52f * u
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = PILL_TEXT
            isAntiAlias = true
        }
        val textWidth = timePaint.measureText(time)
        val pillHeight = PILL_HEIGHT * u
        val pillWidth = textWidth + 40f * u
        val pillBottom = dateTop - PILL_GAP_ABOVE_DATE * u
        val pillTop = pillBottom - pillHeight

        canvas.drawRoundRect(
            RectF(27f * u, pillTop, 27f * u + pillWidth, pillBottom),
            14f * u,
            14f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )

        val metrics = timePaint.fontMetrics
        val baseline = (pillTop + pillBottom) / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(time, 27f * u + 20f * u, baseline, timePaint)
    }

    private fun drawBottomRow(
        canvas: Canvas,
        width: Int,
        centerY: Float,
        u: Float,
        code: String
    ) {
        val shieldSize = SHIELD_SIZE * u
        val shieldLeft = 30f * u
        drawShield(
            canvas = canvas,
            rect = RectF(
                shieldLeft,
                centerY - shieldSize / 2f,
                shieldLeft + shieldSize,
                centerY + shieldSize / 2f
            ),
            lineWidth = 3f * u
        )

        val codePaint = whiteTextPaint(27f * u, bold = false, alpha = CODE_ALPHA, withShadow = true, u = u)
        val metrics = codePaint.fontMetrics
        val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
        val text = "${StampFormat.codeLabel()}: $code"
        val maxWidth = width - 83f * u - 20f * u
        val measured = codePaint.measureText(text)
        if (measured > maxWidth && maxWidth > 0f) {
            val scaled = codePaint.apply { textSize = textSize * (maxWidth / measured) }
            canvas.drawText(text, 83f * u, baseline, scaled)
        } else {
            canvas.drawText(text, 83f * u, baseline, codePaint)
        }
    }

    private fun drawShield(canvas: Canvas, rect: RectF, lineWidth: Float) {
        val left = rect.left
        val top = rect.top
        val right = rect.right
        val bottom = rect.bottom
        val width = right - left
        val height = bottom - top
        val corner = min(width, height) * 0.18f

        val shield = Path().apply {
            moveTo(left, top + corner)
            quadTo(left, top, left + corner, top)
            lineTo(right - corner, top)
            quadTo(right, top, right, top + corner)
            lineTo(right, top + height * 0.55f)
            cubicTo(
                right,
                top + height * 0.78f,
                left + width * 0.72f,
                bottom - height * 0.06f,
                left + width / 2f,
                bottom
            )
            cubicTo(
                left + width * 0.28f,
                bottom - height * 0.06f,
                left,
                top + height * 0.78f,
                left,
                top + height * 0.55f
            )
            close()
        }
        val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = lineWidth
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(shield, shieldPaint)

        val check = Path().apply {
            moveTo(left + width * 0.28f, top + height * 0.48f)
            lineTo(left + width * 0.44f, top + height * 0.63f)
            lineTo(left + width * 0.74f, top + height * 0.33f)
        }
        canvas.drawPath(check, shieldPaint)
    }

    private fun whiteTextPaint(
        size: Float,
        bold: Boolean,
        alpha: Int,
        withShadow: Boolean,
        u: Float
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = Color.argb(alpha, 255, 255, 255)
        typeface = if (bold) {
            Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        } else {
            Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        if (withShadow) setShadowLayer(5f * u, 0f, 2f * u, SHADOW_COLOR)
    }


    private fun liquidDateText(millis: Long): String =
        if (millis > 0L) StampFormat.date(millis, "EEEE, d MMM yyyy") else ""

    /**
     * Cuts a small region out of the photo, shrinks it and scales it back up with
     * filtering: a cheap, memory-safe blur. Returns null on any failure.
     */
    private fun createBlurredCut(
        source: Bitmap,
        cutLeft: Int,
        cutTop: Int,
        cutWidth: Int,
        cutHeight: Int,
        divisor: Int,
        matrix: Matrix?
    ): Bitmap? {
        if (cutWidth <= 4 || cutHeight <= 4) return null
        return try {
            val cut = if (matrix == null) {
                Bitmap.createBitmap(source, cutLeft, cutTop, cutWidth, cutHeight)
            } else {
                // Take the photo pixels that end up behind the block after it is moved.
                val back = Matrix()
                matrix.invert(back)
                back.postTranslate(-cutLeft.toFloat(), -cutTop.toFloat())
                Bitmap.createBitmap(cutWidth, cutHeight, Bitmap.Config.ARGB_8888).also {
                    Canvas(it).drawBitmap(source, back, Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
            val small = Bitmap.createScaledBitmap(
                cut,
                max(1, cutWidth / divisor),
                max(1, cutHeight / divisor),
                true
            )
            val blurred = Bitmap.createScaledBitmap(small, cutWidth, cutHeight, true)
            if (small !== cut) small.recycle()
            cut.recycle()
            blurred
        } catch (_: Throwable) {
            null
        }
    }

    /** Glass layers shared by the glass templates, drawn inside the pill path. */
    private fun drawGlassBase(
        canvas: Canvas,
        pillPath: Path,
        pill: RectF,
        blurred: Bitmap?,
        cutLeft: Int,
        cutTop: Int,
        u: Float
    ) {
        if (blurred != null) {
            val save = canvas.save()
            canvas.clipPath(pillPath)
            canvas.drawBitmap(blurred, cutLeft.toFloat(), cutTop.toFloat(), null)
            canvas.restoreToCount(save)
        }
        canvas.drawPath(
            pillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 0, 0, 0) }
        )
        canvas.drawPath(
            pillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    pill.left, pill.top, pill.right, pill.bottom,
                    Color.argb(41, 255, 255, 255),
                    Color.argb(13, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawPath(
            pillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f * u
                color = Color.argb(115, 255, 255, 255)
            }
        )
        // Thin highlight along the inner top edge.
        val inset = pill.height() / 2f
        canvas.drawLine(
            pill.left + inset,
            pill.top + 2f * u,
            pill.right - inset,
            pill.top + 2f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1f * u
                color = Color.argb(89, 255, 255, 255)
            }
        )
    }

    // Liquid Glass sizes, in units of u. Initial values taken from the reference
    // artwork; horizontal padding and row gaps are not specified there.
    private const val LG_TIME_TEXT = 61f
    private const val LG_DATE_TEXT = 21f
    private const val LG_ADDRESS_TEXT = 13f
    private const val LG_ID_TEXT = 12f
    private const val LG_DIVIDER_HEIGHT = 65f
    private const val LG_DIVIDER_GAP = 14f
    private const val LG_MIN_WIDTH = 440f
    private const val LG_MAX_WIDTH = 680f
    private const val LG_MIN_HEIGHT = 94f
    private const val LG_V_PADDING = 14f
    private const val LG_H_PADDING = 22f
    private const val LG_LINE_GAP = 8f

    /** Translucent blurred glass pill at the bottom left. */
    private fun drawLiquidGlass(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long,
        sourceBitmap: Bitmap?,
        matrix: Matrix?
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 240f).coerceAtLeast(0.3f)
        val bottomMargin = min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val hasAddress = !address.isNullOrBlank()

        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = LG_TIME_TEXT * u
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.WHITE
            setShadowLayer(5f * u, 0f, 2f * u, SHADOW_COLOR)
        }
        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = LG_DATE_TEXT * u
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.WHITE
        }
        val addressPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = LG_ADDRESS_TEXT * u
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            color = Color.argb(217, 255, 255, 255)
        }
        val idPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = LG_ID_TEXT * u
            typeface = Typeface.MONOSPACE
            color = Color.argb(179, 255, 255, 255)
        }

        val dateText = liquidDateText(stampTimeMillis)
        val idText = "ID: $code"
        val timeWidth = timePaint.measureText(time)

        val maxPillWidth = LG_MAX_WIDTH * u
        val minPillWidth = LG_MIN_WIDTH * u
        val innerPadding = LG_H_PADDING * u
        val dividerGap = LG_DIVIDER_GAP * u
        val dividerWidth = 1.2f * u
        val availableRight = (
            maxPillWidth - timeWidth - dividerGap * 2 - dividerWidth - innerPadding * 2
            ).coerceAtLeast(60f * u)

        val addressLayout = if (hasAddress) {
            val text = address!!.replace('\n', ' ').trim()
            StaticLayout.Builder
                .obtain(text, 0, text.length, addressPaint, availableRight.toInt().coerceAtLeast(1))
                .setLineSpacing(0f, 1.0f)
                .setMaxLines(2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
        } else {
            null
        }

        val dateWidth = datePaint.measureText(dateText)
        val idWidth = idPaint.measureText(idText)
        val contentWidth = maxOf(
            if (dateWidth <= availableRight) dateWidth else availableRight,
            if (idWidth <= availableRight) idWidth else availableRight,
            addressLayout?.width?.toFloat() ?: 0f
        )
        var pillWidth = timeWidth + dividerGap * 2 + dividerWidth + contentWidth + innerPadding * 2
        pillWidth = pillWidth.coerceIn(minPillWidth, maxPillWidth)

        val dateMetrics = datePaint.fontMetrics
        val idMetrics = idPaint.fontMetrics
        val dateLineHeight = dateMetrics.descent - dateMetrics.ascent
        val idLineHeight = idMetrics.descent - idMetrics.ascent
        val lineGap = LG_LINE_GAP * u
        var contentHeight = dateLineHeight
        if (addressLayout != null) contentHeight += lineGap + addressLayout.height
        contentHeight += lineGap + idLineHeight

        val vPadding = LG_V_PADDING * u
        val pillHeight = max(LG_MIN_HEIGHT * u, contentHeight + 2 * vPadding)
        val left = 27f * u
        val bottom = height - bottomMargin
        val top = bottom - pillHeight
        val right = left + pillWidth

        val pillPath = Path().apply {
            addRoundRect(
                RectF(left, top, right, bottom),
                pillHeight / 2f,
                pillHeight / 2f,
                Path.Direction.CW
            )
        }

        // (a) Blurred cut of the photo behind the pill, downscaled then upscaled.
        if (sourceBitmap != null && !sourceBitmap.isRecycled) {
            val cutLeft = max(0f, left).toInt()
            val cutTop = max(0f, top).toInt()
            val cutRight = min(sourceBitmap.width, right.toInt())
            val cutBottom = min(sourceBitmap.height, bottom.toInt())
            val blurred = createBlurredCut(
                sourceBitmap, cutLeft, cutTop, cutRight - cutLeft, cutBottom - cutTop, 16, matrix
            )
            if (blurred != null) {
                val save = canvas.save()
                canvas.clipPath(pillPath)
                canvas.drawBitmap(blurred, cutLeft.toFloat(), cutTop.toFloat(), null)
                canvas.restoreToCount(save)
                blurred.recycle()
            }
        }

        // (b) Dark fill, (c) diagonal white gradient, (d) hairline border.
        canvas.drawPath(
            pillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(77, 0, 0, 0) }
        )
        canvas.drawPath(
            pillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    left, top, right, bottom,
                    Color.argb(46, 255, 255, 255),
                    Color.argb(10, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawPath(
            pillPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = dividerWidth
                color = Color.argb(89, 255, 255, 255)
            }
        )

        // Left: time, vertically centred, then a thin vertical divider.
        val timeMetrics = timePaint.fontMetrics
        val timeBaseline = (top + bottom) / 2f - (timeMetrics.ascent + timeMetrics.descent) / 2f
        canvas.drawText(time, left + innerPadding, timeBaseline, timePaint)
        val dividerX = left + innerPadding + timeWidth + dividerGap
        val dividerHalf = LG_DIVIDER_HEIGHT * u / 2f
        val centerY = (top + bottom) / 2f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(89, 255, 255, 255)
            strokeWidth = dividerWidth
            style = Paint.Style.STROKE
        }
        canvas.drawLine(dividerX, centerY - dividerHalf, dividerX, centerY + dividerHalf, dividerPaint)

        // Right column: date, address (optional), photo id.
        val rightLeft = dividerX + dividerGap
        val contentTop = top + (pillHeight - contentHeight) / 2f
        val dateShown = if (dateWidth <= availableRight) {
            dateText
        } else {
            TextUtils.ellipsize(dateText, datePaint, availableRight, TextUtils.TruncateAt.END).toString()
        }
        canvas.drawText(dateShown, rightLeft, contentTop - dateMetrics.ascent, datePaint)
        var cursor = contentTop + dateLineHeight
        if (addressLayout != null) {
            canvas.save()
            canvas.translate(rightLeft, cursor + lineGap)
            addressLayout.draw(canvas)
            canvas.restore()
            cursor += lineGap + addressLayout.height
        }
        val idShown = if (idWidth <= availableRight) {
            idText
        } else {
            TextUtils.ellipsize(idText, idPaint, availableRight, TextUtils.TruncateAt.END).toString()
        }
        canvas.drawText(idShown, rightLeft, cursor + lineGap - idMetrics.ascent, idPaint)
    }

    private val pureDayFormat get() = SimpleDateFormat("EEEE,", AppSettings.locale())

    // Pure Glass sizes, in units of u, from the reference artwork. Row and icon
    // gaps follow the same reference; where it is silent the closest value is used.
    private const val PG_TIME_HEIGHT = 98f
    private const val PG_ADDR_HEIGHT = 108f
    private const val PG_PILL_GAP = 4f
    private const val PG_TIME_TEXT = 54f
    private const val PG_DATE_TEXT = 20f
    private const val PG_ADDR1_TEXT = 21f
    private const val PG_ADDR2_TEXT = 16f
    private const val PG_CODE_TEXT = 14f
    private const val PG_DIVIDER_WIDTH = 1.5f
    private const val PG_DIVIDER_HEIGHT = 55f
    private const val PG_ELEMENT_GAP = 32f
    private const val PG_ADDR_GAP = 37f
    private const val PG_CONTENT_INDENT = 42f
    private const val PG_CAM_ICON = 48f
    private const val PG_PIN_ICON = 26f
    private const val PG_CODE_ICON = 14f
    private const val PG_CODE_ICON_GAP = 8f
    private const val PG_LINE_GAP = 2f

    /** Two stacked glass pills; the photo code is the last line inside the bottom one. */
    private fun drawPureGlass(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long,
        sourceBitmap: Bitmap?,
        iconContext: Context?,
        matrix: Matrix?
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 270f).coerceAtLeast(0.3f)
        val bottomMargin = min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val hasAddress = !address.isNullOrBlank()
        val left = 27f * u
        val indent = PG_CONTENT_INDENT * u
        val gap = PG_ELEMENT_GAP * u

        val timeHeight = PG_TIME_HEIGHT * u
        val addrHeight = PG_ADDR_HEIGHT * u
        val pillGap = PG_PILL_GAP * u

        val addrBottom = height - bottomMargin
        val addrTop = addrBottom - addrHeight
        // Without an address pill the time pill drops into the bottom position.
        val timeBottom = if (hasAddress) addrTop - pillGap else addrBottom
        val timeTop = timeBottom - timeHeight

        fun textPaint(size: Float, alpha: Int, monospace: Boolean = false): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                color = Color.argb(alpha, 255, 255, 255)
                typeface = if (monospace) {
                    Typeface.MONOSPACE
                } else {
                    Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                setShadowLayer(2f * u, 0f, 1f * u, Color.argb(89, 0, 0, 0))
            }

        val timePaint = textPaint(PG_TIME_TEXT, 255).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePaint = textPaint(PG_DATE_TEXT, 255)
        val addr1Paint = textPaint(PG_ADDR1_TEXT, 255)
        val addr2Paint = textPaint(PG_ADDR2_TEXT, 191)
        val codePaint = textPaint(PG_CODE_TEXT, 230, monospace = true)

        val dayLine = if (stampTimeMillis > 0L) pureDayFormat.format(Date(stampTimeMillis)) else ""
        val dateLine = if (stampTimeMillis > 0L) StampFormat.date(stampTimeMillis, "d MMM yyyy") else ""

        val camSize = PG_CAM_ICON * u
        val dividerWidth = PG_DIVIDER_WIDTH * u
        val dividerHeight = PG_DIVIDER_HEIGHT * u
        val codeIcon = PG_CODE_ICON * u
        val codeWidth = codeIcon + PG_CODE_ICON_GAP * u + codePaint.measureText(code)
        // Without an address pill the code moves under the date in the time pill.
        val dateColumnWidth = maxOf(
            datePaint.measureText(dayLine),
            datePaint.measureText(dateLine),
            if (hasAddress) 0f else codeWidth
        )
        val timeContentWidth = camSize + gap + dividerWidth + gap +
            timePaint.measureText(time) + gap + dividerWidth + gap + dateColumnWidth
        val timePillWidth = timeContentWidth + 2 * indent

        val pinHeight = PG_PIN_ICON * u
        val pinWidth = PG_PIN_ICON * u
        val addrGap = PG_ADDR_GAP * u
        val raw = address?.replace('\n', ' ')?.trim().orEmpty()
        val comma = raw.indexOf(',')
        val line1 = if (comma >= 0) raw.substring(0, comma).trim() else raw
        val line2 = if (comma >= 0) raw.substring(comma + 1).trim().ifBlank { null } else null
        val addrMaxInner = (LG_MAX_WIDTH * u - pinWidth - addrGap - 2 * indent).coerceAtLeast(60f * u)
        val shown1 = ellipsizeTo(line1, addr1Paint, addrMaxInner)
        val shown2 = line2?.let { ellipsizeTo(it, addr2Paint, addrMaxInner) }
        val addrTextWidth = maxOf(
            addr1Paint.measureText(shown1),
            shown2?.let { addr2Paint.measureText(it) } ?: 0f,
            codeWidth
        )
        val addrPillWidth = if (!hasAddress) {
            0f
        } else {
            (pinWidth + addrGap + addrTextWidth + 2 * indent)
                .coerceIn(LG_MIN_WIDTH * u, LG_MAX_WIDTH * u)
        }

        val timeRect = RectF(left, timeTop, left + timePillWidth, timeBottom)
        val timePath = roundedPillPath(timeRect)
        val addrRect = RectF(left, addrTop, left + addrPillWidth, addrBottom)
        val addrPath = roundedPillPath(addrRect)

        val cutLeft = max(0f, left).toInt()
        val cutTop = max(0f, timeTop).toInt()
        val cutRight = min(sourceBitmap?.width ?: width, max(timeRect.right, addrRect.right).toInt())
        val cutBottom = min(sourceBitmap?.height ?: height, addrBottom.toInt())
        val blurred = sourceBitmap?.takeIf { !it.isRecycled }?.let {
            createBlurredCut(it, cutLeft, cutTop, cutRight - cutLeft, cutBottom - cutTop, 12, matrix)
        }
        drawGlassBase(canvas, timePath, timeRect, blurred, cutLeft, cutTop, u)
        if (hasAddress) {
            drawGlassBase(canvas, addrPath, addrRect, blurred, cutLeft, cutTop, u)
        }
        blurred?.recycle()

        // Time pill content, vertically centred.
        val timeCenter = (timeTop + timeBottom) / 2f
        var x = left + indent
        drawIcon(iconContext, canvas, R.drawable.ic_pure_camera, x, timeCenter - camSize / 2f, camSize)
        x += camSize + gap
        drawDivider(canvas, x, timeCenter, dividerHeight, dividerWidth)
        x += dividerWidth + gap
        val timeMetrics = timePaint.fontMetrics
        canvas.drawText(
            time,
            x,
            timeCenter - (timeMetrics.ascent + timeMetrics.descent) / 2f,
            timePaint
        )
        x += timePaint.measureText(time) + gap
        drawDivider(canvas, x, timeCenter, dividerHeight, dividerWidth)
        x += dividerWidth + gap
        val lineGap = PG_LINE_GAP * u
        val codeMetrics = codePaint.fontMetrics
        val codeLineHeight = -codeMetrics.ascent + codeMetrics.descent

        /** Photo icon and code on one line whose top edge is [top]. */
        fun codeLine(left: Float, top: Float) {
            drawIcon(
                iconContext, canvas, R.drawable.ic_pure_image,
                left, top + (codeLineHeight - codeIcon) / 2f, codeIcon
            )
            canvas.drawText(code, left + codeIcon + PG_CODE_ICON_GAP * u, top - codeMetrics.ascent, codePaint)
        }

        val dateLineHeight = -datePaint.fontMetrics.ascent + datePaint.fontMetrics.descent
        val dateHeight = dateLineHeight * 2 + lineGap +
            if (hasAddress) 0f else lineGap + codeLineHeight
        val dateTop = timeCenter - dateHeight / 2f
        canvas.drawText(dayLine, x, dateTop - datePaint.fontMetrics.ascent, datePaint)
        canvas.drawText(
            dateLine,
            x,
            dateTop - datePaint.fontMetrics.ascent + dateLineHeight + lineGap,
            datePaint
        )
        if (!hasAddress) codeLine(x, dateTop + (dateLineHeight + lineGap) * 2)

        // Address pill content.
        if (hasAddress) {
            val addrCenter = (addrTop + addrBottom) / 2f
            var ax = left + indent
            drawIcon(
                iconContext, canvas, R.drawable.ic_pure_pin,
                ax, addrCenter - pinHeight / 2f, pinHeight
            )
            ax += pinWidth + addrGap
            val line1Height = -addr1Paint.fontMetrics.ascent + addr1Paint.fontMetrics.descent
            val line2Height = if (shown2 != null) {
                -addr2Paint.fontMetrics.ascent + addr2Paint.fontMetrics.descent
            } else {
                0f
            }
            val textHeight = line1Height + lineGap + line2Height +
                (if (shown2 != null) lineGap else 0f) + codeLineHeight
            val textTop = addrCenter - textHeight / 2f
            canvas.drawText(shown1, ax, textTop - addr1Paint.fontMetrics.ascent, addr1Paint)
            if (shown2 != null) {
                canvas.drawText(
                    shown2,
                    ax,
                    textTop + line1Height + lineGap - addr2Paint.fontMetrics.ascent,
                    addr2Paint
                )
            }
            codeLine(ax, textTop + textHeight - codeLineHeight)
        }
    }

    private val editorialDayFormat get() = SimpleDateFormat("EEEE.", AppSettings.locale())

    // Editorial sizes, in units of u. White monochrome only, thin line accents.
    private const val ED_TIME_TEXT = 92f
    private const val ED_DAY_TEXT = 24f
    private const val ED_DATE_TEXT = 19f
    private const val ED_ADDR1_TEXT = 20f
    private const val ED_ADDR2_TEXT = 15f
    private const val ED_CODE_TEXT = 15f
    private const val ED_DIVIDER_W = 1.5f
    private const val ED_DIVIDER_H = 64f
    private const val ED_ROW_GAP = 26f
    private const val ED_LINE_GAP = 6f
    private const val ED_LEFT_LINE = 34f
    private const val ED_CONTENT_LEFT = 60f
    private const val ED_TIME_DATE_GAP = 28f
    private const val ED_PIN_ICON = 24f
    private const val ED_CAM_ICON = 18f
    private const val ED_CODE_ROW = 30f

    /** Editorial: big time, thin rules, location, bare code row, bottom arc. */
    private fun drawEditorial(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long,
        iconContext: Context?
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)
        val bottomMargin = min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val hasAddress = !address.isNullOrBlank()
        val contentLeft = ED_CONTENT_LEFT * u
        val gap = ED_ROW_GAP * u

        fun paint(size: Float, alpha: Int, bold: Boolean = false): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                color = Color.argb(alpha, 255, 255, 255)
                typeface = if (bold) {
                    Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                setShadowLayer(2f * u, 0f, 1f * u, Color.argb(89, 0, 0, 0))
            }

        val timePaint = paint(ED_TIME_TEXT, 255)
        val dayPaint = paint(ED_DAY_TEXT, 255, bold = true)
        val datePaint = paint(ED_DATE_TEXT, 204)
        val addr1Paint = paint(ED_ADDR1_TEXT, 255)
        val addr2Paint = paint(ED_ADDR2_TEXT, 191)
        val codePaint = paint(ED_CODE_TEXT, 230, bold = true)

        val dayLine = if (stampTimeMillis > 0L) editorialDayFormat.format(Date(stampTimeMillis)) else ""
        val dateLine = if (stampTimeMillis > 0L) StampFormat.date(stampTimeMillis, "d MMM yyyy") else ""

        val timeMetrics = timePaint.fontMetrics
        val timeHeight = timeMetrics.descent - timeMetrics.ascent
        val dayMetrics = dayPaint.fontMetrics
        val dateMetrics = datePaint.fontMetrics
        val dateColHeight = (dayMetrics.descent - dayMetrics.ascent) +
            ED_LINE_GAP * u + (dateMetrics.descent - dateMetrics.ascent)
        val timeBlockHeight = max(timeHeight, dateColHeight)

        // Address: line 1 before the first comma, line 2 the rest.
        val raw = address?.replace('\n', ' ')?.trim().orEmpty()
        val comma = raw.indexOf(',')
        val addrLine1 = if (comma >= 0) raw.substring(0, comma).trim() else raw
        val addrLine2 = if (comma >= 0) raw.substring(comma + 1).trim().ifBlank { null } else null
        val pinSize = ED_PIN_ICON * u
        val pinGap = 30f * u
        val addrMaxInner = (width - contentLeft - pinSize - pinGap - 30f * u).coerceAtLeast(60f * u)
        val shownAddr1 = ellipsizeTo(addrLine1, addr1Paint, addrMaxInner)
        val shownAddr2 = addrLine2?.let { ellipsizeTo(it, addr2Paint, addrMaxInner) }
        val addrLine1H = -addr1Paint.fontMetrics.ascent + addr1Paint.fontMetrics.descent
        val addrLine2H = if (shownAddr2 != null) {
            -addr2Paint.fontMetrics.ascent + addr2Paint.fontMetrics.descent
        } else {
            0f
        }
        val addrBlockHeight = if (hasAddress) {
            maxOf(pinSize, addrLine1H + ED_LINE_GAP * u + addrLine2H)
        } else {
            0f
        }

        val camSize = ED_CAM_ICON * u
        val codeRowHeight = ED_CODE_ROW * u
        val dividerW = ED_DIVIDER_W * u
        val timeDateGap = ED_TIME_DATE_GAP * u

        // Content width: the widest element, used for the horizontal rule.
        val timeBlockWidth = timePaint.measureText(time) + timeDateGap + dividerW + timeDateGap +
            max(dayPaint.measureText(dayLine), datePaint.measureText(dateLine))
        val addrBlockWidth = if (hasAddress) {
            pinSize + pinGap + maxOf(
                addr1Paint.measureText(shownAddr1),
                shownAddr2?.let { addr2Paint.measureText(it) } ?: 0f
            )
        } else {
            0f
        }
        val codeWidth = camSize + 14f * u + codePaint.measureText(code)
        val contentWidth = maxOf(timeBlockWidth, addrBlockWidth, codeWidth)

        // Stack from the bottom edge.
        val bottom = height - bottomMargin
        val codeCenter = bottom - codeRowHeight / 2f
        val addrBottom = bottom - codeRowHeight - gap
        val addrTop = addrBottom - addrBlockHeight
        val dividerY = addrTop - gap
        val timeBlockBottom = dividerY - gap
        val timeBlockTop = timeBlockBottom - timeBlockHeight
        val leftLineX = ED_LEFT_LINE * u

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(179, 255, 255, 255)
            strokeWidth = 1.2f * u
            style = Paint.Style.STROKE
        }

        // Vertical rule on the left, from the time block down to the bottom.
        canvas.drawLine(
            leftLineX,
            timeBlockTop,
            leftLineX,
            bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(153, 255, 255, 255)
                strokeWidth = 1.2f * u
                style = Paint.Style.STROKE
            }
        )

        // A. Time and date, bottom aligned within the time block.
        val timeBaseline = timeBlockBottom + timeMetrics.descent
        canvas.drawText(time, contentLeft, timeBaseline, timePaint)
        val dividerX = contentLeft + timePaint.measureText(time) + timeDateGap
        val timeCenter = timeBlockTop + timeBlockHeight / 2f
        canvas.drawLine(
            dividerX,
            timeCenter - ED_DIVIDER_H * u / 2f,
            dividerX,
            timeCenter + ED_DIVIDER_H * u / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(153, 255, 255, 255)
                strokeWidth = dividerW
                style = Paint.Style.STROKE
            }
        )
        val dateLeft = dividerX + timeDateGap
        val dateColTop = timeBlockBottom - dateColHeight
        canvas.drawText(dayLine, dateLeft, dateColTop - dayMetrics.ascent, dayPaint)
        canvas.drawText(
            dateLine,
            dateLeft,
            dateColTop - dateMetrics.ascent +
                (dayMetrics.descent - dayMetrics.ascent) + ED_LINE_GAP * u,
            datePaint
        )

        // B. Horizontal rule, as wide as the content only.
        canvas.drawLine(contentLeft, dividerY, contentLeft + contentWidth, dividerY, linePaint)

        // C. Location, to the right of the pin icon.
        if (hasAddress) {
            val addrCenter = (addrTop + addrBottom) / 2f
            drawIcon(iconContext, canvas, R.drawable.ic_pure_pin, contentLeft, addrCenter - pinSize / 2f, pinSize)
            val textLeft = contentLeft + pinSize + pinGap
            val addrTextTop = addrCenter - addrBlockHeight / 2f
            canvas.drawText(shownAddr1, textLeft, addrTextTop - addr1Paint.fontMetrics.ascent, addr1Paint)
            if (shownAddr2 != null) {
                canvas.drawText(
                    shownAddr2,
                    textLeft,
                    addrTextTop + addrLine1H + ED_LINE_GAP * u - addr2Paint.fontMetrics.ascent,
                    addr2Paint
                )
            }
        }

        // D. Bare code row at the very bottom.
        drawIcon(iconContext, canvas, R.drawable.ic_pure_camera, contentLeft, codeCenter - camSize / 2f, camSize)
        val codeMetrics = codePaint.fontMetrics
        canvas.drawText(
            code,
            contentLeft + camSize + 14f * u,
            codeCenter - (codeMetrics.ascent + codeMetrics.descent) / 2f,
            codePaint
        )

        // E. Thin decorative arc along the bottom, subtle and never clipped.
        val arcY = min(height - 6f * u, bottom + 4f * u)
        val arcPath = Path().apply {
            moveTo(leftLineX, arcY)
            quadTo(
                leftLineX + contentWidth * 0.5f,
                arcY - 16f * u,
                leftLineX + contentWidth,
                arcY
            )
        }
        canvas.drawPath(
            arcPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, 255, 255, 255)
                strokeWidth = 1f * u
                style = Paint.Style.STROKE
            }
        )
    }

    // Classic Green: serif editorial panel with a dark green translucent card.
    private val CG_FOREST = 0xFF243D30.toInt()
    private val CG_SAGE = 0xFFA8BBA5.toInt()
    private val CG_IVORY = 0xFFF3F0E5.toInt()

    private const val CG_TIME_TEXT = 96f
    private const val CG_DAY_TEXT = 38f
    private const val CG_DATE_TEXT = 32f
    private const val CG_ADDR1_TEXT = 34f
    private const val CG_ADDR2_TEXT = 27f
    private const val CG_CODE_TEXT = 32f
    private const val CG_PAD_H = 36f
    private const val CG_PAD_V = 26f
    private const val CG_LEAF = 52f
    private const val CG_RULE_H = 92f
    private const val CG_CODE_ROW = 46f
    private const val CG_CODE_GAP = 14f

    /** Serif panel with forest/sage/ivory accents and a bare code row below. */
    private fun drawClassicGreen(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long,
        iconContext: Context?
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 320f).coerceAtLeast(0.3f)
        val bottomMargin = min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val hasAddress = !address.isNullOrBlank()
        val serif = Typeface.SERIF

        fun paint(size: Float, color: Int, bold: Boolean = false): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                this.color = color
                typeface = if (bold) {
                    Typeface.create(serif, Typeface.BOLD)
                } else {
                    Typeface.create(serif, Typeface.NORMAL)
                }
                setShadowLayer(2f * u, 0f, 1f * u, Color.argb(110, 0, 0, 0))
            }

        val timePaint = paint(CG_TIME_TEXT, CG_IVORY)
        val dayPaint = paint(CG_DAY_TEXT, CG_IVORY)
        val datePaint = paint(CG_DATE_TEXT, CG_IVORY)
        val addr1Paint = paint(CG_ADDR1_TEXT, CG_IVORY)
        val addr2Paint = paint(CG_ADDR2_TEXT, CG_SAGE)
        val codePaint = paint(CG_CODE_TEXT, CG_IVORY)

        val dayLine = if (stampTimeMillis > 0L) {
            pureDayFormat.format(Date(stampTimeMillis)).removeSuffix(",")
        } else {
            ""
        }
        val dateLine = if (stampTimeMillis > 0L) StampFormat.date(stampTimeMillis, "d MMM yyyy") else ""

        // Address split at the first comma, same convention as the other templates.
        val raw = address?.replace('\n', ' ')?.trim().orEmpty()
        val comma = raw.indexOf(',')
        val addrLine1 = if (comma >= 0) raw.substring(0, comma).trim() else raw
        val addrLine2 = if (comma >= 0) raw.substring(comma + 1).trim().ifBlank { null } else null

        val padH = CG_PAD_H * u
        val padV = CG_PAD_V * u
        val leafSize = CG_LEAF * u
        val ruleH = CG_RULE_H * u
        val timeMetrics = timePaint.fontMetrics
        val dayMetrics = dayPaint.fontMetrics
        val dateMetrics = datePaint.fontMetrics
        val dateColHeight = (dayMetrics.descent - dayMetrics.ascent) +
            4f * u + (dateMetrics.descent - dateMetrics.ascent)
        val timeRowHeight = max(
            timeMetrics.descent - timeMetrics.ascent,
            max(dateColHeight, leafSize)
        )

        val pinSize = 34f * u
        val pinGap = 26f * u
        val addrLine1H = -addr1Paint.fontMetrics.ascent + addr1Paint.fontMetrics.descent
        val addrLine2H = if (addrLine2 != null) {
            -addr2Paint.fontMetrics.ascent + addr2Paint.fontMetrics.descent
        } else {
            0f
        }
        val addrBlockHeight = if (hasAddress) {
            maxOf(pinSize, addrLine1H + 6f * u + addrLine2H)
        } else {
            0f
        }
        val ruleGap = 20f * u

        // Panel width from the widest row, clamped so long text is cut not clipped.
        val timeRowWidth = leafSize + 22f * u + timePaint.measureText(time) + 30f * u +
            1.5f * u + 30f * u + max(dayPaint.measureText(dayLine), datePaint.measureText(dateLine))
        val addrInnerMax = (width * 0.62f).coerceAtLeast(240f * u)
        val shownAddr1 = ellipsizeTo(addrLine1, addr1Paint, addrInnerMax - pinSize - pinGap)
        val shownAddr2 = addrLine2?.let { ellipsizeTo(it, addr2Paint, addrInnerMax - pinSize - pinGap) }
        val addrRowWidth = if (hasAddress) {
            pinSize + pinGap + maxOf(
                addr1Paint.measureText(shownAddr1),
                shownAddr2?.let { addr2Paint.measureText(it) } ?: 0f
            )
        } else {
            0f
        }
        val panelWidth = (max(timeRowWidth, addrRowWidth) + 2 * padH)
            .coerceIn(560f * u, (width - 54f * u).coerceAtLeast(560f * u))

        val codeRowHeight = CG_CODE_ROW * u
        val codeGap = CG_CODE_GAP * u
        val panelBottom = height - bottomMargin - codeRowHeight - codeGap
        val panelTop = panelBottom - (padV + timeRowHeight + ruleGap + 1.5f * u + ruleGap +
            addrBlockHeight + padV)
        val left = 27f * u
        val radius = 26f * u

        // Dark fading scrim behind the whole block (panel + code row), no card edges.
        val scrimTop = panelTop
        val scrimBottom = panelBottom + codeGap + codeRowHeight + 10f * u
        val scrimRight = left + panelWidth * 0.62f
        val bigR = 90f * u
        val ruleY = panelTop + padV + timeRowHeight + ruleGap
        canvas.save()
        canvas.clipPath(
            Path().apply {
                moveTo(left + bigR, scrimTop)
                lineTo(left + panelWidth, scrimTop)
                lineTo(left + panelWidth, scrimBottom)
                lineTo(left, scrimBottom)
                lineTo(left, scrimTop + bigR)
                quadTo(left, scrimTop, left + bigR, scrimTop)
                close()
            }
        )
        canvas.drawRect(
            left, scrimTop, left + panelWidth, scrimBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    left, 0f, left + panelWidth, 0f,
                    intArrayOf(Color.argb(150, 10, 18, 13), Color.argb(150, 10, 18, 13), Color.argb(0, 10, 18, 13)),
                    floatArrayOf(0f, scrimRight / (left + panelWidth) - left / (left + panelWidth), 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        // Editorial frame: big round top-left corner, square bottom-left, round
        // bottom-right rising up. Top line stops partway, like the reference.
        val frameStroke = 2.5f * u
        val topEnd = left + panelWidth * 0.62f
        val frame = Path().apply {
            moveTo(topEnd, panelTop)
            lineTo(left + bigR, panelTop)
            quadTo(left, panelTop, left, panelTop + bigR)
            lineTo(left, panelBottom)
            lineTo(left + panelWidth - bigR, panelBottom)
            quadTo(left + panelWidth, panelBottom, left + panelWidth, ruleY)
        }
        canvas.drawPath(
            frame,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = frameStroke
                color = CG_SAGE
            }
        )

        var cursor = panelTop + padV
        val timeCenter = cursor + timeRowHeight / 2f

        // Small sage leaf sprig ornament.
        drawLeafSprig(canvas, left + padH, timeCenter, leafSize, CG_SAGE)

        // Big serif time, vertical rule, date column.
        val timeLeft = left + padH + leafSize + 22f * u
        canvas.drawText(time, timeLeft, timeCenter - (timeMetrics.ascent + timeMetrics.descent) / 2f, timePaint)
        val ruleX = timeLeft + timePaint.measureText(time) + 30f * u
        canvas.drawLine(
            ruleX,
            timeCenter - ruleH / 2f,
            ruleX,
            timeCenter + ruleH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 2.5f * u
                color = CG_SAGE
            }
        )
        val dateLeft = ruleX + 30f * u
        val dateColTop = timeCenter - dateColHeight / 2f
        canvas.drawText(dayLine, dateLeft, dateColTop - dayMetrics.ascent, dayPaint)
        canvas.drawText(
            dateLine,
            dateLeft,
            dateColTop - dateMetrics.ascent + (dayMetrics.descent - dayMetrics.ascent) + 4f * u,
            datePaint
        )

        // Horizontal rule between the time row and the location block.
        cursor += timeRowHeight + ruleGap
        canvas.drawLine(
            left + padH,
            cursor,
            left + panelWidth,
            cursor,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 2.5f * u
                color = CG_SAGE
            }
        )

        // Location block, always inside the frame.
        if (hasAddress) {
            cursor += ruleGap
            val addrCenter = cursor + addrBlockHeight / 2f
            drawIcon(
                iconContext, canvas, R.drawable.ic_pure_pin,
                left + padH, addrCenter - pinSize / 2f, pinSize, CG_SAGE
            )
            val textLeft = left + padH + pinSize + pinGap
            val textTop = addrCenter - addrBlockHeight / 2f
            canvas.drawText(shownAddr1, textLeft, textTop - addr1Paint.fontMetrics.ascent, addr1Paint)
            if (shownAddr2 != null) {
                canvas.drawText(
                    shownAddr2,
                    textLeft,
                    textTop + addrLine1H + 6f * u - addr2Paint.fontMetrics.ascent,
                    addr2Paint
                )
            }
        }

        // Bare code row below the panel.
        val codeCenter = panelBottom + codeGap + codeRowHeight / 2f
        val camSize = 36f * u
        drawIcon(
            iconContext, canvas, R.drawable.ic_pure_camera,
            left + 12f * u, codeCenter - camSize / 2f, camSize, CG_SAGE
        )
        val codeMetrics = codePaint.fontMetrics
        canvas.drawText(
            code,
            left + 12f * u + camSize + 20f * u,
            codeCenter - (codeMetrics.ascent + codeMetrics.descent) / 2f,
            codePaint
        )
    }

    /** Single plain leaf: filled almond shape with a stem, tilted up to the right. */
    private fun drawLeafSprig(canvas: Canvas, centerX: Float, centerY: Float, size: Float, color: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = CG_FOREST
            style = Paint.Style.STROKE
            strokeWidth = size * 0.04f
            strokeCap = Paint.Cap.ROUND
        }
        val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * 0.06f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(35f)
        val h = size * 0.5f
        val w = size * 0.26f
        // Leaf body from base (0, h*0.7) to tip (0, -h).
        canvas.drawPath(
            Path().apply {
                moveTo(0f, h * 0.7f)
                cubicTo(-w * 1.5f, h * 0.35f, -w * 1.3f, -h * 0.5f, 0f, -h)
                cubicTo(w * 1.3f, -h * 0.5f, w * 1.5f, h * 0.35f, 0f, h * 0.7f)
                close()
            },
            fill
        )
        canvas.drawLine(0f, h * 0.55f, 0f, -h * 0.65f, vein)
        canvas.drawLine(0f, h * 0.7f, 0f, h, stem)
        canvas.restore()
    }

    private val vhsTimeFormat = SimpleDateFormat("a h:mm", Locale.US)
    private val vhsDateFormat get() = SimpleDateFormat("MMM. d yyyy", AppSettings.locale())

    // VHS sizes, in units of u. Monospace caps with a red and cyan tape ghost.
    private const val VHS_LEFT = 40f
    private const val VHS_TIME_TEXT = 76f
    private const val VHS_DATE_TEXT = 44f
    private const val VHS_ADDR_TEXT = 27f
    private const val VHS_CODE_TEXT = 25f
    private const val VHS_REC_TEXT = 34f
    private const val VHS_GHOST = 1.6f

    /** VHS: camcorder on-screen display with a REC tag and chromatic ghosted monospace text. */
    private fun drawVhs(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)
        val bottomMargin = min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val left = VHS_LEFT * u

        fun paint(size: Float): TextPaint = vhsPaint(size * u)

        fun ghosted(text: String, x: Float, baseline: Float, base: TextPaint) =
            drawGhosted(canvas, text, x, baseline, base, u)

        val timePaint = paint(VHS_TIME_TEXT)
        val datePaint = paint(VHS_DATE_TEXT)
        val addrPaint = paint(VHS_ADDR_TEXT)
        val codePaint = paint(VHS_CODE_TEXT)

        val timeLine = if (stampTimeMillis > 0L) vhsTimeFormat.format(Date(stampTimeMillis)) else time
        val dateLine = if (stampTimeMillis > 0L) vhsDateFormat.format(Date(stampTimeMillis)).uppercase(AppSettings.locale()) else ""
        val maxText = (width - left * 2f).coerceAtLeast(120f * u)
        val addrLines = if (!address.isNullOrBlank()) {
            wrapText(address.replace('\n', ' ').trim().uppercase(AppSettings.locale()), addrPaint, maxText, 2)
        } else {
            emptyList()
        }
        val idLine = "ID: $code"

        fun lineH(p: TextPaint): Float = p.fontMetrics.descent - p.fontMetrics.ascent
        val gap = 6f * u

        // Stack from the bottom edge: ID, address, date, time.
        var y = height - bottomMargin
        y -= lineH(codePaint)
        ghosted(idLine, left, y - codePaint.fontMetrics.ascent, codePaint)
        for (i in addrLines.indices.reversed()) {
            y -= lineH(addrPaint) + gap
            ghosted(addrLines[i], left, y - addrPaint.fontMetrics.ascent, addrPaint)
        }
        if (dateLine.isNotEmpty()) {
            y -= lineH(datePaint) + gap
            ghosted(dateLine, left, y - datePaint.fontMetrics.ascent, datePaint)
        }
        y -= lineH(timePaint) + gap
        ghosted(timeLine, left, y - timePaint.fontMetrics.ascent, timePaint)
    }

    /** REC tag in the top left corner. */
    private fun drawVhsRec(canvas: Canvas, width: Int, height: Int) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)
        val left = VHS_LEFT * u
        val recPaint = vhsPaint(VHS_REC_TEXT * u)
        val recTop = 52f * u
        val recCenter = recTop + (recPaint.fontMetrics.descent - recPaint.fontMetrics.ascent) / 2f
        canvas.drawCircle(
            left + 12f * u, recCenter, 12f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(240, 255, 40, 50) }
        )
        drawGhosted(canvas, "REC", left + 34f * u, recTop - recPaint.fontMetrics.ascent, recPaint, u)
    }

    private fun vhsPaint(size: Float): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            color = Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.04f
        }

    /** Three passes: cyan ghost to the left, red ghost to the right, white on top. */
    private fun drawGhosted(canvas: Canvas, text: String, x: Float, baseline: Float, base: TextPaint, u: Float) {
        val ghost = VHS_GHOST * u
        val cyan = TextPaint(base).apply { color = Color.argb(150, 0, 230, 255) }
        val red = TextPaint(base).apply { color = Color.argb(150, 255, 40, 60) }
        val white = TextPaint(base).apply {
            color = Color.WHITE
            setShadowLayer(3f * u, 0f, 1f * u, Color.argb(140, 0, 0, 0))
        }
        canvas.drawText(text, x - ghost, baseline, cyan)
        canvas.drawText(text, x + ghost, baseline, red)
        canvas.drawText(text, x, baseline, white)
    }


    // Minimal Corner sizes, in units of u. White only, top right corner.
    private const val MC_RIGHT = 40f
    private const val MC_TOP = 52f
    private const val MC_ICON = 54f
    private const val MC_SMALL_ICON = 24f
    private const val MC_TEXT = 26f
    private const val MC_CODE_TEXT = 20f
    private const val MC_LINE_GAP = 9f
    private const val MC_COLUMN_GAP = 22f

    /** Minimal Corner: small white info block in the top right corner, no panel. */
    private fun drawMinimalCorner(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long,
        iconContext: Context?
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)

        fun paint(size: Float, alpha: Int, bold: Boolean): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                color = Color.argb(alpha, 255, 255, 255)
                typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
                setShadowLayer(3f * u, 0f, 1f * u, Color.argb(120, 0, 0, 0))
            }

        val textPaint = paint(MC_TEXT, 255, false)
        val codePaint = paint(MC_CODE_TEXT, 200, true)
        val dateLine = buildString {
            if (stampTimeMillis > 0L) append(StampFormat.date(stampTimeMillis, "EEEE, d MMM yyyy"))
            if (time.isNotBlank()) {
                if (isNotEmpty()) append("  \u00B7  ")
                append(time)
            }
        }
        val hasAddress = !address.isNullOrBlank()
        val small = MC_SMALL_ICON * u
        val iconGap = 12f * u
        val colGap = MC_COLUMN_GAP * u
        val iconSize = MC_ICON * u
        val right = width - MC_RIGHT * u
        val top = MC_TOP * u

        // Text column is capped so a long address wraps instead of crossing the photo.
        val maxText = (width * 0.78f - iconSize - colGap * 2f - small - iconGap).coerceAtLeast(120f * u)
        val addrLines = if (hasAddress) {
            wrapText(address!!.replace('\n', ' ').trim(), textPaint, maxText, 3)
        } else {
            emptyList()
        }
        val textM = textPaint.fontMetrics
        val lineH = textM.descent - textM.ascent
        val codeM = codePaint.fontMetrics
        val codeH = codeM.descent - codeM.ascent
        val gap = MC_LINE_GAP * u

        var columnW = textPaint.measureText(dateLine)
        addrLines.forEach { columnW = max(columnW, textPaint.measureText(it)) }
        columnW = max(columnW, codePaint.measureText(code))
        val textColW = columnW.coerceAtMost(maxText)
        val blockH = lineH + (if (addrLines.isNotEmpty()) gap + lineH * addrLines.size else 0f) + gap + codeH
        val blockH2 = max(blockH, iconSize)

        val textLeft = right - textColW
        val iconCol = textLeft - iconGap - small
        val dividerX = iconCol - colGap
        val leftIconRight = dividerX - colGap
        val leftIconLeft = leftIconRight - iconSize
        val centerY = top + blockH2 / 2f

        // Photo icon and a thin divider on the left of the info column.
        drawIcon(iconContext, canvas, R.drawable.ic_pure_image, leftIconLeft, centerY - iconSize / 2f, iconSize)
        canvas.drawLine(
            dividerX, centerY - blockH2 / 2f, dividerX, centerY + blockH2 / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 255, 255, 255)
                strokeWidth = 2f * u
            }
        )

        var y = centerY - blockH / 2f
        // Date and time line with a small calendar glyph.
        drawCalendarGlyph(canvas, iconCol, y + lineH / 2f, small)
        canvas.drawText(dateLine, textLeft, y - textM.ascent, textPaint)
        y += lineH
        if (addrLines.isNotEmpty()) {
            y += gap
            drawIcon(iconContext, canvas, R.drawable.ic_pure_pin, iconCol, y + lineH / 2f - small / 2f, small)
            addrLines.forEachIndexed { i, line ->
                canvas.drawText(line, textLeft, y + lineH * i - textM.ascent, textPaint)
            }
            y += lineH * addrLines.size
        }
        y += gap
        canvas.drawText(code, textLeft, y - codeM.ascent, codePaint)
    }

    /** Small outlined calendar, drawn directly so it stays crisp at any size. */
    private fun drawCalendarGlyph(canvas: Canvas, left: Float, centerY: Float, size: Float) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = size * 0.09f
            strokeCap = Paint.Cap.ROUND
            setShadowLayer(size * 0.1f, 0f, 1f, Color.argb(120, 0, 0, 0))
        }
        val body = RectF(left + size * 0.1f, centerY - size * 0.36f, left + size * 0.9f, centerY + size * 0.44f)
        canvas.drawRoundRect(body, size * 0.14f, size * 0.14f, stroke)
        val barY = body.top + size * 0.24f
        canvas.drawLine(body.left, barY, body.right, barY, stroke)
        canvas.drawLine(body.left + size * 0.26f, body.top - size * 0.1f, body.left + size * 0.26f, body.top + size * 0.08f, stroke)
        canvas.drawLine(body.right - size * 0.26f, body.top - size * 0.1f, body.right - size * 0.26f, body.top + size * 0.08f, stroke)
    }

    private val hudDayFormat get() = SimpleDateFormat("EEEE", AppSettings.locale())

    private const val HUD_CYAN = 0xFF3FD2F0.toInt()

    // HUD sizes, in units of u.
    private const val HUD_LEFT = 36f
    private const val HUD_CAPSULE_H = 104f
    private const val HUD_PANEL_H = 88f
    private const val HUD_BADGE_HALF = 48f
    private const val HUD_SLANT = 46f
    private const val HUD_TIME_TEXT = 76f
    private const val HUD_DATE_TEXT = 29f
    private const val HUD_ADDR1_TEXT = 35f
    private const val HUD_ADDR2_TEXT = 25f
    private const val HUD_CODE_TEXT = 24f
    private const val HUD_ADDR2_MAX_LINES = 2

    /** HUD: time capsule with a cyan arc, slanted address panel with a diamond pin badge, code row. */
    private fun drawHud(
        canvas: Canvas,
        width: Int,
        height: Int,
        time: String,
        address: String?,
        code: String,
        stampTimeMillis: Long,
        iconContext: Context?
    ) {
        val u = min(width / BASE_WIDTH, height * 0.34f / 300f).coerceAtLeast(0.3f)
        val bottomMargin = min(BOTTOM_MARGIN_BASE * u, height * 0.075f)
        val left = HUD_LEFT * u
        val cyan = HUD_CYAN

        fun paint(size: Float, alpha: Int, bold: Boolean): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                color = Color.argb(alpha, 255, 255, 255)
                typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
                setShadowLayer(3f * u, 0f, 1f * u, Color.argb(110, 0, 0, 0))
            }

        val timePaint = paint(HUD_TIME_TEXT, 255, true)
        val dayPaint = paint(HUD_DATE_TEXT, 255, false)
        val datePaint = paint(HUD_DATE_TEXT, 255, false)
        val addr1Paint = paint(HUD_ADDR1_TEXT, 255, true)
        val addr2Paint = paint(HUD_ADDR2_TEXT, 200, false)
        val codePaint = paint(HUD_CODE_TEXT, 205, true)

        val dayLine = if (stampTimeMillis > 0L) hudDayFormat.format(Date(stampTimeMillis)) else ""
        val dateLine = if (stampTimeMillis > 0L) StampFormat.date(stampTimeMillis, "d MMM yyyy") else ""

        val capsuleH = HUD_CAPSULE_H * u
        val codeRowH = 30f * u
        val gapCapsule = 8f * u
        val gapCode = 20f * u
        val hasAddress = !address.isNullOrBlank()

        // Address text: line 1 before the first comma, the rest wraps onto up to two lines.
        val badgeHalf = HUD_BADGE_HALF * u
        val slant = HUD_SLANT * u
        val badgeCx = left + badgeHalf + 6f * u
        val textLeft = badgeCx + badgeHalf + 22f * u
        val maxText = (width - textLeft - slant - 80f * u).coerceAtLeast(80f * u)
        val raw = address?.replace('\n', ' ')?.trim().orEmpty()
        val comma = raw.indexOf(',')
        val line1 = if (comma >= 0) raw.substring(0, comma).trim() else raw
        val rest = if (comma >= 0) raw.substring(comma + 1).trim() else ""
        val shown1 = ellipsizeTo(line1, addr1Paint, maxText)
        val restLines = wrapText(rest, addr2Paint, maxText, HUD_ADDR2_MAX_LINES)
        val a1 = addr1Paint.fontMetrics
        val a2 = addr2Paint.fontMetrics
        val a1H = a1.descent - a1.ascent
        val a2LineH = (a2.descent - a2.ascent) + 2f * u
        val blockH = a1H + if (restLines.isNotEmpty()) 4f * u + a2LineH * restLines.size else 0f
        val panelH = max(HUD_PANEL_H * u, blockH + 36f * u)

        // Stack from the bottom edge.
        val bottom = height - bottomMargin
        val codeCenter = bottom - codeRowH / 2f
        val panelBottom = bottom - codeRowH - gapCode
        val panelTop = panelBottom - panelH
        val capsuleBottom = (if (hasAddress) panelTop else panelBottom) - gapCapsule
        val capsuleTop = capsuleBottom - capsuleH

        // A. Time capsule: dark fill, cyan arc on the left end, thin outline.
        val padL = 42f * u
        val padR = 36f * u
        val sepGap = 26f * u
        val timeW = timePaint.measureText(time)
        val dateW = max(dayPaint.measureText(dayLine), datePaint.measureText(dateLine))
        val capsuleW = padL + timeW + sepGap * 2f + 2f * u + dateW + padR
        val capsuleRect = RectF(left, capsuleTop, left + capsuleW, capsuleBottom)
        val capsulePath = Path().apply { addRoundRect(capsuleRect, capsuleH / 2f, capsuleH / 2f, Path.Direction.CW) }
        canvas.drawPath(
            capsulePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(
                    capsuleRect.left, 0f, capsuleRect.right, 0f,
                    Color.argb(215, 4, 10, 14), Color.argb(120, 4, 10, 14), Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawPath(
            capsulePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f * u
                color = Color.argb(70, 63, 210, 240)
            }
        )
        canvas.drawArc(
            RectF(capsuleRect.left, capsuleRect.top, capsuleRect.left + capsuleH, capsuleRect.bottom),
            105f, 150f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f * u
                strokeCap = Paint.Cap.ROUND
                color = cyan
            }
        )
        val capsuleCenter = (capsuleTop + capsuleBottom) / 2f
        val timeMetrics = timePaint.fontMetrics
        val timeX = capsuleRect.left + padL
        canvas.drawText(time, timeX, capsuleCenter - (timeMetrics.ascent + timeMetrics.descent) / 2f, timePaint)
        val sepX = timeX + timeW + sepGap
        canvas.drawLine(
            sepX, capsuleCenter - 34f * u, sepX, capsuleCenter + 34f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 120, 190, 210)
                strokeWidth = 2f * u
            }
        )
        val dayM = dayPaint.fontMetrics
        val lineH = dayM.descent - dayM.ascent
        val dateTop = capsuleCenter - lineH - 1f * u
        val dateX = sepX + sepGap
        canvas.drawText(dayLine, dateX, dateTop - dayM.ascent, dayPaint)
        canvas.drawText(dateLine, dateX, dateTop + lineH + 2f * u - dayM.ascent, datePaint)

        // B. Address panel with a diamond pin badge on its left end.
        if (hasAddress) {
            val panelLeft = badgeCx
            val textW = max(
                addr1Paint.measureText(shown1),
                restLines.maxOfOrNull { addr2Paint.measureText(it) } ?: 0f
            )
            val panelRight = textLeft + textW + slant + 40f * u

            val panelPath = Path().apply {
                moveTo(panelLeft, panelTop)
                lineTo(panelRight, panelTop)
                lineTo(panelRight - slant, panelBottom)
                lineTo(panelLeft, panelBottom)
                close()
            }
            canvas.drawPath(
                panelPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    shader = LinearGradient(
                        panelLeft, 0f, panelRight, 0f,
                        Color.argb(215, 4, 10, 14), Color.argb(100, 4, 10, 14), Shader.TileMode.CLAMP
                    )
                }
            )
            canvas.drawPath(
                panelPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * u
                    strokeJoin = Paint.Join.ROUND
                    color = Color.argb(170, 63, 210, 240)
                }
            )
            // Three slashes riding the top edge near the slanted end.
            val slashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 63, 210, 240) }
            for (i in 0 until 3) {
                val x0 = panelRight - 82f * u + i * 26f * u
                canvas.drawPath(
                    Path().apply {
                        moveTo(x0, panelTop)
                        lineTo(x0 + 12f * u, panelTop - 17f * u)
                        lineTo(x0 + 24f * u, panelTop - 17f * u)
                        lineTo(x0 + 12f * u, panelTop)
                        close()
                    },
                    slashPaint
                )
            }

            val panelCenter = (panelTop + panelBottom) / 2f
            val textTop = panelCenter - blockH / 2f
            canvas.drawText(shown1, textLeft, textTop - a1.ascent, addr1Paint)
            restLines.forEachIndexed { i, line ->
                canvas.drawText(
                    line,
                    textLeft,
                    textTop + a1H + 4f * u + a2LineH * i - a2.ascent,
                    addr2Paint
                )
            }

            // Rounded diamond badge drawn after the panel so it covers its left end.
            val badgeCy = panelCenter
            val diamond = Path().apply {
                moveTo(badgeCx, badgeCy - badgeHalf)
                lineTo(badgeCx + badgeHalf, badgeCy)
                lineTo(badgeCx, badgeCy + badgeHalf)
                lineTo(badgeCx - badgeHalf, badgeCy)
                close()
            }
            val rounded = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                pathEffect = android.graphics.CornerPathEffect(12f * u)
            }
            canvas.drawPath(
                diamond,
                Paint(rounded).apply {
                    style = Paint.Style.FILL
                    color = Color.argb(235, 6, 18, 24)
                }
            )
            canvas.drawPath(
                diamond,
                Paint(rounded).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f * u
                    color = cyan
                }
            )
            // Pin: filled teardrop with a dark hole.
            val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cyan }
            canvas.drawCircle(badgeCx, badgeCy - 6f * u, 14f * u, pinPaint)
            canvas.drawPath(
                Path().apply {
                    moveTo(badgeCx - 12f * u, badgeCy + 2f * u)
                    lineTo(badgeCx + 12f * u, badgeCy + 2f * u)
                    lineTo(badgeCx, badgeCy + 22f * u)
                    close()
                },
                pinPaint
            )
            canvas.drawCircle(
                badgeCx, badgeCy - 6f * u, 5.5f * u,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(255, 6, 18, 24) }
            )
        }

        // C. Code row at the very bottom.
        val camSize = 30f * u
        val codeLeft = left + 44f * u
        drawIcon(iconContext, canvas, R.drawable.ic_pure_camera, codeLeft, codeCenter - camSize / 2f, camSize)
        val cm = codePaint.fontMetrics
        canvas.drawText(
            code,
            codeLeft + camSize + 14f * u,
            codeCenter - (cm.ascent + cm.descent) / 2f,
            codePaint
        )
    }

    private fun roundedPillPath(rect: RectF): Path = Path().apply {
        val radius = rect.height() / 2f
        addRoundRect(rect, radius, radius, Path.Direction.CW)
    }

    private fun drawDivider(
        canvas: Canvas,
        x: Float,
        centerY: Float,
        height: Float,
        width: Float
    ) {
        canvas.drawLine(
            x,
            centerY - height / 2f,
            x,
            centerY + height / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = width
                color = Color.argb(140, 255, 255, 255)
            }
        )
    }

    /** Greedy word wrap into at most [maxLines] lines; the last line is ellipsized if text remains. */
    private fun wrapText(text: String, paint: TextPaint, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isBlank()) return emptyList()
        val words = text.split(' ').filter { it.isNotEmpty() }
        val lines = mutableListOf<String>()
        var current = ""
        var index = 0
        while (index < words.size && lines.size < maxLines) {
            val word = words[index]
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                current = candidate
                index++
            } else {
                lines.add(current)
                current = ""
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines.add(current)
        if (index < words.size && lines.isNotEmpty()) {
            val tail = lines.last() + " " + words.subList(index, words.size).joinToString(" ")
            lines[lines.lastIndex] = ellipsizeTo(tail, paint, maxWidth)
        } else if (lines.isNotEmpty()) {
            lines[lines.lastIndex] = ellipsizeTo(lines.last(), paint, maxWidth)
        }
        return lines
    }

    private fun ellipsizeTo(text: String, paint: TextPaint, maxWidth: Float): String =
        if (paint.measureText(text) <= maxWidth) {
            text
        } else {
            TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        }

    private fun drawIcon(
        context: Context?,
        canvas: Canvas,
        resId: Int,
        left: Float,
        top: Float,
        size: Float,
        tint: Int = Color.WHITE
    ) {
        if (context == null) return
        val drawable = context.getDrawable(resId) ?: return
        drawable.setBounds(
            left.toInt(),
            top.toInt(),
            (left + size).toInt(),
            (top + size).toInt()
        )
        drawable.setTint(tint)
        drawable.draw(canvas)
    }
}
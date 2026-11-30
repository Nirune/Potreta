package com.nirune.potreta.stamp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Draws the bottom left stamp directly onto the photo canvas.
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
        sourceBitmap: Bitmap? = null
    ) {
        if (width <= 0 || height <= 0) return
        if (template == StampTemplate.LIQUID_GLASS) {
            drawLiquidGlass(
                canvas = canvas,
                width = width,
                height = height,
                time = time,
                address = address,
                code = code,
                stampTimeMillis = stampTimeMillis,
                sourceBitmap = sourceBitmap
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
        canvas.drawLine(27f * u, dividerY, width - 25f * u, dividerY, dividerPaint)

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
        val text = "Kode Foto: $code"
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

    private val liquidDateFormat = SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID"))

    private fun liquidDateText(millis: Long): String =
        if (millis > 0L) liquidDateFormat.format(Date(millis)) else ""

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
        sourceBitmap: Bitmap?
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
            val cutWidth = cutRight - cutLeft
            val cutHeight = cutBottom - cutTop
            if (cutWidth > 4 && cutHeight > 4) {
                var cut: Bitmap? = null
                var small: Bitmap? = null
                var blurred: Bitmap? = null
                try {
                    cut = Bitmap.createBitmap(sourceBitmap, cutLeft, cutTop, cutWidth, cutHeight)
                    small = Bitmap.createScaledBitmap(
                        cut,
                        max(1, cutWidth / 16),
                        max(1, cutHeight / 16),
                        true
                    )
                    blurred = Bitmap.createScaledBitmap(small, cutWidth, cutHeight, true)
                    val save = canvas.save()
                    canvas.clipPath(pillPath)
                    canvas.drawBitmap(blurred, cutLeft.toFloat(), cutTop.toFloat(), null)
                    canvas.restoreToCount(save)
                } catch (_: Throwable) {
                    // Memory or bounds failure: the dark fill below still shows.
                } finally {
                    blurred?.recycle()
                    if (small !== null && small !== cut) small.recycle()
                    cut?.recycle()
                }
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
}
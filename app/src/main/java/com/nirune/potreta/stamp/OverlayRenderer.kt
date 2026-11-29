package com.nirune.potreta.stamp

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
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
        code: String
    ) {
        if (width <= 0 || height <= 0) return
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
}
package com.dokandar.core.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.dokandar.core.designsystem.R as DsR
import com.dokandar.core.designsystem.theme.LightDokandarColors
import com.dokandar.core.domain.repository.ReceiptCard
import com.dokandar.core.domain.repository.ReceiptImages
import com.dokandar.core.domain.repository.ReceiptTone
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tech spec §Sharing: draws the S08 receipt card on white paper, 360 dp wide at 3× (1080 px),
 * in Hind Siliguri through Android's own text engine, so Bangla conjuncts join. Saved as
 * cacheDir/receipts/receipt.png (one file, replaced each time) and shared through the FileProvider.
 */
class AndroidReceiptImages @Inject constructor(@ApplicationContext private val context: Context) : ReceiptImages {
    private val colors = LightDokandarColors

    override suspend fun render(card: ReceiptCard): String? = withContext(Dispatchers.Default) {
        runCatching {
            val bitmap = draw(card)
            val dir = File(context.cacheDir, DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "receipt-${System.currentTimeMillis()}.png")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            FileProvider.getUriForFile(context, AndroidPhotoStore.authority(context), file).toString()
        }.getOrNull()
    }

    private fun font(id: Int, fallback: Int): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.defaultFromStyle(fallback)

    private val regular by lazy { font(DsR.font.hind_siliguri_regular, Typeface.NORMAL) }
    private val semibold by lazy { font(DsR.font.hind_siliguri_semibold, Typeface.BOLD) }
    private val bold by lazy { font(DsR.font.hind_siliguri_bold, Typeface.BOLD) }

    private fun paint(sizeSp: Float, face: Typeface, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sizeSp * SCALE
        typeface = face
        this.color = color
    }

    private fun layout(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    ) = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(align).build()

    private fun toneColor(tone: ReceiptTone): Int = when (tone) {
        ReceiptTone.GAVE -> colors.gave
        ReceiptTone.GOT -> colors.got
        ReceiptTone.MUTED -> colors.muted
        ReceiptTone.PLAIN -> colors.ink
    }.toArgb()

    /** One thing to draw at a vertical offset: a text layout at x, or a dashed rule. */
    private sealed interface Item {
        val height: Int

        data class Text(val layout: StaticLayout, val x: Float, override val height: Int = layout.height) : Item

        /** Several text layouts side by side on one line, as tall as the tallest. */
        data class Row(val parts: List<Text>) : Item {
            override val height: Int = parts.maxOf { it.height }
        }

        data class Tag(val layout: StaticLayout, val right: Float) : Item {
            override val height: Int = 0
        }

        data class Rule(override val height: Int) : Item

        data class Gap(override val height: Int) : Item
    }

    private fun draw(card: ReceiptCard): Bitmap {
        val ink = colors.ink.toArgb()
        val muted = colors.muted.toArgb()
        val pad = (PAD_DP * SCALE).toInt()
        val inner = WIDTH - pad * 2
        val items = mutableListOf<Item>()
        val gap = Item.Gap((GAP_DP * SCALE).toInt())

        // Header: shop name and phone on the left, the রসিদ tag on the right.
        val tagLayout = layout(card.tag, paint(12f, semibold, colors.primary.toArgb()), (inner * 0.3f).toInt())
        val tagWidth = tagLayout.getLineWidth(0) + 20 * SCALE
        val headWidth = (inner - tagWidth - 8 * SCALE).toInt()
        items += Item.Tag(tagLayout, (WIDTH - pad).toFloat())
        items += Item.Text(layout(card.shopName, paint(16f, semibold, ink), headWidth), pad.toFloat())
        card.shopPhone?.let { items += Item.Text(layout(it, paint(12f, regular, muted), headWidth), pad.toFloat()) }
        items += Item.Text(layout(card.subtitle, paint(13f, regular, muted), inner), pad.toFloat())
        items += gap
        items += Item.Rule((2 * SCALE).toInt())
        items += gap

        val labelWidth = (inner * 0.42f).toInt()
        val valueWidth = inner - labelWidth - (8 * SCALE).toInt()
        card.rows.forEach { row ->
            items += Item.Row(
                listOf(
                    Item.Text(layout(row.label, paint(14f, regular, muted), labelWidth), pad.toFloat()),
                    Item.Text(
                        layout(
                            row.value,
                            paint(14f, if (row.strong) semibold else regular, toneColor(row.tone)),
                            valueWidth,
                            Layout.Alignment.ALIGN_OPPOSITE,
                        ),
                        (WIDTH - pad - valueWidth).toFloat(),
                    ),
                ),
            )
            items += Item.Gap((8 * SCALE).toInt())
        }
        items += Item.Rule((2 * SCALE).toInt())
        items += gap
        val totalLabel = layout(card.totalLabel, paint(15f, semibold, ink), labelWidth)
        val totalValue =
            layout(
                card.totalValue,
                paint(22f, bold, toneColor(card.totalTone)),
                valueWidth,
                Layout.Alignment.ALIGN_OPPOSITE,
            )
        // Centre the label on the bigger amount.
        val labelOffset = ((totalValue.height - totalLabel.height) / 2f).coerceAtLeast(0f)
        items += Item.Row(
            listOf(
                Item.Text(totalLabel, pad.toFloat(), totalLabel.height + labelOffset.toInt()),
                Item.Text(totalValue, (WIDTH - pad - valueWidth).toFloat()),
            ),
        )
        items += gap
        items +=
            Item.Text(
                layout(card.footer, paint(12f, regular, muted), inner, Layout.Alignment.ALIGN_CENTER),
                pad.toFloat(),
            )

        val height = pad * 2 + items.sumOf { it.height }
        val bitmap = createBitmap(WIDTH, height)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colors.card.toArgb())
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = SCALE
            color = colors.line.toArgb()
        }
        val half = SCALE / 2
        canvas.drawRoundRect(RectF(half, half, WIDTH - half, height - half), 16 * SCALE, 16 * SCALE, border)
        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * SCALE
            color = colors.line.toArgb()
            pathEffect = DashPathEffect(floatArrayOf(6 * SCALE, 4 * SCALE), 0f)
        }
        var y = pad.toFloat()
        fun drawText(t: Item.Text, top: Float) = canvas.withTranslation(t.x, top) { t.layout.draw(this) }
        items.forEach { item ->
            when (item) {
                is Item.Text -> drawText(item, y)

                is Item.Row -> item.parts.forEachIndexed { i, part ->
                    // The total label sits lower by its centring offset.
                    val offset = if (i == 0) (part.height - part.layout.height).toFloat() / 2 else 0f
                    drawText(part, y + offset)
                }

                is Item.Tag -> {
                    val w = item.layout.getLineWidth(0) + 20 * SCALE
                    val h = item.layout.height + 4 * SCALE
                    val left = item.right - w
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.mintPale.toArgb() }
                    canvas.drawRoundRect(RectF(left, y, item.right, y + h), 10 * SCALE, 10 * SCALE, bg)
                    canvas.withTranslation(left + 10 * SCALE, y + 2 * SCALE) { item.layout.draw(this) }
                }

                is Item.Rule -> canvas.drawLine(
                    pad.toFloat(),
                    y + item.height / 2f,
                    (WIDTH - pad).toFloat(),
                    y + item.height / 2f,
                    dash,
                )

                is Item.Gap -> Unit
            }
            y += item.height
        }
        return bitmap
    }

    private companion object {
        const val DIR = "receipts"

        /** Pixels per dp: a 360 dp card becomes 1080 px, sharp in a chat. */
        const val SCALE = 3f
        const val WIDTH = 1080
        const val PAD_DP = 20
        const val GAP_DP = 12
    }
}

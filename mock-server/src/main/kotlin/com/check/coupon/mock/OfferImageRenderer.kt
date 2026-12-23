package com.check.coupon.mock

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.MultipleGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.awt.image.ConvolveOp
import java.awt.image.Kernel
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import kotlin.math.exp

/** Bump when the artwork changes, so apps don't keep showing images from their HTTP cache. */
const val IMAGE_VERSION = 2

/**
 * Draws the 4:3 image for each offer: a soft backdrop tinted by the offer's category with the product
 * photo on a white plate in the middle. Offers without a photo get a drawing of the kind of product
 * instead, so every offer has an image. No text is drawn: the app shows the name and cash back.
 */
class OfferImageRenderer(private val packshots: PackshotSource = PackshotSource.None) {

    private val cache = ConcurrentHashMap<String, ByteArray>()

    fun render(offer: OfferJson): ByteArray = cache.computeIfAbsent(offer.offerId) { draw(offer) }

    /** Whether [render] used a real photo for the offer (null until rendered). For logging and tests. */
    val usedPhoto = ConcurrentHashMap<String, Boolean>()

    private fun draw(offer: OfferJson): ByteArray {
        val palette = Palette.of(offer.category)
        val photo = packshots.load(offer)
        usedPhoto[offer.offerId] = photo != null

        val image = BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

            drawBackdrop(g, palette)
            val plate = RoundRectangle2D.Float(
                (WIDTH - PLATE) / 2f, (HEIGHT - PLATE) / 2f, PLATE.toFloat(), PLATE.toFloat(), PLATE_RADIUS, PLATE_RADIUS,
            )
            drawShadow(g, plate)
            g.color = Color.WHITE
            g.fill(plate)

            if (photo != null) {
                drawPhoto(g, photo, plate)
            } else {
                val box = Rectangle2D.Float(
                    plate.x + (PLATE - ICON) / 2f, plate.y + (PLATE - ICON) / 2f, ICON.toFloat(), ICON.toFloat(),
                )
                Illustrations.draw(g, offer.category, box, palette)
            }
        } finally {
            g.dispose()
        }
        return ByteArrayOutputStream().use { out ->
            ImageIO.write(image, "png", out)
            out.toByteArray()
        }
    }

    private fun drawBackdrop(g: Graphics2D, palette: Palette) {
        g.paint = RadialGradientPaint(
            Point2D.Float(WIDTH * 0.5f, HEIGHT * 0.42f),
            WIDTH * 0.75f,
            floatArrayOf(0f, 1f),
            arrayOf(palette.light, palette.backdrop),
            MultipleGradientPaint.CycleMethod.NO_CYCLE,
        )
        g.fillRect(0, 0, WIDTH, HEIGHT)
        // Two large, faint circles give the backdrop some depth without competing with the product.
        g.color = palette.accent.withAlpha(16)
        g.fill(Ellipse2D.Float(-WIDTH * 0.18f, HEIGHT * 0.52f, WIDTH * 0.5f, WIDTH * 0.5f))
        g.color = palette.accent.withAlpha(12)
        g.fill(Ellipse2D.Float(WIDTH * 0.7f, -HEIGHT * 0.3f, WIDTH * 0.45f, WIDTH * 0.45f))
    }

    private fun drawShadow(g: Graphics2D, plate: RoundRectangle2D.Float) {
        val pad = SHADOW_BLUR * 2
        val layer = BufferedImage(PLATE + pad * 2, PLATE + pad * 2, BufferedImage.TYPE_INT_ARGB)
        layer.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            color = Color(20, 30, 25, 70)
            fill(RoundRectangle2D.Float(pad.toFloat(), pad.toFloat(), PLATE.toFloat(), PLATE.toFloat(), PLATE_RADIUS, PLATE_RADIUS))
            dispose()
        }
        val blurred = blur(layer, SHADOW_BLUR)
        g.drawImage(blurred, (plate.x - pad).toInt(), (plate.y - pad + SHADOW_OFFSET).toInt(), null)
    }

    private fun drawPhoto(g: Graphics2D, photo: BufferedImage, plate: RoundRectangle2D.Float) {
        // The source photos are small squares on white; scale to fit the plate, keeping the aspect ratio.
        val inner = PLATE - PHOTO_INSET * 2
        val scale = minOf(inner.toFloat() / photo.width, inner.toFloat() / photo.height)
        val w = (photo.width * scale).toInt()
        val h = (photo.height * scale).toInt()
        val x = (plate.x + (PLATE - w) / 2f).toInt()
        val y = (plate.y + (PLATE - h) / 2f).toInt()
        val clip = g.clip
        g.clip(plate)
        g.drawImage(upscale(photo, w, h), x, y, null)
        g.clip = clip
    }

    /** Bicubic upscaling in two steps looks noticeably smoother than one big jump. */
    private fun upscale(src: BufferedImage, w: Int, h: Int): BufferedImage {
        var current = src
        while (current.width * 2 < w) current = resize(current, current.width * 2, current.height * 2)
        return resize(current, w, h)
    }

    private fun resize(src: BufferedImage, w: Int, h: Int): BufferedImage {
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        out.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            color = Color.WHITE
            fillRect(0, 0, w, h)
            drawImage(src, 0, 0, w, h, null)
            dispose()
        }
        return out
    }

    private fun blur(src: BufferedImage, radius: Int): BufferedImage {
        val size = radius * 2 + 1
        val sigma = radius / 2.5f
        val weights = FloatArray(size) { i -> exp(-((i - radius) * (i - radius)) / (2 * sigma * sigma)) }
        val sum = weights.sum()
        for (i in weights.indices) weights[i] /= sum
        val horizontal = ConvolveOp(Kernel(size, 1, weights), ConvolveOp.EDGE_NO_OP, null)
        val vertical = ConvolveOp(Kernel(1, size, weights), ConvolveOp.EDGE_NO_OP, null)
        return vertical.filter(horizontal.filter(src, null), null)
    }

    companion object {
        const val WIDTH = 800
        const val HEIGHT = 600
        private const val PLATE = 400
        private const val PLATE_RADIUS = 72f
        private const val PHOTO_INSET = 28
        private const val ICON = 230
        private const val SHADOW_BLUR = 22
        private const val SHADOW_OFFSET = 14
    }
}

/** Colours per category: a pale backdrop, an even paler centre, and an accent for drawings. */
internal data class Palette(val backdrop: Color, val light: Color, val accent: Color) {
    val accentDark: Color get() = accent.blend(Color.BLACK, 0.28f)
    val accentSoft: Color get() = accent.blend(Color.WHITE, 0.55f)

    companion object {
        fun of(category: String?): Palette = when (category) {
            "pantry" -> Palette(Color(0xF7E9D4), Color(0xFFFBF5), Color(0xC27A22))
            "snacks" -> Palette(Color(0xF8DFD3), Color(0xFFF8F4), Color(0xC9573A))
            "health" -> Palette(Color(0xD9EEE1), Color(0xF6FCF8), Color(0x2F8A5B))
            "household" -> Palette(Color(0xD8E7F5), Color(0xF5F9FD), Color(0x2F6DAE))
            "personal_care" -> Palette(Color(0xE6DEF6), Color(0xFAF8FE), Color(0x7656BF))
            else -> Palette(Color(0xE3E7E4), Color(0xF8FAF9), Color(0x5D6B63))
        }
    }
}

internal fun Color.withAlpha(alpha: Int) = Color(red, green, blue, alpha)

internal fun Color.blend(other: Color, amount: Float) = Color(
    (red + (other.red - red) * amount).toInt(),
    (green + (other.green - green) * amount).toInt(),
    (blue + (other.blue - blue) * amount).toInt(),
)

/**
 * Flat drawings of each kind of product, laid out on a 240x240 grid and scaled into the box they're
 * given. Shapes only, so they look the same on every machine (no fonts involved).
 */
internal object Illustrations {

    fun draw(g: Graphics2D, category: String?, box: Rectangle2D.Float, palette: Palette) {
        val saved = g.transform
        g.translate(box.x.toDouble(), box.y.toDouble())
        g.scale(box.width / 240.0, box.height / 240.0)
        when (category) {
            "pantry" -> jar(g, palette)
            "snacks" -> chipBag(g, palette)
            "health" -> bar(g, palette)
            "household" -> sprayBottle(g, palette)
            "personal_care" -> pumpBottle(g, palette)
            else -> tag(g, palette)
        }
        g.transform = saved
    }

    private fun Graphics2D.fill(shape: Shape, color: Color) {
        this.color = color
        fill(shape)
    }

    private fun label(g: Graphics2D, shape: Shape) = g.fill(shape, Color(255, 255, 255, 215))

    private fun groundShadow(g: Graphics2D, palette: Palette, cx: Float, y: Float, w: Float) =
        g.fill(Ellipse2D.Float(cx - w / 2, y, w, 14f), palette.accent.withAlpha(40))

    private fun jar(g: Graphics2D, p: Palette) {
        groundShadow(g, p, 120f, 214f, 150f)
        g.fill(RoundRectangle2D.Float(48f, 72f, 144f, 148f, 44f, 44f), p.accent)
        g.fill(RoundRectangle2D.Float(62f, 40f, 116f, 38f, 14f, 14f), p.accentDark)
        g.fill(Rectangle2D.Float(62f, 70f, 116f, 8f), p.accentDark.blend(Color.BLACK, 0.15f))
        label(g, RoundRectangle2D.Float(70f, 116f, 100f, 62f, 18f, 18f))
        g.fill(RoundRectangle2D.Float(88f, 136f, 64f, 8f, 8f, 8f), p.accentSoft)
        g.fill(RoundRectangle2D.Float(98f, 152f, 44f, 8f, 8f, 8f), p.accentSoft)
        // Highlight on the glass
        g.fill(RoundRectangle2D.Float(60f, 90f, 10f, 92f, 10f, 10f), Color(255, 255, 255, 70))
    }

    private fun chipBag(g: Graphics2D, p: Palette) {
        groundShadow(g, p, 120f, 214f, 140f)
        val bag = Path2D.Float().apply {
            moveTo(58f, 44f); lineTo(182f, 44f); lineTo(174f, 64f)
            curveTo(198f, 112f, 196f, 170f, 178f, 216f)
            lineTo(62f, 216f)
            curveTo(44f, 170f, 42f, 112f, 66f, 64f)
            closePath()
        }
        g.fill(bag, p.accent)
        g.fill(Rectangle2D.Float(58f, 30f, 124f, 22f), p.accentDark)
        g.color = Color(255, 255, 255, 120)
        g.stroke = BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val zigzag = Path2D.Float().apply {
            moveTo(62f, 46f)
            var x = 62f
            var up = true
            while (x < 178f) { x += 8f; lineTo(x, if (up) 38f else 46f); up = !up }
        }
        g.draw(zigzag)
        label(g, Ellipse2D.Float(82f, 100f, 76f, 76f))
        // A chip in the window
        g.fill(Ellipse2D.Float(98f, 118f, 44f, 38f), p.accentSoft)
        g.fill(Ellipse2D.Float(108f, 126f, 10f, 8f), Color(255, 255, 255, 160))
    }

    private fun bar(g: Graphics2D, p: Palette) {
        groundShadow(g, p, 120f, 200f, 170f)
        val saved = g.transform
        g.rotate(Math.toRadians(-18.0), 120.0, 125.0)
        g.fill(RoundRectangle2D.Float(22f, 92f, 196f, 68f, 18f, 18f), p.accent)
        // Crimped ends
        g.fill(Rectangle2D.Float(22f, 92f, 22f, 68f), p.accentDark)
        g.fill(Rectangle2D.Float(196f, 92f, 22f, 68f), p.accentDark)
        g.color = Color(255, 255, 255, 90)
        g.stroke = BasicStroke(2.5f)
        for (i in 0..5) {
            val y = 98f + i * 11f
            g.draw(Line2D.Float(26f, y, 40f, y))
            g.draw(Line2D.Float(200f, y, 214f, y))
        }
        label(g, RoundRectangle2D.Float(70f, 106f, 100f, 40f, 20f, 20f))
        // A leaf on the label
        val leaf = Path2D.Float().apply {
            moveTo(104f, 136f); curveTo(104f, 116f, 124f, 110f, 138f, 114f)
            curveTo(140f, 130f, 124f, 140f, 104f, 136f); closePath()
        }
        g.fill(leaf, p.accent)
        g.transform = saved
    }

    private fun sprayBottle(g: Graphics2D, p: Palette) {
        groundShadow(g, p, 120f, 214f, 130f)
        g.fill(RoundRectangle2D.Float(64f, 98f, 112f, 122f, 34f, 34f), p.accent)
        g.fill(Rectangle2D.Float(98f, 76f, 44f, 26f), p.accentDark)
        // Trigger head
        val head = Path2D.Float().apply {
            moveTo(84f, 76f); lineTo(84f, 48f); quadTo(84f, 36f, 98f, 36f)
            lineTo(176f, 36f); lineTo(186f, 50f); lineTo(150f, 50f); lineTo(150f, 76f); closePath()
        }
        g.fill(head, p.accentDark)
        val trigger = Path2D.Float().apply {
            moveTo(150f, 54f); lineTo(166f, 54f); quadTo(160f, 76f, 166f, 96f); lineTo(156f, 96f); quadTo(150f, 76f, 150f, 54f); closePath()
        }
        g.fill(trigger, p.accentDark.blend(Color.BLACK, 0.1f))
        label(g, RoundRectangle2D.Float(80f, 130f, 80f, 58f, 16f, 16f))
        g.fill(Ellipse2D.Float(108f, 145f, 24f, 28f), p.accentSoft)
        g.fill(RoundRectangle2D.Float(74f, 112f, 9f, 92f, 9f, 9f), Color(255, 255, 255, 70))
    }

    private fun pumpBottle(g: Graphics2D, p: Palette) {
        groundShadow(g, p, 120f, 214f, 130f)
        g.fill(RoundRectangle2D.Float(66f, 96f, 108f, 124f, 40f, 40f), p.accent)
        g.fill(RoundRectangle2D.Float(96f, 76f, 48f, 24f, 8f, 8f), p.accentDark)
        g.fill(Rectangle2D.Float(113f, 48f, 14f, 30f), p.accentDark)
        g.fill(RoundRectangle2D.Float(92f, 34f, 64f, 18f, 10f, 10f), p.accentDark)
        g.fill(RoundRectangle2D.Float(146f, 38f, 34f, 10f, 8f, 8f), p.accentDark)
        label(g, RoundRectangle2D.Float(82f, 128f, 76f, 62f, 18f, 18f))
        // A drop on the label
        val drop = Path2D.Float().apply {
            moveTo(120f, 140f); curveTo(132f, 156f, 136f, 162f, 136f, 168f)
            curveTo(136f, 178f, 128f, 182f, 120f, 182f); curveTo(112f, 182f, 104f, 178f, 104f, 168f)
            curveTo(104f, 162f, 108f, 156f, 120f, 140f); closePath()
        }
        g.fill(drop, p.accentSoft)
        g.fill(RoundRectangle2D.Float(76f, 112f, 9f, 90f, 9f, 9f), Color(255, 255, 255, 70))
    }

    private fun tag(g: Graphics2D, p: Palette) {
        groundShadow(g, p, 120f, 196f, 150f)
        val ticket = Path2D.Float().apply {
            moveTo(40f, 70f); lineTo(200f, 70f); lineTo(200f, 104f)
            quadTo(184f, 120f, 200f, 136f); lineTo(200f, 170f); lineTo(40f, 170f); lineTo(40f, 136f)
            quadTo(56f, 120f, 40f, 104f); closePath()
        }
        g.fill(ticket, p.accent)
        g.color = Color(255, 255, 255, 200)
        g.stroke = BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, floatArrayOf(6f, 10f), 0f)
        g.draw(Line2D.Float(150f, 80f, 150f, 160f))
        g.stroke = BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(78f, 142f, 118f, 98f))
        g.fill(Ellipse2D.Float(74f, 94f, 18f, 18f))
        g.fill(Ellipse2D.Float(104f, 128f, 18f, 18f))
    }
}

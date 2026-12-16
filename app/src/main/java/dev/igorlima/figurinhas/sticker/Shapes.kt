package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class ShapeKind { CIRCLE, SQUARE, HEART, STAR }

const val SHAPE_MIN_SIZE = 0.2f
const val SHAPE_MAX_SIZE = 1f

/**
 * Forma pronta sobre a foto. [cx]/[cy] em coordenadas da foto (0..1); [size] é o lado da forma
 * como fração do lado menor da foto.
 */
data class ShapeSpec(
    val kind: ShapeKind = ShapeKind.CIRCLE,
    val cx: Float = 0.5f,
    val cy: Float = 0.5f,
    val size: Float = 0.7f,
) {
    /** Tamanho entre 20% e 100%; centro dentro da foto, então no máximo metade da forma fica para fora. */
    fun clamped() = copy(
        cx = cx.coerceIn(0f, 1f),
        cy = cy.coerceIn(0f, 1f),
        size = size.coerceIn(SHAPE_MIN_SIZE, SHAPE_MAX_SIZE),
    )
}

/** Quadrado onde a forma é desenhada, em pixels da foto. */
fun shapeBox(w: Int, h: Int, spec: ShapeSpec): RectF {
    val lado = spec.size * min(w, h)
    val x = spec.cx * w
    val y = spec.cy * h
    return RectF(x - lado / 2, y - lado / 2, x + lado / 2, y + lado / 2)
}

/** Contorno da forma inscrita em [box]. */
fun shapePath(kind: ShapeKind, box: RectF): Path {
    val p = Path()
    when (kind) {
        ShapeKind.CIRCLE -> p.addOval(box, Path.Direction.CW)
        ShapeKind.SQUARE -> p.addRect(box, Path.Direction.CW)
        ShapeKind.HEART -> {
            // Desenhado num quadrado 0..1 e depois levado para o box.
            p.moveTo(0.5f, 0.25f)
            p.cubicTo(0.5f, 0.10f, 0.35f, 0.0f, 0.22f, 0.02f)
            p.cubicTo(0.06f, 0.05f, 0.0f, 0.24f, 0.04f, 0.40f)
            p.cubicTo(0.10f, 0.58f, 0.35f, 0.78f, 0.5f, 0.95f)
            p.cubicTo(0.65f, 0.78f, 0.90f, 0.58f, 0.96f, 0.40f)
            p.cubicTo(1.0f, 0.24f, 0.94f, 0.05f, 0.78f, 0.02f)
            p.cubicTo(0.65f, 0.0f, 0.5f, 0.10f, 0.5f, 0.25f)
            p.close()
            p.transform(Matrix().apply { setRectToRect(RectF(0f, 0f, 1f, 1f), box, Matrix.ScaleToFit.FILL) })
        }
        ShapeKind.STAR -> {
            val raio = box.width() / 2
            val interno = raio * 0.45f
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) raio else interno
                val ang = Math.toRadians(-90.0 + i * 36.0)
                val x = box.centerX() + (cos(ang) * r).toFloat()
                val y = box.centerY() + (sin(ang) * r).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }
    }
    return p
}

/** Máscara da forma no tamanho da foto: opaca dentro, transparente fora. */
fun shapeMask(w: Int, h: Int, spec: ShapeSpec): Bitmap {
    val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(mask).drawPath(shapePath(spec.kind, shapeBox(w, h, spec)), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    return mask
}

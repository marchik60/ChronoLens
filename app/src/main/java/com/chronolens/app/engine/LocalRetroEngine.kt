package com.chronolens.app.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.Random

object LocalRetroEngine {

    data class DeviceSpecs(
        val totalRamGb: Float,
        val supportsHeavyLocalDiffusion: Boolean
    )

    fun inspectDevice(context: Context): DeviceSpecs {
        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager.getMemoryInfo(memInfo)
        val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        return DeviceSpecs(
            totalRamGb = totalGb,
            supportsHeavyLocalDiffusion = totalGb >= 7.5f
        )
    }

    /**
     * Мгновенная локальная стилизация фото под выбранный год (работает на любом смартфоне за <1 сек)
     */
    fun applyEraAtmosphere(source: Bitmap, year: Int, deepMode: Boolean): Bitmap {
        val width = source.width
        val height = source.height
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val colorMatrix = ColorMatrix()
        when {
            year < 1925 -> {
                // Дореволюционная сепия / дагерротип
                val sepia = ColorMatrix(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 12f,
                        0.349f, 0.686f, 0.168f, 0f, 6f,
                        0.272f, 0.534f, 0.131f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                colorMatrix.postConcat(sepia)
            }
            year in 1925..1955 -> {
                // Контрастный серебряно-желатиновый ч/б снимок
                colorMatrix.setSaturation(0.08f)
                val contrast = ColorMatrix(
                    floatArrayOf(
                        1.25f, 0f, 0f, 0f, -20f,
                        0f, 1.25f, 0f, 0f, -20f,
                        0f, 0f, 1.25f, 0f, -20f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                colorMatrix.postConcat(contrast)
            }
            year in 1956..1985 -> {
                // Советская цветная плёнка «Свема» (тёплые охристые и бирюзовые оттенки)
                colorMatrix.setSaturation(0.75f)
                val warmFilm = ColorMatrix(
                    floatArrayOf(
                        1.08f, 0.05f, 0f, 0f, 10f,
                        0f, 1.02f, 0.03f, 0f, 5f,
                        0f, 0.04f, 0.88f, 0f, -5f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                colorMatrix.postConcat(warmFilm)
            }
            else -> {
                // Выцветший архив 90-х
                colorMatrix.setSaturation(0.85f)
            }
        }

        paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)

        // Виньетирование старого объектива
        val radius = (maxOf(width, height) * 0.78f).coerceAtLeast(1f)
        val vignette = RadialGradient(
            width / 2f,
            height / 2f,
            radius,
            intArrayOf(0x00000000, if (deepMode) 0x88140E08.toInt() else 0x55140E08),
            floatArrayOf(0.55f, 1.0f),
            Shader.TileMode.CLAMP
        )
        val vignettePaint = Paint().apply { shader = vignette }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)

        // Зерно фотоплёнки
        val grainPaint = Paint().apply {
            color = if (year < 1955) 0x22FFF3DC else 0x18FFFFFF
            strokeWidth = 1.5f
        }
        val rnd = Random(year.toLong())
        val grainCount = (width * height) / 90
        for (i in 0 until grainCount) {
            val gx = rnd.nextInt(width).toFloat()
            val gy = rnd.nextInt(height).toFloat()
            canvas.drawPoint(gx, gy, grainPaint)
        }

        return result
    }
}

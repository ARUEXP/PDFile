package com.smartpdf.reader.engine

import android.graphics.*
import com.smartpdf.reader.model.DarkModeEngine

/**
 * High-fidelity Smart OLED Inversion Engine.
 * Inverts full luminance range while maintaining chrominance (hue & saturation).
 * Light backgrounds (white or light blue/grey code containers) invert to dark backgrounds,
 * while dark code/table text inverts to clear, legible light text.
 */
object SmartDarkFilterEngine {

    /**
     * Hue-Preserving Smart OLED Matrix (Invert Luminance + 180° Hue Rotation):
     * Converts white backgrounds to pure AMOLED #000000 and dark text to crisp light text,
     * while rotating hue back 180° so original colors (blue, red, green, etc.) stay true to
     * their original hue with lighter, legible tones.
     */
    private val SmartOledColorMatrix: ColorMatrix by lazy {
        val invert = ColorMatrix(
            floatArrayOf(
                -1.0f,  0.0f,  0.0f, 0.0f, 255.0f,
                 0.0f, -1.0f,  0.0f, 0.0f, 255.0f,
                 0.0f,  0.0f, -1.0f, 0.0f, 255.0f,
                 0.0f,  0.0f,  0.0f, 1.0f,   0.0f
            )
        )
        // Standard 180-degree hue rotation matrix around luminance axis (0.213, 0.715, 0.072)
        val hueRotate180 = ColorMatrix(
            floatArrayOf(
                -0.574f,  1.430f,  0.144f, 0f, 0f,
                 0.426f,  0.430f,  0.144f, 0f, 0f,
                 0.426f,  1.430f, -0.856f, 0f, 0f,
                 0.000f,  0.000f,  0.000f, 1f, 0f
            )
        )
        invert.postConcat(hueRotate180)
        invert
    }

    private val oledPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(SmartOledColorMatrix)
            isSubpixelText = true
        }
    }

    /**
     * Shadow Removal & Dynamic Tone Cleansing Matrix:
     * Raises mid-tone and low-contrast shadow regions to pure baseline
     * while retaining crisp black text on white or light text on AMOLED black.
     */
    private val shadowRemovalMatrix: ColorMatrix by lazy {
        val contrast = 1.35f
        val brightness = 28f
        val cm = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, brightness,
                0f, contrast, 0f, 0f, brightness,
                0f, 0f, contrast, 0f, brightness,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm
    }

    private val shadowRemovalPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(shadowRemovalMatrix)
            isSubpixelText = true
        }
    }

    fun applySmartOledFast(source: Bitmap, engine: DarkModeEngine, removeShadows: Boolean = false): Bitmap {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        if (engine == DarkModeEngine.SMART_OLED) {
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(source, 0f, 0f, oledPaint)
            if (removeShadows) {
                // Apply shadow removal pass to eliminate gray scan shadows
                canvas.drawBitmap(output, 0f, 0f, shadowRemovalPaint)
            }
        } else {
            // Original light mode
            canvas.drawColor(Color.WHITE)
            if (removeShadows) {
                canvas.drawBitmap(source, 0f, 0f, shadowRemovalPaint)
            } else {
                canvas.drawBitmap(source, 0f, 0f, null)
            }
        }

        return output
    }
}

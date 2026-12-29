package com.androidisland.app.util

import android.content.Context
import android.os.Build
import android.view.DisplayCutout
import com.androidisland.app.model.CutoutMetrics
import com.androidisland.app.model.CutoutProfile

object CutoutHelper {

    fun isPixel9Family(): Boolean {
        val model = Build.MODEL.orEmpty().lowercase()
        val device = Build.DEVICE.orEmpty().lowercase()
        return model.contains("pixel 9") ||
            device in setOf("tokay", "caiman", "komodo", "comet")
    }

    fun resolveCutoutMetrics(
        context: Context,
        profile: CutoutProfile,
        displayWidthPx: Int,
        displayCutout: DisplayCutout?
    ): CutoutMetrics {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val widthPx = displayWidthPx.coerceAtLeast(1)

        return when (profile) {
            CutoutProfile.PIXEL_9 -> CutoutMetrics(
                centerXRatio = 0.5f,
                topDp = 15f,
                heightDp = 34f,
                cutoutWidthDp = 30f,
                centerYDp = 32f,
                detected = true,
                sourceLabel = "Pixel 9 Preset"
            )
            CutoutProfile.CENTER -> CutoutMetrics(
                centerXRatio = 0.5f,
                topDp = 10f,
                heightDp = 30f,
                cutoutWidthDp = 30f,
                centerYDp = 25f,
                detected = false,
                sourceLabel = "Center Punch-Hole"
            )
            CutoutProfile.LEFT -> CutoutMetrics(
                centerXRatio = 0.14f,
                topDp = 10f,
                heightDp = 30f,
                cutoutWidthDp = 32f,
                centerYDp = 25f,
                detected = false,
                sourceLabel = "Left Punch-Hole"
            )
            CutoutProfile.RIGHT -> CutoutMetrics(
                centerXRatio = 0.86f,
                topDp = 10f,
                heightDp = 30f,
                cutoutWidthDp = 32f,
                centerYDp = 25f,
                detected = false,
                sourceLabel = "Right Punch-Hole"
            )
            CutoutProfile.CUSTOM -> CutoutMetrics(
                centerXRatio = 0.5f,
                topDp = 10f,
                heightDp = 30f,
                cutoutWidthDp = 30f,
                centerYDp = 25f,
                detected = false,
                sourceLabel = "Custom Offset"
            )
            CutoutProfile.AUTO -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && displayCutout != null) {
                    val topRect = displayCutout.boundingRects
                        .filter { !it.isEmpty && it.top <= (displayCutout.safeInsetTop + (40 * density).toInt()) }
                        .minByOrNull { it.top }

                    if (topRect != null) {
                        val centerRatio = (topRect.exactCenterX() / widthPx.toFloat()).coerceIn(0.08f, 0.92f)
                        val topDp = (topRect.top / density).coerceIn(2f, 36f)
                        val heightDp = (topRect.height() / density).coerceIn(22f, 44f)
                        val cutoutWidthDp = (topRect.width() / density).coerceIn(22f, 120f)
                        val centerYDp = (topRect.exactCenterY() / density).coerceIn(14f, 44f)
                        return CutoutMetrics(
                            centerXRatio = centerRatio,
                            topDp = topDp,
                            heightDp = heightDp,
                            cutoutWidthDp = cutoutWidthDp,
                            centerYDp = centerYDp,
                            detected = true,
                            sourceLabel = if (isPixel9Family()) {
                                "Detected (Pixel 9)"
                            } else {
                                "Detected (${Build.MODEL})"
                            }
                        )
                    }
                }

                // Fallback tailored to Pixel 9 if auto-inset unavailable yet
                if (isPixel9Family()) {
                    CutoutMetrics(
                        centerXRatio = 0.5f,
                        topDp = 15f,
                        heightDp = 34f,
                        cutoutWidthDp = 30f,
                        centerYDp = 32f,
                        detected = true,
                        sourceLabel = "Pixel 9 Default"
                    )
                } else {
                    CutoutMetrics(
                        centerXRatio = 0.5f,
                        topDp = 10f,
                        heightDp = 30f,
                        cutoutWidthDp = 30f,
                        centerYDp = 25f,
                        detected = false,
                        sourceLabel = "Default Center"
                    )
                }
            }
        }
    }
}

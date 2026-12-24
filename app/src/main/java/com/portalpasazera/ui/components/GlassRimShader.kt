package com.portalpasazera.ui.components

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

/**
 * AGSL specular rim + dither overlay for glass surfaces (Android 13+).
 *
 * The shader is a single cached [RuntimeShader] reused by every card: its
 * size/colour uniforms are written right before each draw (draws are
 * sequential on the main thread), and the [Paint] is cached too, so nothing
 * is recreated during composition or per frame.
 *
 * On older APIs, or if the shader fails to compile, the modifier is a no-op
 * and the surface keeps its gradient + border fallback.
 */
fun Modifier.glassRim(
    rimColor: Color,
    rimAlpha: Float,
    ditherAmount: Float = 1.5f / 255f
): Modifier {
    if (!GlassEffects.rimEnabled()) return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    return drawBehind {
        GlassRimShader.draw(
            width = size.width,
            height = size.height,
            rimColor = rimColor,
            rimAlpha = rimAlpha,
            ditherAmount = ditherAmount,
            drawRect = { paint -> drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) } }
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object GlassRimShader {

    private const val AGSL = """
uniform float2 size;
uniform half3 rimColor;
uniform half rimAlpha;
uniform half ditherAmount;

half4 main(float2 fragCoord) {
    float2 safeSize = max(size, float2(1.0, 1.0));
    float2 p = fragCoord / safeSize;
    float edge = min(min(fragCoord.x, safeSize.x - fragCoord.x), min(fragCoord.y, safeSize.y - fragCoord.y));
    float top = 1.0 - smoothstep(0.0, 0.9, p.y);
    float left = 1.0 - smoothstep(0.0, 0.9, p.x);
    float directional = 0.4 + 0.6 * max(top, left * 0.7);
    float rim = (1.0 - smoothstep(0.0, 3.0, edge)) * directional;
    float inner = (1.0 - smoothstep(0.0, 22.0, fragCoord.y)) * 0.04;
    float noise = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    float dither = noise * float(ditherAmount);
    float alpha = clamp(rim * float(rimAlpha) + inner + abs(dither), 0.0, 1.0);
    half3 color = rimColor + half3(half(dither), half(dither), half(dither));
    return half4(color, half(alpha));
}
"""

    private var shader: RuntimeShader? = null
    private var failed = false
    private val paint = Paint().apply { isAntiAlias = true }

    fun draw(
        width: Float,
        height: Float,
        rimColor: Color,
        rimAlpha: Float,
        ditherAmount: Float,
        drawRect: (Paint) -> Unit
    ) {
        if (failed || width <= 0f || height <= 0f) return
        val runtimeShader = shader ?: createShader() ?: return
        try {
            runtimeShader.setFloatUniform("size", width, height)
            runtimeShader.setFloatUniform("rimColor", rimColor.red, rimColor.green, rimColor.blue)
            runtimeShader.setFloatUniform("rimAlpha", rimAlpha)
            runtimeShader.setFloatUniform("ditherAmount", ditherAmount)
            paint.shader = runtimeShader
            drawRect(paint)
        } catch (error: Throwable) {
            // Never let a driver-specific shader failure crash the UI.
            failed = true
        }
    }

    private fun createShader(): RuntimeShader? {
        if (failed) return null
        val created = try {
            RuntimeShader(AGSL)
        } catch (error: Throwable) {
            null
        }
        if (created == null) {
            failed = true
            return null
        }
        shader = created
        return created
    }
}

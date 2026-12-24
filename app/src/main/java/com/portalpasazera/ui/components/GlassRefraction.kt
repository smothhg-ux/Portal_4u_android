package com.portalpasazera.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

// Rounded-rectangle SDF lens inspired by QWEA0/Liquid-Glass-Android (MIT).
// The input is the blurred backdrop layer. Foreground content is drawn separately.
private const val REFRACTION = """
uniform shader background;
uniform float2 extent;
uniform float2 light;
uniform float corner;
uniform float density;
half4 main(float2 p) {
    float2 sz = max(extent, float2(1.0));
    float radius = min(corner, min(sz.x, sz.y) * 0.5);
    float2 q = abs(p - sz * 0.5) - (sz * 0.5 - radius);
    float d = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    float2 n = normalize(max(q, float2(0.001)) + (max(q.x, q.y) < 0.0 ? (q.x > q.y ? float2(1.0,0.0) : float2(0.0,1.0)) : float2(0.0))) * sign(p - sz * 0.5);
    float band = clamp(1.0 + d / (13.0 * density), 0.0, 1.0);
    float bend = 7.0 * density * band * band;
    float2 base = p - n * bend;
    half4 c = background.eval(base);
    half r = background.eval(base - n * bend * 0.045).r;
    half b = background.eval(base + n * bend * 0.045).b;
    float angle = dot(n, light);
    float edge = 1.0 - smoothstep(0.0, 1.35 * density, abs(d));
    float specular = pow(abs(angle), 5.0);
    float highlight = (0.09 + specular * 0.58) * edge;
    float reflection = (0.025 + 0.095 * specular) * band * band;
    float sky = 0.032 * (1.0 - smoothstep(0.0, sz.y * 0.68, p.y));
    float noise = (fract(sin(dot(p, float2(12.9898,78.233))) * 43758.5453) - 0.5) / 255.0;
    return half4(clamp(half3(r, c.g, b) + half3(highlight + reflection + sky + noise), half3(0.0), half3(1.0)), c.a);
}
"""

/** Apply to the backdrop only. The shader is retained for the lifetime of the surface. */
@Composable
fun Modifier.refractedGlass(radius: Dp = 20.dp): Modifier {
    if (Build.VERSION.SDK_INT < 33 || !GlassEffects.canBlur()) return this
    val shader = remember { runCatching { RuntimeShader(REFRACTION) }
        .onFailure { android.util.Log.w("PortalGlass", "Shader unavailable", it) }.getOrNull() }
        ?: return this
    return graphicsLayer {
        if (size.width > 0 && size.height > 0) {
            renderEffect = try {
                shader.setFloatUniform("extent", size.width, size.height)
                shader.setFloatUniform("corner", radius.toPx())
                shader.setFloatUniform("density", density)
                val light = GlassLight.direction
                shader.setFloatUniform("light", light.first, light.second)
                RenderEffect.createRuntimeShaderEffect(shader, "background").asComposeRenderEffect()
            } catch (_: RuntimeException) { null }
        }
    }
}

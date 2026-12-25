package com.portalpasazera.ui.components

import androidx.compose.ui.unit.dp
import com.portalpasazera.ui.prism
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
uniform float press;
uniform float clarity;
uniform float3 spectrum;
half4 main(float2 p) {
    float2 sz = max(extent, float2(1.0));
    float radius = min(corner, min(sz.x, sz.y) * 0.5);
    float2 q = abs(p - sz * 0.5) - (sz * 0.5 - radius);
    float d = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    float2 n = normalize(max(q, float2(0.001)) + (max(q.x, q.y) < 0.0 ? (q.x > q.y ? float2(1.0,0.0) : float2(0.0,1.0)) : float2(0.0))) * sign(p - sz * 0.5);
    float band = clamp(1.0 + d / (13.0 * density), 0.0, 1.0);
    float bend = (4.0 + clarity * 5.0 + press * 4.0) * density * band * band;
    float2 base = p - n * bend;
    half4 c = background.eval(base);
    half r = background.eval(base - n * bend * (0.025 + clarity * 0.105)).r;
    half b = background.eval(base + n * bend * (0.025 + clarity * 0.105)).b;
    // Break up straight reflections into opposing arcs that move with device tilt.
    float2 uv = p / sz - 0.5;
    float2 normal = normalize(n + uv * 1.55);
    float angle = dot(normal, light);
    float edge = 1.0 - smoothstep(0.0, 1.05 * density, abs(d));
    float specular = pow(clamp(abs(angle), 0.0, 1.0), 9.0);
    float highlight = (0.055 + specular * (angle > 0.0 ? 0.49 : 0.30)) * edge;
    float reflection = (0.012 + press * 0.045 + 0.075 * specular) * band * band;
    float glint = pow(clamp(1.0 - abs(dot(uv, float2(1.0,0.42)) - light.x*0.62),0.0,1.0), 8.0);
    float frost = clarity * (0.32 * glint * edge + 0.10 * band * band * specular);
    float sky = 0.024 * (1.0 - smoothstep(0.0, sz.y * 0.76, p.y));
    float noise = (fract(sin(dot(p, float2(12.9898,78.233))) * 43758.5453) - 0.5) / 255.0;
    return half4(clamp(half3(r, c.g, b) + half3(spectrum * frost) + half3(highlight + reflection + sky + noise), half3(0.0), half3(1.0)), c.a);
}
"""

/** Apply to the backdrop only. The shader is retained for the lifetime of the surface. */
@Composable
fun Modifier.refractedGlass(radius: Dp = 20.dp, pressure: androidx.compose.runtime.State<Float>? = null): Modifier {
    if (Build.VERSION.SDK_INT < 33 || !GlassEffects.canBlur() || com.portalpasazera.ui.LocalVision.current.eco) return this
    val vision = com.portalpasazera.ui.LocalVision.current
    val spectrum = com.portalpasazera.ui.animatedTint(vision.prism().a)
    val shader = remember { runCatching { RuntimeShader(REFRACTION) }
        .onFailure { android.util.Log.w("PortalGlass", "Shader unavailable", it) }.getOrNull() }
        ?: return this
    return graphicsLayer {
        if (size.width > 0 && size.height > 0) {
            renderEffect = try {
                shader.setFloatUniform("extent", size.width, size.height)
                shader.setFloatUniform("corner", radius.toPx())
                shader.setFloatUniform("density", density)
                shader.setFloatUniform("press",pressure?.value ?: 0f)
                shader.setFloatUniform("clarity",vision.facets.toFloat()/100f)
                val color=spectrum.value
                shader.setFloatUniform("spectrum",color.red,color.green,color.blue)
                val light = if(vision.animate) GlassLight.direction else (-.45f to -.89f)
                shader.setFloatUniform("light", light.first, light.second)
                RenderEffect.createRuntimeShaderEffect(shader, "background").asComposeRenderEffect()
            } catch (_: RuntimeException) { null }
        }
    }
}

#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:oit.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif

uniform sampler2D Sampler0;
#ifdef IMPROVED_FOG
uniform sampler2D SkySampler;
#ifdef CLOUDS_IN_FOG
uniform sampler2D CloudsSampler;
uniform sampler2D CloudsDepthSampler;
#endif
#endif

#ifdef CHECK_WATER_MASK
uniform sampler2D WaterMaskSampler;
#endif

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in float chunkVisibility;
layout(location = 5) flat in float frLiquido;
layout(location = 6) in vec3 frPos;
layout(location = 7) in vec3 frMundo;
layout(location = 8) in float frLuz;

const float FR_TAU = 6.2831853;

// Pendiente de la superficie: olas mas ondas pequenas
vec2 frPendiente(vec2 p, float t) {
    vec2 g = vec2(0.0);
    g += vec2(13.0, 5.0) * 0.0040 * cos(FR_TAU * ((13.0 * p.x + 5.0 * p.y) / 64.0 + 520.0 * t));
    g += vec2(-7.0, 17.0) * 0.0028 * cos(FR_TAU * ((17.0 * p.y - 7.0 * p.x) / 64.0 + 700.0 * t));
    g += vec2(23.0, 23.0) * 0.0012 * cos(FR_TAU * (23.0 * (p.x + p.y) / 64.0 - 900.0 * t));
    g += vec2(41.0, -19.0) * 0.0010 * cos(FR_TAU * ((41.0 * p.x - 19.0 * p.y) / 64.0 + 1500.0 * t));
    g += vec2(11.0, 47.0) * 0.0009 * cos(FR_TAU * ((11.0 * p.x + 47.0 * p.y) / 64.0 - 1700.0 * t));
    return g;
}

vec4 frAgua(vec3 tinte) {
    vec3 cara = normalize(cross(dFdx(frPos), dFdy(frPos)));
    vec3 ojo = normalize(-frPos);
    if (dot(cara, ojo) < 0.0) cara = -cara;
    vec3 n = cara;
    float espuma = 0.0;
    if (abs(cara.y) > 0.6) {
        vec2 g = frPendiente(frMundo.xz, GameTime);
        n = normalize(vec3(-g.x, 1.0, -g.y)) * (cara.y < 0.0 ? -1.0 : 1.0);
    } else {
        // Cascadas y orillas: hilos que bajan
        float u = frMundo.x + frMundo.z;
        float columnas = sin(FR_TAU * 37.0 * u / 64.0) + sin(FR_TAU * 59.0 * u / 64.0 + 1.7);
        float baja = 0.5 + 0.5 * sin(FR_TAU * (20.0 * frMundo.y / 64.0 + 2000.0 * GameTime)
                                     + 2.5 * sin(FR_TAU * 23.0 * u / 64.0));
        espuma = (0.12 + 0.4 * smoothstep(0.3, 1.7, columnas)) * baja;
    }
    float frente = clamp(dot(n, ojo), 0.0, 1.0);
    float fresnel = pow(1.0 - frente, 3.0);
    vec3 medio = normalize(ojo + vec3(0.35, 0.85, 0.4));
    float brillo = 0.8 * pow(max(dot(n, medio), 0.0), 48.0);
    float fondo = 0.93 + 0.07 * sin(FR_TAU * (9.0 * frMundo.x / 64.0 + 200.0 * GameTime))
                            * sin(FR_TAU * (11.0 * frMundo.z / 64.0 - 260.0 * GameTime));
    vec3 blanco = vec3(0.88, 0.94, 1.0) * frLuz;
    float claro = clamp(0.8 * fresnel + brillo + espuma, 0.0, 1.0);
    vec3 rgb = mix(tinte * vec3(0.9, 1.0, 1.08) * fondo, blanco, claro);
    float alfa = clamp(0.78 + 0.18 * fresnel + 0.35 * brillo + 0.35 * espuma, 0.0, 0.96);
    // Desde abajo se tiene que poder ver hacia fuera
    if (abs(cara.y) > 0.6 && cara.y < 0.0) alfa *= 0.6;
    return vec4(rgb, alfa);
}

vec4 frLava(vec3 luz) {
    vec3 p = frMundo;
    float t = GameTime;
    float a = sin(FR_TAU * (9.0 * p.x / 64.0 + 4.0 * p.y / 64.0) + 2.5 * sin(FR_TAU * (11.0 * p.z / 64.0 + 90.0 * t)));
    float b = sin(FR_TAU * (8.0 * p.z / 64.0 + 6.0 * p.y / 64.0) + 2.5 * sin(FR_TAU * (13.0 * p.x / 64.0 - 70.0 * t)));
    float c = sin(FR_TAU * (27.0 * (p.x + p.z) / 64.0 + 21.0 * p.y / 64.0 + 150.0 * t))
            * sin(FR_TAU * (23.0 * (p.x - p.z) / 64.0 - 110.0 * t));
    float calor = smoothstep(-0.6, 0.75, a * b + 0.35 * c);
    vec3 costra = vec3(0.34, 0.06, 0.02);
    vec3 roja = vec3(0.92, 0.30, 0.03);
    vec3 amarilla = vec3(1.0, 0.80, 0.22);
    vec3 rgb = calor < 0.55 ? mix(costra, roja, calor / 0.55) : mix(roja, amarilla, (calor - 0.55) / 0.45);
    return vec4(rgb * luz, 1.0);
}

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float ENVIRONMENTAL_BACKGROUND_BLEND_START = 0.9;

#ifdef IMPROVED_FOG
vec3 sampleBackgroundColor(ivec2 pixelCoords) {
    vec3 skyColor = texelFetch(SkySampler, pixelCoords, 0).rgb;
    #ifdef CLOUDS_IN_FOG
    vec4 cloudColor = texelFetch(CloudsSampler, pixelCoords, 0);
    float cloudDepth = texelFetch(CloudsDepthSampler, pixelCoords, 0).r;
    float cloudsBehind = step(cloudDepth, gl_FragCoord.z);
    return mix(skyColor, cloudColor.rgb / (cloudColor.a > 0.0 ? cloudColor.a : 1.0), cloudColor.a * cloudsBehind);
    #else
    return skyColor;
    #endif
}
#endif

#ifndef OIT_ALPHA_ONLY
vec4 calculateFinalColor(vec4 color) {
    float environmentalValue = linear_fog_value(sphericalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd);
    float renderDistanceValue = linear_fog_value(cylindricalVertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd);

    float environmentalBackgroundValue = smoothstep(ENVIRONMENTAL_BACKGROUND_BLEND_START, 1.0, environmentalValue);

    float fogValue = max(environmentalValue, renderDistanceValue);

    float backgroundFogValue = max(environmentalBackgroundValue, renderDistanceValue);

    if (backgroundFogValue > 0.0 || chunkVisibility < 1.0) {
        #ifdef IMPROVED_FOG
        vec3 backgroundColor = sampleBackgroundColor(ivec2(gl_FragCoord.xy));
        vec3 targetColor = mix(FogColor.rgb, backgroundColor, backgroundFogValue);
        #else
        vec3 backgroundColor = FogColor.rgb;
        vec3 targetColor = backgroundColor;
        #endif
        vec3 foggedColor = mix(color.rgb, targetColor, fogValue);
        vec3 foggedFadedColor = mix(backgroundColor, foggedColor, chunkVisibility);
        color = vec4(foggedFadedColor, color.a);
    } else {
        color.rgb = mix(color.rgb, FogColor.rgb, fogValue);
    }
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif

    return color;
}
#endif

void main() {
    vec4 color = (UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, 1.0f / TextureSize) : sampleNearest(Sampler0, texCoord0, 1.0f / TextureSize)) * vertexColor;
    if (frLiquido > 1.5 && frLiquido < 2.5) {
        color = frLava(vertexColor.rgb);
    } else if (frLiquido > 0.5 && frLiquido < 1.5) {
        color = frAgua(vertexColor.rgb);
    }
    #ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
    #endif

    #ifdef CHECK_WATER_MASK
    float waterMaskDepth = texelFetch(WaterMaskSampler, ivec2(gl_FragCoord.xy), 0).r;
    if (gl_FragCoord.z <= waterMaskDepth) {
        discard;
    }
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}

#extension GL_OES_EGL_image_external : require
precision mediump float;
uniform samplerExternalOES uCamera;
uniform mat4 uTextureMatrix;
uniform mat3 uColorMatrix;
uniform vec3 uColorOffset;
uniform vec2 uSize;
uniform vec4 uDetail; // detail edge, levels, fringing, scanlines
uniform vec4 uLens; // softness, edge blur, glow, vignette
uniform vec4 uFilm; // grain, curve, strength, bypass
varying vec2 vUv;

vec3 sampleCamera(vec2 uv) {
    return texture2D(uCamera, (uTextureMatrix * vec4(clamp(uv, 0.001, 0.999), 0.0, 1.0)).xy).rgb;
}
float noiseAt(vec2 cell) {
    // Small coordinates avoid overflow on older mediump fragment processors.
    return fract(sin(dot(mod(cell, 128.0), vec2(12.9898, 78.233))) * 437.58) - 0.5;
}
void main() {
    float strength = uFilm.z;
    if (uFilm.w > 0.5 || strength <= 0.0) {
        gl_FragColor = vec4(sampleCamera(vUv), 1.0);
        return;
    }
    float longest = max(uSize.x, uSize.y);
    float edge = mix(longest, min(longest, uDetail.x), strength);
    // Divide first: uSize * edge can overflow mediump on older phone GPUs.
    vec2 grid = max(vec2(1.0), uSize * (edge / longest));
    vec2 uv = (floor(vUv * grid) + 0.5) / grid;
    float tracking = sin(vUv.y * 32.0) * 0.006 * strength * uDetail.w;
    float fringe = uDetail.z * strength;
    vec3 c = sampleCamera(uv);
    if (fringe > 0.0) {
        c.r = sampleCamera(uv + vec2(fringe + tracking, 0.0)).r;
        c.b = sampleCamera(uv + vec2(-fringe + tracking, 0.0)).b;
    }
    vec2 d = vUv * 2.0 - 1.0;
    float radius = clamp(dot(d, d) * 0.5, 0.0, 1.0);
    if (uLens.x + uLens.y + uLens.z > 0.0) {
        vec2 spread = vec2(0.012);
        vec3 blurred = (sampleCamera(uv + spread) + sampleCamera(uv - spread)
            + sampleCamera(uv + vec2(spread.x, -spread.y))
            + sampleCamera(uv + vec2(-spread.x, spread.y))) * 0.25;
        c = mix(c, blurred, clamp((uLens.x + uLens.y * pow(radius, 1.6)) * strength, 0.0, 0.95));
        float glow = max(max(blurred.r, max(blurred.g, blurred.b)) - 0.647, 0.0) * uLens.z * strength;
        c += glow * vec3(1.0, 0.8, 0.55);
    }
    c = clamp(uColorMatrix * c + uColorOffset, 0.0, 1.0);
    vec3 curved = c;
    if (uFilm.y > 1.5) curved = pow(c, vec3(0.88)) * 0.82745 + 0.0902;
    else if (uFilm.y > 0.5) curved = pow(c, vec3(0.94)) * 0.95686 + 0.01569;
    c = mix(c, curved, strength);
    float levels = max(2.0, uDetail.y);
    c = mix(c, floor(c * (levels - 1.0) + 0.5) / (levels - 1.0), strength);
    c *= 1.0 - uLens.w * strength * pow(radius, 1.25);
    if (uDetail.w > 0.5 && fract(vUv.y * 160.0) < 0.3) c *= 1.0 - 0.26 * strength;
    c += noiseAt(floor(vUv * grid)) * uFilm.x * strength * 0.2353;
    gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}

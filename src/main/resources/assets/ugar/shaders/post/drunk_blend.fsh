#version 330

uniform sampler2D CurrentSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform DrunkConfig {
    // x: вес прошлого кадра (длина следа), y: растекание следа от центра,
    // z: всплытие следа вверх, w: смещение «двоения» в глазах
    vec4 Params;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 uv = texCoord;
    vec4 cur = texture(CurrentSampler, uv);

    // лёгкое двоение: две полупрозрачные копии картинки по бокам
    vec3 ghost = 0.5 * (texture(CurrentSampler, uv + vec2(Params.w, 0.0)).rgb
                      + texture(CurrentSampler, uv - vec2(Params.w, 0.0)).rgb);
    vec3 base = mix(cur.rgb, ghost, 0.35);

    // прошлый кадр чуть расползается и всплывает — так остаются «плывущие» следы
    vec2 huv = vec2(0.5) + (uv - vec2(0.5)) * (1.0 - Params.y) + vec2(0.0, Params.z);
    vec4 hist = texture(HistorySampler, huv);

    // пустая (только что созданная) история не должна затемнять картинку
    float w = Params.x * hist.a;
    fragColor = vec4(mix(base, hist.rgb, w), 1.0);
}

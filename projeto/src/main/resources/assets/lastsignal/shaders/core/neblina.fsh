#version 150
uniform sampler2D Fundo;
uniform mat4 Volta;
uniform vec2 Distancia;
uniform vec3 Cor;
in vec2 tela;
out vec4 fragColor;
void main() {
    vec4 p = Volta * vec4(vec3(tela, texture(Fundo, tela).r) * 2.0 - 1.0, 1.0);
    float longe = length(p.xyz / p.w);
    float grao = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5; // sem isso a noite fica em faixas
    fragColor = vec4(Cor + grao / 255.0, smoothstep(Distancia.x, Distancia.y, longe));
}

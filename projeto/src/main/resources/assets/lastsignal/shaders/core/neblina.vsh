#version 150
in vec3 Position;
out vec2 tela;
void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    tela = Position.xy * 0.5 + 0.5;
}

#version 120

varying vec2 localPos;
varying vec4 vertexColor;

void main() {
    gl_Position = ftransform();
    localPos = gl_MultiTexCoord0.xy;
    vertexColor = gl_Color;
}

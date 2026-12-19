#version 120
varying vec2 localPos;
varying vec4 vertexColor;
void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    vertexColor = gl_Color;
    localPos = gl_MultiTexCoord0.xy;
}

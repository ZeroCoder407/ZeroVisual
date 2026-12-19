#version 330
#extension GL_ARB_separate_shader_objects : require

#moj_import <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec4 shape;
layout(location = 3) flat in float softness;

layout(location = 0) out vec4 fragColor;

uniform sampler2D Sampler0;

vec4 liquid(vec2 p, vec2 halfSize, float radius, float power, vec4 tint, vec2 screen) {
    vec2 q = abs(p) - halfSize + radius;
    float d = length(max(q,vec2(0.0))) + min(max(q.x,q.y),0.0) - radius;
    vec2 grad = vec2(dFdx(d), dFdy(d));
    float px = max(length(grad),0.0001);
    float inside = -d/px;
    vec2 normal = grad/px;
    vec2 uv = gl_FragCoord.xy / screen;
    float width = clamp(min(halfSize.x,halfSize.y)*0.15/px,6.0,26.0);
    float rim = 1.0-smoothstep(0.0,width,inside);
    vec2 shift = normal * (power*width*0.93*rim) / screen;
    vec2 st = uv - shift;
    vec2 tap = (2.15 + rim * 1.8)/screen;
    vec3 scene = texture(Sampler0,st).rgb*0.28;
    scene += (texture(Sampler0,st+tap).rgb + texture(Sampler0,st-tap).rgb
          + texture(Sampler0,st+vec2(tap.x,-tap.y)).rgb
          + texture(Sampler0,st+vec2(-tap.x,tap.y)).rgb)*0.18;
    vec2 pos = p / max(halfSize,vec2(1.0));
    float shine = dot(normal,normalize(vec2(-0.65,0.9)));
    float edge = 1.0-smoothstep(0.0,2.2,inside);
    float light = pow(abs(shine),3.0);
    float film = 1.0-smoothstep(0.0,0.72,abs(pos.x*0.46+pos.y+0.92));
    vec3 col = mix(scene,tint.rgb,0.69-0.36*rim);
    col += vec3(0.78,0.87,1.0)*(film*0.092 + rim*rim*(0.042+0.15*light));
    col += edge*(0.14+0.54*light);
    return vec4(col,tint.a*clamp(inside+0.5,0.0,1.0));
}

void main() {
    fragColor = liquid(localPos, shape.xy, shape.z, -shape.w, vertexColor, vec2(textureSize(Sampler0,0))) * ColorModulator;
}

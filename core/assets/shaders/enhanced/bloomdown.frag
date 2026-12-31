#define HIGHP

uniform sampler2D u_texture;
uniform vec2 u_pixel;

varying vec2 v_texCoords;

void main(){
    vec2 p = u_pixel;
    vec2 uv = v_texCoords;

    vec3 a = texture2D(u_texture, uv + vec2(-2.0, 2.0) * p).rgb;
    vec3 b = texture2D(u_texture, uv + vec2(0.0, 2.0) * p).rgb;
    vec3 c = texture2D(u_texture, uv + vec2(2.0, 2.0) * p).rgb;
    vec3 d = texture2D(u_texture, uv + vec2(-2.0, 0.0) * p).rgb;
    vec3 e = texture2D(u_texture, uv).rgb;
    vec3 f = texture2D(u_texture, uv + vec2(2.0, 0.0) * p).rgb;
    vec3 g = texture2D(u_texture, uv + vec2(-2.0, -2.0) * p).rgb;
    vec3 h = texture2D(u_texture, uv + vec2(0.0, -2.0) * p).rgb;
    vec3 i = texture2D(u_texture, uv + vec2(2.0, -2.0) * p).rgb;
    vec3 j = texture2D(u_texture, uv + vec2(-1.0, 1.0) * p).rgb;
    vec3 k = texture2D(u_texture, uv + vec2(1.0, 1.0) * p).rgb;
    vec3 l = texture2D(u_texture, uv + vec2(-1.0, -1.0) * p).rgb;
    vec3 m = texture2D(u_texture, uv + vec2(1.0, -1.0) * p).rgb;

    vec3 result = e * 0.125 + (a + c + g + i) * 0.03125 + (b + d + f + h) * 0.0625 + (j + k + l + m) * 0.125;
    gl_FragColor = vec4(result, 1.0);
}

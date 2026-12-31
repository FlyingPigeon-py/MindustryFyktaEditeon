#define HIGHP

uniform sampler2D u_texture;
uniform vec2 u_pixel;
uniform float u_strength;

varying vec2 v_texCoords;

void main(){
    vec2 p = u_pixel;
    vec2 uv = v_texCoords;

    vec3 c = texture2D(u_texture, uv).rgb * 4.0;
    c += (texture2D(u_texture, uv + vec2(p.x, 0.0)).rgb + texture2D(u_texture, uv - vec2(p.x, 0.0)).rgb + texture2D(u_texture, uv + vec2(0.0, p.y)).rgb + texture2D(u_texture, uv - vec2(0.0, p.y)).rgb) * 2.0;
    c += texture2D(u_texture, uv + p).rgb + texture2D(u_texture, uv - p).rgb + texture2D(u_texture, uv + vec2(p.x, -p.y)).rgb + texture2D(u_texture, uv + vec2(-p.x, p.y)).rgb;

    gl_FragColor = vec4(c / 16.0 * u_strength, 0.0);
}

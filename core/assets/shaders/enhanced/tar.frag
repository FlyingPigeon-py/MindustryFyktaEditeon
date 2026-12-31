#define HIGHP

uniform sampler2D u_texture;
uniform sampler2D u_noise;

uniform vec2 u_campos;
uniform vec2 u_sun;
uniform vec2 u_resolution;
uniform float u_time;

varying vec2 v_texCoords;

float surface(vec2 p, float t){
    return texture2D(u_noise, p / 360.0 + vec2(-t, t * 0.8)).r * 0.6 + texture2D(u_noise, p / 210.0 + vec2(t * 0.8, -t)).r * 0.4;
}

void main(){
    vec4 orig = texture2D(u_texture, v_texCoords);
    vec2 coords = v_texCoords * u_resolution + u_campos;
    float t = u_time / 16000.0;

    float h = surface(coords, t);
    vec2 slope = vec2(surface(coords + vec2(4.5, 0.0), t) - h, surface(coords + vec2(0.0, 4.5), t) - h);

    vec3 color = orig.rgb * vec3(0.80, 0.80, 0.90) * (0.8 + h * 0.4);
    //oily sheen
    float gloss = smoothstep(0.0, 0.11, dot(slope, u_sun));
    vec3 film = 0.5 + 0.5 * cos(vec3(0.0, 2.1, 4.2) + h * 22.0);
    color += (vec3(0.10, 0.10, 0.13) + film * 0.07) * gloss * gloss;

    gl_FragColor = vec4(color, orig.a);
}

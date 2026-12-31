#define HIGHP

uniform sampler2D u_texture;
uniform sampler2D u_noise;

uniform vec2 u_campos;
uniform vec2 u_resolution;
uniform float u_time;

varying vec2 v_texCoords;

float waves(vec2 p, float t){
    return texture2D(u_noise, p / 340.0 + vec2(t, t * 0.6)).r * 0.6 + texture2D(u_noise, p / 190.0 + vec2(-t * 0.9, t * 1.2)).r * 0.4;
}

void main(){
    vec4 orig = texture2D(u_texture, v_texCoords);
    if(orig.a < 0.01){
        gl_FragColor = vec4(0.0);
        return;
    }

    vec2 coords = v_texCoords * u_resolution + u_campos;
    float t = u_time / 9000.0;

    float h = waves(coords, t);
    vec2 slope = vec2(waves(coords + vec2(4.0, 0.0), t) - h, waves(coords + vec2(0.0, 4.0), t) - h);

    //bend the floor below the surface, but never sample past the shore
    vec2 ruv = v_texCoords + slope * 26.0 / u_resolution;
    vec4 bent = texture2D(u_texture, ruv);
    vec3 color = (bent.a > 0.95 ? bent.rgb : orig.rgb) * vec3(0.86, 0.94, 1.06);

    //broad swell
    color *= 0.86 + h * 0.3;

    //thin bright web of focused light
    float c1 = texture2D(u_noise, coords / 300.0 + slope * 0.2 + vec2(-t * 1.6, t * 1.3)).r;
    float c2 = texture2D(u_noise, coords / 300.0 + slope * 0.2 + vec2(t * 1.4, -t * 1.7) + 0.37).r;
    float web = 1.0 - smoothstep(0.0, 0.035, abs(c1 - c2));
    color += color * web * 0.30;

    //sun glints on the steep side of waves
    float glint = smoothstep(0.050, 0.120, dot(slope, vec2(0.68, 0.73)));
    color += vec3(0.75, 0.9, 1.0) * glint * 0.22;

    //foam where the water meets land
    vec2 e = vec2(2.6) / u_resolution;
    float shore = min(min(texture2D(u_texture, v_texCoords + vec2(e.x, 0.0)).a, texture2D(u_texture, v_texCoords - vec2(e.x, 0.0)).a), min(texture2D(u_texture, v_texCoords + vec2(0.0, e.y)).a, texture2D(u_texture, v_texCoords - vec2(0.0, e.y)).a));
    float foam = (1.0 - smoothstep(0.2, 0.9, shore)) * smoothstep(0.42, 0.56, h + 0.08 * sin(u_time / 38.0 + coords.x * 0.12 + coords.y * 0.09));
    color = mix(color, vec3(0.80, 0.90, 0.96), foam * 0.45);

    gl_FragColor = vec4(color, min(orig.a * 100.0, 1.0));
}

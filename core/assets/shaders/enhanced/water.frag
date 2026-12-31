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
    vec2 ruv = v_texCoords + slope * 14.0 / u_resolution;
    vec4 bent = texture2D(u_texture, ruv);
    vec3 color = (bent.a > 0.95 ? bent.rgb : orig.rgb) * vec3(0.92, 0.96, 1.0);

    //broad swell in three flat tones
    color *= 0.95 + smoothstep(0.455, 0.470, h) * 0.05 + smoothstep(0.545, 0.560, h) * 0.06;

    //short soft lines that drift with the waves, with calm water between them
    float c1 = texture2D(u_noise, coords / 520.0 + slope * 0.1 + vec2(-t * 1.0, t * 0.8)).r;
    float c2 = texture2D(u_noise, coords / 520.0 + slope * 0.1 + vec2(t * 0.9, -t * 1.1) + 0.37).r;
    float part = smoothstep(0.46, 0.60, texture2D(u_noise, coords / 460.0 + vec2(t * 0.7, 0.21)).g);
    float web = (1.0 - smoothstep(0.010, 0.018, abs(c1 - c2) + (1.0 - part) * 0.02));
    color += color * web * 0.26;

    //foam where the water meets land
    vec2 e = vec2(2.6) / u_resolution;
    float shore = min(min(texture2D(u_texture, v_texCoords + vec2(e.x, 0.0)).a, texture2D(u_texture, v_texCoords - vec2(e.x, 0.0)).a), min(texture2D(u_texture, v_texCoords + vec2(0.0, e.y)).a, texture2D(u_texture, v_texCoords - vec2(0.0, e.y)).a));
    float foam = (1.0 - smoothstep(0.2, 0.9, shore)) * smoothstep(0.42, 0.56, h + 0.08 * sin(u_time / 38.0 + coords.x * 0.12 + coords.y * 0.09));
    color = mix(color, vec3(0.80, 0.90, 0.96), foam * 0.45);

    gl_FragColor = vec4(color, min(orig.a * 100.0, 1.0));
}

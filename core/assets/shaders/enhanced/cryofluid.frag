#define HIGHP

uniform sampler2D u_texture;
uniform sampler2D u_noise;

uniform vec2 u_campos;
uniform vec2 u_resolution;
uniform float u_time;

varying vec2 v_texCoords;

void main(){
    vec4 orig = texture2D(u_texture, v_texCoords);
    if(orig.a < 0.01){
        gl_FragColor = vec4(0.0);
        return;
    }

    vec2 coords = v_texCoords * u_resolution + u_campos;
    float t = u_time / 9000.0;

    float a = texture2D(u_noise, coords / 300.0 + vec2(-t * 0.4, t)).r;
    float b = texture2D(u_noise, coords / 300.0 + vec2(t, -t * 1.1) + 0.4).r;
    float swirl = texture2D(u_noise, coords / 420.0 + vec2(a, b) * 0.12).r;

    vec3 color = orig.rgb * (0.78 + swirl * 0.5);
    float vein = 1.0 - smoothstep(0.0, 0.05, abs(a - b));
    color = mix(color, vec3(0.62, 0.95, 1.12), vein * 0.65);
    color += vec3(0.35, 0.75, 1.0) * pow(vein, 4.0) * 0.55;

    gl_FragColor = vec4(color, orig.a);
}

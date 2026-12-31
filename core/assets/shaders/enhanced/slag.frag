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
    float t = u_time / 11000.0;

    vec2 warp = vec2(texture2D(u_noise, coords / 480.0 + vec2(-t, t * 0.8)).r, texture2D(u_noise, coords / 480.0 + vec2(t * 0.9, -t) + 0.5).r) - 0.5;
    float n = texture2D(u_noise, coords / 420.0 + warp * 0.35 + vec2(t * 0.5, 0.0)).r * 0.62 + texture2D(u_noise, coords / 190.0 - warp * 0.3 + vec2(0.0, t)).r * 0.38;

    //dark crust that is torn open by glowing cracks
    float heat = smoothstep(0.43, 0.70, n + 0.02 * sin(u_time / 55.0 + coords.x * 0.04));
    vec3 crust = orig.rgb * vec3(0.30, 0.20, 0.22) + vec3(0.05, 0.02, 0.02) + 0.10 * texture2D(u_noise, coords / 130.0).r;
    vec3 molten = mix(vec3(0.72, 0.17, 0.03), vec3(1.45, 0.72, 0.18), heat);
    vec3 color = mix(crust, molten, smoothstep(0.14, 0.62, heat));
    color += vec3(1.3, 1.0, 0.5) * smoothstep(0.84, 1.0, heat) * 0.55;

    gl_FragColor = vec4(color, orig.a);
}

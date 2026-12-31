#define HIGHP

//distortion, lens and color pass that turns the HDR scene into the final image
#define MAX_WAVES 24

uniform sampler2D u_texture;
uniform sampler2D u_heat;
uniform sampler2D u_noise;

uniform vec2 u_resolution;
uniform vec2 u_campos;
uniform vec2 u_pixel;
uniform float u_time;
uniform float u_grade;
uniform float u_distort;
uniform float u_hot;
uniform float u_flash;

//x, y, radius, strength
uniform vec4 u_waves[MAX_WAVES];
uniform int u_wavecount;

varying vec2 v_texCoords;

float luma(vec3 c){
    return dot(c, vec3(0.299, 0.587, 0.114));
}

//leaves normal colors alone and rolls everything above the knee off towards white
vec3 shoulder(vec3 x){
    const float knee = 0.78;
    vec3 over = max(x - knee, 0.0);
    return min(x, vec3(knee)) + (1.0 - knee) * (1.0 - exp(-over / (1.0 - knee)));
}

vec3 tonemap(vec3 c){
    float peak = max(c.r, max(c.g, c.b));
    if(peak <= 0.78) return c;
    vec3 hue = c * shoulder(vec3(peak)).r / peak;
    //blending in the per-channel curve lets very hot light burn out to white
    return mix(hue, shoulder(c), clamp((peak - 0.78) * 0.45, 0.25, 0.85));
}

void main(){
    vec2 uv = v_texCoords;
    vec2 world = uv * u_resolution + u_campos;
    vec2 offset = vec2(0.0);
    float rim = 0.0;

    if(u_distort > 0.0){
        for(int i = 0; i < MAX_WAVES; i++){
            if(i >= u_wavecount) break;
            vec4 wave = u_waves[i];
            vec2 delta = world - wave.xy;
            float dst = max(length(delta), 0.001);
            float width = 5.0 + wave.z * 0.2;
            float x = (dst - wave.z) / width;
            if(abs(x) < 2.5){
                float band = exp(-x * x);
                offset -= delta / dst * band * x * wave.w * 1.2;
                offset -= delta / dst * band * wave.w * 0.45;
                rim += band * min(wave.w, 2.0);
            }
        }

        //overlapping waves add up, but should not tear the picture apart
        float bend = length(offset);
        if(bend > 5.6) offset *= 5.6 / bend;

        float heat = u_hot > 0.0 ? min(texture2D(u_heat, uv).r, 1.0) : 0.0;
        if(heat > 0.004){
            vec2 np = world / 46.0;
            float t = u_time / 95.0;
            vec2 n = vec2(texture2D(u_noise, np + vec2(0.13 * t, -t)).r, texture2D(u_noise, np * 1.3 + vec2(0.4 - 0.1 * t, -t * 1.2)).r) - 0.5;
            offset += n * heat * 3.2;
        }
        offset *= u_distort;
    }

    vec2 shift = offset / u_resolution;
    vec2 center = uv - 0.5;
    vec2 aberration = center * dot(center, center) * (0.0035 + u_flash * 0.012) * u_grade + shift * 0.05;

    vec2 suv = uv + shift;
    vec3 color;
    color.r = texture2D(u_texture, suv + aberration).r;
    color.g = texture2D(u_texture, suv).g;
    color.b = texture2D(u_texture, suv - aberration).b;

    color *= 1.0 + rim * 0.07;

    if(u_grade > 0.0){
        //local contrast
        vec3 around = (texture2D(u_texture, suv + vec2(u_pixel.x, 0.0)).rgb + texture2D(u_texture, suv - vec2(u_pixel.x, 0.0)).rgb + texture2D(u_texture, suv + vec2(0.0, u_pixel.y)).rgb + texture2D(u_texture, suv - vec2(0.0, u_pixel.y)).rgb) * 0.25;
        color = max(color + clamp((color - around) * 0.35, -0.08, 0.08) * u_grade, 0.0);
        color *= 1.0 + u_flash * 0.5;
    }

    color = tonemap(color);

    if(u_grade > 0.0){
        vec3 graded = color;
        float l = luma(graded);
        //cool shadows and warm highlights
        graded *= mix(vec3(0.94, 0.985, 1.07), vec3(1.035, 1.005, 0.955), smoothstep(0.05, 0.7, l));
        graded = mix(vec3(luma(graded)), graded, 1.03);
        graded = clamp(graded, 0.0, 1.0);
        graded = mix(graded, graded * graded * (3.0 - 2.0 * graded), 0.22);

        float vignette = smoothstep(0.35, 0.95, length(center * vec2(1.0, 0.92)) * 1.25);
        graded *= 1.0 - vignette * 0.3;

        //a little noise hides banding in smooth gradients
        float grain = fract(sin(dot(uv * 713.0 + fract(u_time * 0.013), vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
        graded += grain * 0.010;

        color = mix(color, graded, u_grade);
    }

    gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}

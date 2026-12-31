//Displays the interface as light on an old amber screen. The input has premultiplied alpha.
uniform sampler2D u_texture;
//light that was left behind by previous frames
uniform sampler2D u_trail;
//blurred light
uniform sampler2D u_glow;
uniform vec2 u_resolution;
//seconds
uniform float u_time;
//size of an interface pixel
uniform float u_scale;
//strength of the constant effects
uniform float u_strength;
//strength of the interference, falls off quickly
uniform float u_burst;
//how much of the screen is covered by a menu
uniform float u_menu;
//1 when a menu was just opened, then falls to 0
uniform float u_flash;
//jolts caused by clicks: x, y, progress, strength
uniform vec4 u_waves[4];

varying vec2 v_texCoords;

float hash(vec2 p){
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

void main(){
    vec2 uv = v_texCoords;
    vec2 pixel = 1.0 / u_resolution;

    //the corners of the glass are bent; almost nothing moves in the middle, so that everything can still be clicked
    vec2 centered = uv * 2.0 - 1.0;
    float corner = dot(centered * centered, centered.yx * centered.yx) * 0.5;
    uv += centered * corner * 0.0015 * u_menu;

    vec2 pos = uv * u_resolution;
    vec2 offset = vec2(0.0);
    float ring = 0.0;

    for(int i = 0; i < 4; i++){
        vec4 wave = u_waves[i];
        if(wave.w > 0.0){
            //the lines around the cursor lose their position for a moment
            vec2 delta = abs(pos - wave.xy) / u_scale;
            float fade = (1.0 - wave.z) * (1.0 - wave.z) * wave.w;
            float amount = smoothstep(12.0 + 46.0 * wave.z, 0.0, delta.y) * smoothstep(420.0, 40.0, delta.x) * fade;
            float row = floor(pos.y / (u_scale * 3.0));
            offset.x += (hash(vec2(row, floor(u_time * 40.0))) - 0.5) * 44.0 * amount * u_scale;
            ring += amount;
        }
    }

    //torn lines
    float tick = floor(u_time * 24.0);
    float band = floor(pos.y / (u_scale * (3.0 + 22.0 * hash(vec2(tick, 3.0)))));
    float torn = step(1.0 - u_burst * 0.55, hash(vec2(band, tick)));
    offset.x += torn * (hash(vec2(band + 17.0, tick)) - 0.5) * 95.0 * u_burst * u_scale;
    //every line trembles a bit
    float line = floor(pos.y / u_scale);
    offset.x += (hash(vec2(line, tick)) - 0.5) * (5.0 * u_burst) * u_scale;
    //a wide wave slowly moves over the screen
    float roll = fract(uv.y + u_time * 0.07);
    float rollBand = smoothstep(0.0, 0.05, roll) * smoothstep(0.13, 0.05, roll);
    offset.x += rollBand * sin(pos.y * 0.35 / u_scale + u_time * 30.0) * 0.35 * u_strength * u_scale;

    uv += offset * pixel;

    //color channels do not line up
    float split = (0.55 * u_strength + 5.0 * u_burst * (0.35 + torn) + 3.0 * ring + 1.1 * corner * u_menu) * u_scale;
    vec2 shift = vec2(split * pixel.x, 0.0);
    vec4 left = texture2D(u_texture, uv - shift), mid = texture2D(u_texture, uv), right = texture2D(u_texture, uv + shift);
    vec4 color = vec4(left.r, mid.g, right.b, max(mid.a, max(left.a, right.a) * 0.6));

    //bright things glow
    vec3 glow = texture2D(u_glow, uv).rgb;

    //lines of the display
    float period = max(3.0, floor(3.0 * u_scale + 0.5));
    float scan = 0.5 + 0.5 * cos(6.28318 * (gl_FragCoord.y + 0.5) / period);
    //thin and transparent parts shimmer more than text
    float lum = max(color.r, max(color.g, color.b));
    color.rgb *= 1.0 - scan * mix(0.46, 0.17, lum) * u_strength;
    color.a *= 1.0 - scan * 0.10 * u_strength * (1.0 - u_menu);

    //light of the phosphor, only where there is something to project
    float body = color.a;
    float grain = hash(floor(pos / max(1.0, u_scale)) + fract(u_time * 7.3) * 517.0);
    vec3 tint = vec3(0.62, 0.43, 0.19);
    color.rgb += tint * body * u_strength * ((grain - 0.42) * (0.055 + 0.35 * u_burst) + rollBand * 0.05 + 0.012);
    //large bright areas keep their color
    color.rgb += glow * 0.42 * (1.0 - 0.9 * lum) * u_strength * (1.0 + 1.6 * u_burst);
    color.rgb += tint * ring * body * 0.5;

    //afterglow
    vec4 trail = texture2D(u_trail, uv);
    //alpha is the light that is still there; only what has moved away leaves a trace
    float ghost = max(max(trail.r, max(trail.g, trail.b)) - trail.a - 0.04, 0.0);
    color.rgb += (trail.rgb * 0.35 + vec3(1.0, 0.62, 0.22) * 0.65) * ghost * ghost * 0.55 * u_strength;

    //bright noise in torn lines
    color.rgb += torn * u_burst * body * vec3(0.34, 0.27, 0.16) * step(0.55, grain);

    //the beam starts as a single line
    float beam = abs(v_texCoords.y - 0.5) * u_resolution.y / u_scale;
    color.rgb += vec3(1.0, 0.84, 0.55) * u_flash * u_flash * (exp(-beam * 0.16) + 0.22 * exp(-beam * 0.012));

    //slight flicker
    color.rgb *= 1.0 - (0.018 * u_strength + 0.10 * u_burst) * hash(vec2(tick, 9.0));

    //dark, round corners of the glass
    if(u_menu > 0.0){
        vec2 border = smoothstep(vec2(0.0), vec2(0.035, 0.06), 0.5 - abs(v_texCoords - 0.5));
        float shade = mix(1.0, 0.72 + 0.28 * border.x * border.y, u_menu * min(u_strength, 1.0));
        shade *= 1.0 - smoothstep(0.85, 1.6, corner * 2.0) * 0.45 * u_menu;
        color.rgb *= shade;
        //the picture behind the menu is on the same screen
        float behind = shade * (1.0 - scan * 0.22 * u_strength * u_menu);
        color.a = 1.0 - (1.0 - color.a) * behind;
    }

    gl_FragColor = color;
}

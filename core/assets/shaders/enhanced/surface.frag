#define HIGHP

//lights the world below bullets: relief from sprite detail, colored dynamic lights with occlusion, and drifting cloud shadows
#define SHADOW_STEPS 7

uniform sampler2D u_texture;
uniform sampler2D u_light;
uniform sampler2D u_noise;
uniform sampler2D u_mask;

//visible area in world units, and its bottom left corner
uniform vec2 u_resolution;
uniform vec2 u_campos;
uniform vec2 u_sun;
//size of a screen pixel in UV space
uniform vec2 u_pixel;
//map size in tiles
uniform vec2 u_mapsize;
//screen pixels per world unit
uniform float u_zoom;
uniform float u_time;

uniform float u_relief;
uniform float u_dynamic;
uniform float u_clouds;

varying vec2 v_texCoords;

float lum(vec3 c){
    return min(dot(c, vec3(0.299, 0.587, 0.114)), 1.0);
}

float height(vec2 uv){
    return lum(texture2D(u_texture, uv).rgb);
}

float solid(vec2 uv){
    vec2 tile = ((uv * u_resolution + u_campos) / 8.0 + 0.5) / u_mapsize;
    return clamp((1.0 - texture2D(u_mask, tile).r) * 1.41, 0.0, 1.0);
}

void main(){
    vec2 uv = v_texCoords;
    vec3 base = texture2D(u_texture, uv).rgb;
    float baseLum = dot(base, vec3(0.299, 0.587, 0.114));
    vec2 world = uv * u_resolution + u_campos;

    //one sprite pixel is a quarter of a world unit
    vec2 d1 = max(u_pixel, vec2(0.25) / u_resolution);
    vec2 d2 = d1 * 2.5;

    vec2 slope = vec2(height(uv + vec2(d1.x, 0.0)) - height(uv - vec2(d1.x, 0.0)), height(uv + vec2(0.0, d1.y)) - height(uv - vec2(0.0, d1.y)));
    slope += 0.6 * vec2(height(uv + vec2(d2.x, 0.0)) - height(uv - vec2(d2.x, 0.0)), height(uv + vec2(0.0, d2.y)) - height(uv - vec2(0.0, d2.y)));
    //glowing surfaces and far zoom levels have no meaningful relief
    slope *= (1.0 - smoothstep(0.98, 1.15, max(base.r, max(base.g, base.b)))) * clamp(u_zoom * 0.4, 0.25, 1.0);

    //faint patterns, like the ones on the ground, stay flat
    slope *= smoothstep(0.07, 0.26, length(slope));

    vec2 normal = -slope;

    vec3 color = base;

    //the sun is up and to the right, matching unit shadows
    float sun = clamp(dot(normal, u_sun), -0.45, 0.45);
    color *= 1.0 + sun * 0.55 * u_relief;

    if(u_clouds > 0.0){
        vec2 cp = world / 1500.0 + vec2(u_time * 0.000035, u_time * 0.00002);
        float cloud = texture2D(u_noise, cp).r * 0.65 + texture2D(u_noise, cp * 2.3 + vec2(u_time * 0.00002, 0.3)).r * 0.35;
        color *= 1.0 - smoothstep(0.48, 0.66, cloud) * u_clouds;
    }

    if(u_dynamic > 0.0){
        vec3 light = texture2D(u_light, uv).rgb;
        float strength = max(light.r, max(light.g, light.b));

        if(strength > 0.003){
            vec2 ld = vec2(5.0) / u_resolution;
            vec2 grad = vec2(
                lum(texture2D(u_light, uv + vec2(ld.x, 0.0)).rgb) - lum(texture2D(u_light, uv - vec2(ld.x, 0.0)).rgb),
                lum(texture2D(u_light, uv + vec2(0.0, ld.y)).rgb) - lum(texture2D(u_light, uv - vec2(0.0, ld.y)).rgb)
            );
            //many overlapping lights must not wash out the ground
            light /= 1.0 + strength * 0.55;

            float glen = length(grad);
            vec2 dir = grad / max(glen, 0.0001);
            float directional = smoothstep(0.004, 0.05, glen);

            //walk towards the light, solid tiles on the way cast a shadow
            float occlusion = 0.0;
            float self = solid(uv);
            if(directional > 0.0 && self < 0.9){
                for(int i = 1; i <= SHADOW_STEPS; i++){
                    vec2 p = uv + dir * float(i) * 4.5 / u_resolution;
                    //blocks right next to the source are what emits the light
                    float nearSource = smoothstep(1.6, 2.6, lum(texture2D(u_light, p).rgb) / max(min(strength, 1.0), 0.01));
                    occlusion = max(occlusion, solid(p) * (1.0 - nearSource) * (1.0 - float(i) / float(SHADOW_STEPS + 2)));
                }
            }
            occlusion *= directional * (1.0 - self) * 0.7;

            float ndl = dot(normal, dir) * directional * u_relief;
            float diffuse = max(1.0 + ndl * 2.6, 0.15) * (1.0 - occlusion);
            float specular = pow(max(ndl, 0.0), 2.0) * 3.0 * (1.0 - occlusion);

            //bright floors have little headroom left, dark ones can take the full light
            float headroom = 1.0 - 0.78 * smoothstep(0.15, 0.85, baseLum);
            color += (base + 0.03) * light * diffuse * headroom * u_dynamic * 1.35;
            color += light * specular * headroom * 0.6 * u_dynamic;
        }
    }

    gl_FragColor = vec4(color, 1.0);
}

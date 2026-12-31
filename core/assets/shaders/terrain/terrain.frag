#define HIGHP

//blends floors along uneven borders instead of straight tile edges; see TerrainRenderer for the types
varying lowp vec4 v_color;
varying mediump vec2 v_data;
varying highp vec2 v_texCoords;
varying highp vec2 v_world;

uniform highp sampler2D u_texture;
uniform sampler2D u_noise;
uniform highp float u_time;
uniform highp vec2 u_sun;

void main(){
    vec4 tex = texture2D(u_texture, v_texCoords);
    float type = floor(v_data.y + 0.5);

    if(type < 0.5){
        gl_FragColor = v_color * tex;
        return;
    }

    vec3 color = tex.rgb;
    //the brightest colors get calmer, everything else stays as it is
    float vivid = smoothstep(0.12, 0.45, max(color.r, max(color.g, color.b)) - min(color.r, min(color.g, color.b)));
    color = mix(color, vec3(dot(color, vec3(0.299, 0.587, 0.114))), vivid * 0.30);
    float weight = v_data.x;

    //large areas of slightly different colors, so that the repeating texture is not visible
    vec3 large = texture2D(u_noise, v_world / 1370.0).rgb - 0.5;
    vec3 medium = texture2D(u_noise, v_world / 430.0 + 0.37).rgb - 0.5;
    float tone = large.r * 0.20 + medium.g * 0.08;
    if(type < 1.5 || type > 2.5){
        color *= 1.0 + tone;
        color *= vec3(1.0 + large.b * 0.05, 1.0, 1.0 - large.b * 0.06);
    }

    //things below the surface of a liquid are always a bit transparent; has to match Floor#overlayAlpha
    float opacity = v_color.a * (type > 6.5 && type < 8.5 ? 0.65 : 1.0);

    //the upper level of walls catches more light
    if(type > 9.5) color *= 1.07;

    //fully covered
    if(weight > 0.995){
        gl_FragColor = vec4(color, opacity);
        return;
    }

    float n = (texture2D(u_noise, v_world / 210.0).g - 0.5) * 1.5 + (texture2D(u_noise, v_world / 120.0 + 0.61).r - 0.5) * 0.5;
    //shores have foam next to them, so straight ones would look like lines
    if(type > 2.5 && type < 5.5) n = n * 1.8 + (texture2D(u_noise, v_world / 58.0 + 0.23).b - 0.5) * 1.3;
    float w = weight + n * (type > 5.5 && type < 6.5 || type > 9.5 ? 1.7 : 2.6) * weight * (1.0 - weight);

    float facing = 0.0;
    #ifndef GL_ES
    vec2 slope = vec2(dFdx(w), dFdy(w));
    facing = dot(-slope / max(length(slope), 0.0001), u_sun);
    #endif

    if(type < 1.5){
        //one kind of ground over another
        float a = smoothstep(0.47, 0.53, w);
        float shadow = smoothstep(0.36, 0.40, w) * (0.09 - facing * 0.07);
        float total = a + shadow * (1.0 - a);
        color *= 1.0 + 0.07 * facing * a * (1.0 - smoothstep(0.62, 0.66, w));
        gl_FragColor = vec4(color * a / max(total, 0.001), total * v_color.a);
    }else if(type < 2.5){
        //liquids get deeper slowly
        gl_FragColor = vec4(color, smoothstep(0.12, 0.88, w) * v_color.a);
    }else if(type < 5.5){
        //shores
        float a = smoothstep(0.47, 0.53, w);
        if(type < 3.5){
            //wet, dries gradually
            color *= mix(0.84, 1.0, smoothstep(0.50, 0.95, w));
            float moving = sin(u_time / 60.0 + v_world.x * 0.045 + v_world.y * 0.03) * 0.5 + 0.5;
            float line = 0.44 - moving * 0.07;
            //fades in and out along the shore
            float patches = smoothstep(0.36, 0.56, texture2D(u_noise, v_world / 170.0 + vec2(u_time * 0.00006, 0.71)).b);
            float foam = (1.0 - smoothstep(0.01, 0.10, abs(w - line))) * mix(0.16, 0.66, patches);
            foam += (1.0 - smoothstep(0.0, 0.03, abs(w - line + 0.17))) * 0.30 * smoothstep(-0.05, 0.12, n) * patches;
            foam *= 1.0 - a;
            //the ground is visible through the first bit of water
            float ground = max(a, smoothstep(0.02, 0.5, w) * 0.55);
            float total = max(ground, foam);
            gl_FragColor = vec4(mix(color, vec3(0.86, 0.94, 0.98), foam), total * v_color.a);
        }else if(type < 4.5){
            //scorched and glowing next to molten rock
            float heat = 1.0 - smoothstep(0.5, 0.72, w);
            color = mix(color * mix(0.35, 1.0, smoothstep(0.55, 1.0, w)), vec3(1.15, 0.42, 0.1), heat * 0.75);
            gl_FragColor = vec4(color, a * v_color.a);
        }else{
            float shadow = smoothstep(0.2, 0.5, w) * 0.4;
            float total = a + shadow * (1.0 - a);
            color *= mix(0.6, 1.0, smoothstep(0.5, 0.85, w));
            gl_FragColor = vec4(color * a / max(total, 0.001), total * v_color.a);
        }
    }else if(type > 8.5 && type < 9.5){
        //patches of similar ground, with a softer border than between different kinds
        gl_FragColor = vec4(color, smoothstep(0.44, 0.56, w) * v_color.a);
    }else if(type > 6.5 && type < 8.5){
        //stone has a visible edge, shallow water gets deeper slowly
        gl_FragColor = vec4(color, (type > 7.5 ? smoothstep(0.12, 0.88, w) : smoothstep(0.40, 0.58, w)) * opacity);
    }else{
        //walls
        float a = smoothstep(0.40, 0.45, w);
        float rim = 1.0 - smoothstep(0.42, 0.80, w);
        #ifndef GL_ES
        rim = 1.0 - smoothstep(0.56, 0.62, w);
        color *= 1.0 + rim * smoothstep(-0.12, 0.12, facing) * 0.32 - rim * 0.18;
        #else
        color *= 1.0 - rim * 0.25;
        #endif
        //also falls on buildings, as walls are above them
        float shadow = smoothstep(0.17, 0.30, w) * (0.17 - facing * 0.13);
        float total = a + shadow * (1.0 - a);
        gl_FragColor = vec4(color * a / max(total, 0.001), total * v_color.a);
    }
}

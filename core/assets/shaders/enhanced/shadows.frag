#define HIGHP

//long soft shadows cast by blocks and walls, sampled from the one-pixel-per-tile shadow map
uniform sampler2D u_texture;
uniform vec2 u_mapsize;
uniform vec2 u_sun;
uniform float u_pixel;

varying vec2 v_texCoords;

vec3 caster(vec2 center){
    if(any(lessThan(center, vec2(0.0))) || any(greaterThan(center, u_mapsize))) return vec3(0.0);
    return 1.0 - texture2D(u_texture, center / u_mapsize).rgb;
}

float occlusion(vec2 point, vec2 center){
    vec3 mask = caster(center);
    if(mask.r < 0.01) return 0.0;

    vec2 delta = center - point;
    float height = mask.g * 2.0;
    float travel, distanceToEdge;
    if(mask.b > 0.32){
        travel = clamp(dot(delta, u_sun), 0.0, height);
        distanceToEdge = length(delta - u_sun * travel) - mask.b;
    }else{
        travel = clamp((delta.x + delta.y) / (u_sun.x + u_sun.y), 0.0, height);
        vec2 local = u_sun * travel - delta;
        vec2 edge = abs(local) - (0.5 - mask.b);
        if(min(edge.x, edge.y) > -0.32 && max(abs(local.x), abs(local.y)) < 0.82){
            if(abs(local.x) <= 0.5 && caster(center + vec2(sign(local.x), 0.0)).g >= mask.g - 0.002) edge.x -= 0.5;
            if(abs(local.y) <= 0.5 && caster(center + vec2(0.0, sign(local.y))).g >= mask.g - 0.002) edge.y -= 0.5;
        }
        distanceToEdge = length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0) - mask.b;
    }

    float penumbra = max(u_pixel * 0.6, 0.032) + travel * 0.115;
    float coverage = 1.0 - smoothstep(-penumbra, penumbra, distanceToEdge);
    return coverage * mask.r * (0.54 - 0.04 * travel);
}

void main(){
    vec2 point = v_texCoords * u_mapsize;
    vec2 center = floor(point) + 0.5;
    float shadow = 0.0;
    for(int y = 0; y <= 2; y++){
        for(int x = 0; x <= 2; x++){
            shadow = max(shadow, occlusion(point, center + vec2(float(x), float(y))));
        }
    }

    gl_FragColor = vec4(0.01, 0.015, 0.035, shadow);
}

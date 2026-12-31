#define HIGHP

//long soft shadows cast by blocks and walls, sampled from the one-pixel-per-tile shadow map
#define STEPS 10

uniform sampler2D u_texture;
uniform vec2 u_mapsize;

varying vec4 v_color;
varying vec2 v_texCoords;

float solid(vec2 uv){
    return 1.0 - texture2D(u_texture, uv).r;
}

void main(){
    vec2 tile = 1.0 / u_mapsize;
    vec2 dir = vec2(0.68, 0.73) * tile;

    float shadow = solid(v_texCoords);
    for(int i = 1; i <= STEPS; i++){
        float t = float(i) / float(STEPS);
        vec2 p = v_texCoords + dir * t * 1.5;
        vec2 side = vec2(-dir.y, dir.x) * t * 0.35;
        shadow = max(shadow, (solid(p + side) + solid(p - side)) * 0.5 * (1.0 - t * t * 0.85));
    }

    //darkening right around the base of a block
    float contact = (solid(v_texCoords + vec2(tile.x, 0.0)) + solid(v_texCoords - vec2(tile.x, 0.0)) + solid(v_texCoords + vec2(0.0, tile.y)) + solid(v_texCoords - vec2(0.0, tile.y))) * 0.25;

    gl_FragColor = vec4(0.0, 0.0, 0.02, clamp(shadow + contact * 0.18, 0.0, 0.8));
}

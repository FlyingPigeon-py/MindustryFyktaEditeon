#define HIGHP

uniform sampler2D u_texture;
uniform sampler2D u_scene;
uniform vec2 u_pixel;

varying vec2 v_texCoords;

vec3 fetch(vec2 uv){
    //effects are premultiplied; only their bright parts glow, so smoke stays matte
    vec4 fx = texture2D(u_texture, uv);
    float bright = max(fx.r, max(fx.g, fx.b));
    vec3 glow = fx.rgb * smoothstep(0.55, 0.95, bright);

    //anything in the world that is brighter than white, like lava or strongly lit ground
    vec3 scene = texture2D(u_scene, uv).rgb;
    float over = max(scene.r, max(scene.g, scene.b));
    vec3 hot = scene * max(over - 1.12, 0.0) / max(over, 0.001);

    vec3 result = min(max(glow, hot), vec3(12.0));
    //weighting by brightness stops tiny hot pixels from flickering
    return result / (1.0 + max(result.r, max(result.g, result.b)) * 0.15);
}

void main(){
    vec2 p = u_pixel;
    vec3 c = fetch(v_texCoords + vec2(-p.x, -p.y)) + fetch(v_texCoords + vec2(p.x, -p.y)) + fetch(v_texCoords + vec2(-p.x, p.y)) + fetch(v_texCoords + vec2(p.x, p.y));
    gl_FragColor = vec4(c * 0.25, 1.0);
}

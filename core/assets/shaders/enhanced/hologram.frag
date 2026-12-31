#define HIGHP

//projection of a block that is not built yet; the vertex color is the color of the light
uniform sampler2D u_texture;

uniform vec2 u_campos;
uniform vec2 u_resolution;
//size of the target buffer in pixels
uniform vec2 u_viewport;
uniform float u_time;

varying lowp vec4 v_color;
varying vec2 v_texCoords;

void main(){
    vec4 tex = texture2D(u_texture, v_texCoords);
    vec2 zoom = u_viewport / u_resolution;
    vec2 world = gl_FragCoord.xy / zoom + u_campos;

    //steps of a fixed size in the world, no matter how the sprite is scaled or rotated
    vec2 dx = dFdx(v_texCoords) * max(zoom.x * 0.45, 1.0), dy = dFdy(v_texCoords) * max(zoom.y * 0.45, 1.0);
    vec4 l = texture2D(u_texture, v_texCoords - dx), r = texture2D(u_texture, v_texCoords + dx);
    vec4 d = texture2D(u_texture, v_texCoords - dy), u = texture2D(u_texture, v_texCoords + dy);

    float outline = tex.a * (1.0 - min(min(l.a, r.a), min(d.a, u.a)));
    vec3 weights = vec3(0.299, 0.587, 0.114);
    //drawing of the inner edges
    float lines = smoothstep(0.05, 0.3, abs(dot(r.rgb - l.rgb, weights)) + abs(dot(u.rgb - d.rgb, weights)));

    float scan = 0.78 + 0.22 * sin(world.y * 4.2 - u_time * 0.11);
    //bright line that moves over everything from time to time
    float sweep = 1.0 - smoothstep(0.0, 3.5, abs(mod(world.x * 0.35 + world.y - u_time * 0.55, 46.0) - 4.0));

    float light = 0.45 + dot(tex.rgb, weights) * 0.5 + lines * 0.35 + outline * 0.5 + sweep * 0.55;
    float alpha = tex.a * (0.24 + lines * 0.30 + outline * 0.45 + sweep * 0.22) * scan;

    gl_FragColor = vec4(v_color.rgb * light, min(alpha, 0.9) * v_color.a);
}

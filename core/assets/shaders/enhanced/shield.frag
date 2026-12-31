#define HIGHP

uniform sampler2D u_texture;
uniform vec2 u_texsize;
uniform vec2 u_invsize;
uniform float u_time;
uniform float u_dp;
uniform vec2 u_offset;

varying vec2 v_texCoords;

//distance to the border of the closest hexagon, 0 on the line
float hex(vec2 p){
    const vec2 s = vec2(1.0, 1.7320508);
    vec2 a = mod(p, s) - s * 0.5;
    vec2 b = mod(p - s * 0.5, s) - s * 0.5;
    vec2 g = abs(dot(a, a) < dot(b, b) ? a : b);
    return 0.5 - max(dot(g, s * 0.5), g.x);
}

float inside(vec2 uv){
    return step(0.9, texture2D(u_texture, uv).a);
}

void main(){
    vec2 uv = v_texCoords;
    vec2 coords = uv * u_texsize + u_offset;
    uv += vec2(sin(coords.y / 3.0 + u_time / 20.0), sin(coords.x / 3.0 + u_time / 20.0)) * 0.6 * u_invsize;

    vec4 color = texture2D(u_texture, uv);

    //samples at growing distances give a soft falloff towards the rim
    float near = 0.0, far = 0.0;
    vec4 maxed = color;
    for(int i = 0; i < 8; i++){
        float ang = float(i) * 0.7853982;
        vec2 dir = vec2(cos(ang), sin(ang)) * u_invsize;
        vec4 s = texture2D(u_texture, uv + dir * 1.6);
        if(s.a > maxed.a) maxed = s;
        near += step(0.9, s.a);
        far += inside(uv + dir * 5.0);
    }

    if(color.a < 0.9 && maxed.a > 0.9){
        gl_FragColor = vec4(maxed.rgb * 1.45, 1.0);
    }else if(color.a > 0.0){
        float rim = 1.0 - (near + far) / 16.0;
        float line = 1.0 - smoothstep(0.02, 0.10, hex(coords / 9.0));
        float sweep = 0.5 + 0.5 * sin((coords.x + coords.y * 0.6) / 17.0 - u_time / 22.0);
        float alpha = 0.13 + rim * 0.55 + line * (0.08 + sweep * 0.22);
        gl_FragColor = vec4(color.rgb * (1.0 + rim * 0.7 + line * sweep * 0.5), min(alpha, 0.85) * min(color.a * 1.2, 1.0));
    }else{
        gl_FragColor = vec4(0.0);
    }
}

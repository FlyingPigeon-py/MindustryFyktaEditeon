#define HIGHP

//puts the captured effects layer onto the world, with its bright parts pushed above white
uniform sampler2D u_texture;

varying vec2 v_texCoords;

void main(){
    vec4 fx = texture2D(u_texture, v_texCoords);
    float bright = max(fx.r, max(fx.g, fx.b));
    fx.rgb *= 1.0 + smoothstep(0.6, 1.0, bright) * 0.55;
    gl_FragColor = vec4(fx.rgb, min(fx.a, 1.0));
}

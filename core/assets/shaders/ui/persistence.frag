//Bright parts of the interface stay visible for a moment, like the phosphor of an old screen
uniform sampler2D u_texture;
uniform sampler2D u_previous;
uniform float u_decay;

varying vec2 v_texCoords;

void main(){
    vec3 color = texture2D(u_texture, v_texCoords).rgb;
    float lum = max(color.r, max(color.g, color.b));
    vec3 previous = max(texture2D(u_previous, v_texCoords).rgb * u_decay - 0.006, 0.0);
    vec3 light = color * smoothstep(0.3, 0.8, lum);
    gl_FragColor = vec4(max(light, previous), max(light.r, max(light.g, light.b)));
}

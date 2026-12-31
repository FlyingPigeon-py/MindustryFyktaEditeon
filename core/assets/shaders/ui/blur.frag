//One direction of a gaussian blur
uniform sampler2D u_texture;
uniform vec2 u_step;

varying vec2 v_texCoords;

void main(){
    vec3 color = texture2D(u_texture, v_texCoords).rgb * 0.227;
    color += (texture2D(u_texture, v_texCoords + u_step * 1.385).rgb + texture2D(u_texture, v_texCoords - u_step * 1.385).rgb) * 0.316;
    color += (texture2D(u_texture, v_texCoords + u_step * 3.231).rgb + texture2D(u_texture, v_texCoords - u_step * 3.231).rgb) * 0.0703;
    gl_FragColor = vec4(color, 1.0);
}

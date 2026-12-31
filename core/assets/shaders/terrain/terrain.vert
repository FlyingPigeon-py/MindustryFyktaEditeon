attribute vec4 a_position;
attribute vec4 a_color;
attribute vec4 a_data;
attribute vec2 a_texCoord0;

uniform mat4 u_projectionViewMatrix;
//size of the area that positions are relative to, and the distance of its corner to the map
uniform highp vec2 u_worldsize;
uniform highp float u_pad;
uniform highp float u_time;
//units that push plants away: position, radius and strength
uniform highp vec4 u_push[32];
uniform int u_pushcount;

varying lowp vec4 v_color;
varying mediump vec2 v_data;
varying highp vec2 v_texCoords;
varying highp vec2 v_world;

void main(){
    v_color = a_color;
    v_color.a = v_color.a * (255.0/254.0);
    v_data = vec2(a_data.r, a_data.g * 32.0);
    v_texCoords = a_texCoord0;
    v_world = a_position.xy * u_worldsize - u_pad;

    highp vec4 position = a_position;
    //plants move in the wind
    if(a_data.b > 0.0){
        float gust = sin(u_time / 95.0 + v_world.x * 0.018 + v_world.y * 0.011) * 0.5 + 0.7;
        position.xy += a_data.b * gust * vec2(sin(u_time / 23.0 + v_world.x * 0.09 + v_world.y * 0.05) * 1.1 + 0.5, sin(u_time / 31.0 + v_world.x * 0.07) * 0.3) / u_worldsize;

        highp vec2 bend = vec2(0.0);
        for(int i = 0; i < 32; i++){
            if(i >= u_pushcount) break;
            highp vec2 delta = v_world - u_push[i].xy;
            highp float len = length(delta);
            if(len < u_push[i].z){
                float near = 1.0 - len / u_push[i].z;
                bend += delta * (near * near * (3.0 - 2.0 * near) * u_push[i].w / max(len, 3.0));
            }
        }
        float amount = length(bend);
        if(amount > 0.0){
            bend *= min(1.0, 1.2 / amount) * (1.0 + 0.22 * sin(u_time / 1.6 + v_world.x * 0.7 + v_world.y * 0.4));
            //small plants bend further than trees
            position.xy += bend * min(a_data.b * 9.0, 4.0) / u_worldsize;
        }
    }
    gl_Position = u_projectionViewMatrix * position;
}

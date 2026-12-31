package mindustry.world.draw;

import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;

/** Four pots that are heated one after another, and then poured together in the center. */
public class DrawPots extends DrawMelt{
    public float potOffset = 4.75f, potRadius = 1.85f;

    public DrawPots(){
        radius = 1.4f;
    }

    protected float potHeat(float p, int i){
        return Mathf.curve(p, 0.1f + i * 0.16f, 0.32f + i * 0.16f);
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y, out = out(build);
        float z = Draw.z();
        Draw.z(Layer.block + 0.01f);

        float drain = 1f - Mathf.clamp(since(build) / 10f), pour = Mathf.curve(p, 0.84f, 1f);
        for(int i = 0; i < 4; i++){
            float rot = 90f - i * 90f, dx = Angles.trnsx(rot, 1f), dy = Angles.trnsy(rot, 1f), px = x + dx * potOffset, py = y + dy * potOffset;
            float heat = Math.max(potHeat(p, i), drain), fill = Math.max(Interp.smooth.apply(potHeat(p, i)) * (1f - pour * 0.45f), drain * 0.55f);

            drawHeatRing(px, py, potRadius + 0.75f, heat, w);
            drawPool(px, py, potRadius * fill + (fill > 0.1f ? Mathf.absin(build.totalProgress() + i * 9f, 5f, 0.1f) : 0f), heat, w);

            //a bridge of metal towards the center
            float flow = Math.max(pour, drain);
            if(flow > 0.01f){
                float start = potOffset - potRadius * 0.6f, end = Mathf.lerp(start, 0.8f, Mathf.clamp(flow * 2.5f));
                Lines.stroke(1.5f * Mathf.clamp(flow * 2f), Tmp.c1.set(warm).lerp(hot, flow).lerp(crust, 1f - w));
                Lines.line(x + dx * start, y + dy * start, x + dx * end, y + dy * end, false);
            }

            if(Lod.l1 && inputs.size > 0){
                float t = Mathf.curve(p, i * 0.16f, 0.16f + i * 0.16f);
                if(t > 0f && t < 1f){
                    float dst = potOffset + 5f * (1f - Interp.pow2In.apply(t));
                    Draw.color(inputs.get(i % inputs.size).color, Lod.alpha1 * w);
                    Fill.square(x + dx * dst, y + dy * dst, (1.3f - 0.65f * t * t) * Mathf.clamp(t * 5f), t * 140f + 45f);
                }
            }
        }
        drawPool(x, y, radius * Math.max(pour, drain), Math.max(pour, drain), w);

        if(Lod.l1){
            float a = Lod.alpha1;
            drawRing(x, y, 8, 22.5f, out, a, 3f, 11f, hot);
            drawSparks(build, out, a, 8, 5f, 14f, Tmp.c1.set(hot).lerp(warm, out));
            drawOutput(x, y, out, a, 7.5f, Tmp.c1.set(hot).lerp(warm, out));
        }

        Draw.reset();
        Draw.z(z);
    }
}

package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;

/** Something soft in the center that is squeezed together with {@link DrawPistons#punch}. */
public class DrawSqueeze extends DrawCycle{
    public Color liquid = Color.valueOf("4b4558");
    public float period = 40f, radius = 1.8f;

    public DrawSqueeze(float period, Color liquid){
        this.period = period;
        this.liquid = liquid;
    }

    public DrawSqueeze(){
    }

    @Override
    public void draw(Building build){
        float w = build.warmup();
        if(!Lod.l1 || inputs.isEmpty() || w <= 0.01f) return;
        float a = Lod.alpha1 * w, p = (build.totalProgress() / period) % 1f, press = DrawPistons.punch(p), x = build.x, y = build.y;
        float hit = p > 0.88f ? 0f : Mathf.clamp(p / 0.4f);

        //flattened by the hit, then replaced by a new one
        float grow = Interp.swingOut.apply(Mathf.curve(p, 0.3f, 0.55f)), size = p < 0.25f ? radius * 0.55f * (1f - p / 0.25f) : radius * grow * (1f - press * 0.45f);
        Tmp.c1.set(inputs.first().color);
        Draw.color(Tmp.c1, a);
        Fill.poly(x, y, 8, size, 22.5f);
        Draw.color(Tmp.c1.lerp(Color.white, 0.4f), a);
        Fill.poly(x, y, 8, size * 0.5f, 22.5f);

        if(p < 0.4f && build.totalProgress() > period){
            Tmp.c1.set(liquid).lerp(Color.white, 0.25f);
            Lines.stroke(1.1f * (1f - hit), Tmp.c1);
            Draw.alpha(a * (1f - hit));
            Lines.poly(x, y, 8, 1.5f + 3.2f * Interp.pow3Out.apply(hit), 22.5f);
            Draw.color(Tmp.c1, a);
            for(int i = 0; i < 4; i++){
                float dst = 1.5f + 4f * Interp.pow3Out.apply(hit);
                Fill.circle(x + Angles.trnsx(i * 90f + 45f, dst), y + Angles.trnsy(i * 90f + 45f, dst), 0.9f * (1f - hit));
            }
        }
        Draw.reset();
    }
}

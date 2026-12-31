package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;

/** Pods grow one after another, and are pulled together when they are ripe. */
public class DrawGrow extends DrawCycle{
    public Color color = Color.valueOf("7457ce"), ripe = Color.valueOf("b18cff");
    public int amount = 5;
    public float offset = 2.7f, size = 1.25f;

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), out = out(build), gather = Interp.pow3In.apply(Mathf.curve(p, 0.9f, 1f)), x = build.x, y = build.y, shade = 0.6f + 0.4f * w;

        for(int i = 0; i < amount; i++){
            float grow = Interp.swingOut.apply(Mathf.curve(p, 0.04f + i * 0.12f, 0.3f + i * 0.12f));
            if(grow <= 0.01f) break;
            //the last one is in the center
            float rot = i * 360f / (amount - 1) + 45f, dst = i == amount - 1 ? 0f : offset * (1f - gather * 0.8f), r = size * grow * (i == amount - 1 ? 1.3f : 1f) + Mathf.absin(build.totalProgress() + i * 11f, 8f, 0.1f) * w;
            float px = x + Angles.trnsx(rot, dst), py = y + Angles.trnsy(rot, dst), age = Mathf.curve(p, 0.3f + i * 0.12f, 0.9f);
            Draw.color(Tmp.c1.set(color).mul(shade, shade, shade, 1f));
            Fill.poly(px, py, 8, r, 22.5f);
            Draw.color(Tmp.c1.set(color).lerp(ripe, 0.35f + 0.65f * age).mul(shade, shade, shade, 1f));
            Fill.poly(px, py, 8, r * 0.58f, 22.5f);
        }

        if(Lod.l1 && out < 1f){
            float z = Draw.z(), a = Lod.alpha1;
            Draw.z(Layer.block + 0.01f);
            drawRing(x, y, 8, 22.5f, out, a, 2f, 8f, ripe);
            drawOutput(x, y, out, a, 6f, ripe);
            Draw.z(z);
        }
        Draw.reset();
    }
}

package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.world.*;

/** Items fall into a crucible, melt into a growing pool, and leave it as the finished item. */
public class DrawMelt extends DrawCycle{
    public Color crust = Color.valueOf("4a3836"), cold = Color.valueOf("8c3a24"), warm = Color.valueOf("ff9440"), hot = Color.valueOf("ffef99");
    /** Radius of the crucible and of the ring around it. */
    public float radius = 2.35f, ringRadius = 3.3f;
    /** Distance from which the ingredients come. */
    public float inputRange = 6f;
    public float lightRadius = 32f, lightAlpha = 0.65f;

    public DrawMelt(){
    }

    public DrawMelt(Color hot){
        this.hot = hot;
    }

    @Override
    public void load(Block block){
        super.load(block);
        block.emitLight = true;
        block.lightClipSize = Math.max(block.lightClipSize, lightRadius * 2f * block.size);
    }

    protected float heat(float p){
        return Mathf.curve(p, 0.2f, 0.92f);
    }

    /** Draws molten material. Without power, it stays, but turns into a dark crust. */
    protected void drawPool(float x, float y, float r, float heat, float w){
        if(r < 0.05f) return;
        Tmp.c1.set(cold).lerp(warm, Mathf.clamp(heat * 1.6f)).lerp(crust, 1f - w);
        Draw.color(Tmp.c1);
        Fill.poly(x, y, 8, r, 22.5f);
        Tmp.c1.set(warm).lerp(hot, heat);
        Draw.color(Tmp.c1, w * Mathf.clamp(heat * 2f));
        Fill.poly(x, y, 8, r * 0.72f, 22.5f);
        Draw.color(1f, 1f, 1f, w * Mathf.curve(heat, 0.4f, 1f));
        Fill.poly(x, y, 8, r * 0.42f, 22.5f);
    }

    protected void drawHeatRing(float x, float y, float r, float heat, float w){
        Tmp.c1.set(cold).lerp(warm, heat);
        Lines.stroke(1.5f, Tmp.c1);
        Draw.alpha(w * heat * 0.5f);
        Lines.poly(x, y, 8, r, 22.5f);
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y, out = out(build);

        float z = Draw.z();
        Draw.z(Layer.block + 0.01f);

        //what is left after the last item leaves quickly
        float drain = 1f - Mathf.clamp(since(build) / Math.min(outTime * 0.35f, 6f));
        float fill = Math.max(Interp.smooth.apply(Mathf.curve(p, 0.22f, 0.86f)) * 0.86f + Interp.pow3In.apply(Mathf.curve(p, 0.86f, 1f)) * 0.3f, drain);
        float heat = Math.max(heat(p), drain);

        drawHeatRing(x, y, ringRadius, heat, w);
        if(fill > 0.01f){
            drawPool(x, y, radius * (0.25f + 0.75f * fill) * Mathf.clamp(fill * 6f) + Mathf.absin(build.totalProgress(), 5f, 0.12f), heat, w);
        }

        if(Lod.l1){
            float a = Lod.alpha1;
            drawInputs(x, y, p, a * w, inputRange, 1.25f, 0.05f, 0.38f);
            drawRing(x, y, 8, 22.5f, out, a, radius, radius + 4.6f, hot);
            drawSparks(build, out, a, 6, 4f, 10f, Tmp.c1.set(hot).lerp(warm, out));
            drawOutput(x, y, out, a, 5.8f, Tmp.c1.set(hot).lerp(warm, out));
        }

        Draw.reset();
        Draw.z(z);
    }

    @Override
    public void drawLight(Building build){
        float heat = Math.max(heat(build.progress()), 1f - out(build)), power = (0.45f + 0.55f * heat) * build.warmup();
        Drawf.light(build.x, build.y, lightRadius * power * build.block.size, Tmp.c1.set(warm).lerp(hot, heat), lightAlpha * power);
    }
}

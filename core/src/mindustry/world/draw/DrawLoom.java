package mindustry.world.draw;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.world.*;

/** Weaves a piece of fabric, one thread at a time. */
public class DrawLoom extends DrawCycle{
    public Color warp = Color.valueOf("ffd59e"), weft = Color.valueOf("e08a5a");
    public int threads = 5;
    public float radius = 4f, spacing = 1.35f, stroke = 0.85f;

    protected TextureRegion icon;

    protected float half(float offset){
        //the opening is an octagon
        return Math.min(radius, radius * 1.414f - Math.abs(offset)) + 0.2f;
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y, shade = 0.5f + 0.5f * w;

        float across = Mathf.curve(p, 0.04f, 0.36f) * threads, along = Mathf.curve(p, 0.4f, 0.95f) * threads;
        for(int i = 0; i < threads; i++){
            float t = Interp.pow2Out.apply(Mathf.clamp(across - i));
            if(t <= 0f) break;
            float offset = (i - (threads - 1) / 2f) * spacing, half = half(offset);
            Lines.stroke(stroke, Tmp.c1.set(warp).mul(shade, shade, shade, 1f));
            Lines.line(x + offset, y + half, x + offset, y + half - half * 2f * t, false);
        }

        for(int i = 0; i < threads; i++){
            float t = Interp.smooth.apply(Mathf.clamp((along - i) * 1.15f));
            if(t <= 0f) break;
            float offset = ((threads - 1) / 2f - i) * spacing, half = half(offset);
            int side = i % 2 == 0 ? 1 : -1;
            float end = x + side * (half * 2f * t - half);
            Lines.stroke(stroke, Tmp.c1.set(weft).mul(shade, shade, shade, 1f));
            Lines.line(x - side * half, y + offset, end, y + offset, false);

            //goes above one thread and below the next
            for(int j = 0; j < threads; j++){
                float ox = (j - (threads - 1) / 2f) * spacing;
                if((i + j) % 2 == 0 && Math.abs(ox) < half(offset) && (end - x - ox) * side > 0f){
                    Draw.color(Tmp.c1.set(warp).mul(shade, shade, shade, 1f));
                    Fill.square(x + ox, y + offset, stroke * 0.5f);
                }
            }

            if(t < 1f){
                Draw.color(Tmp.c1.set(Color.white).lerp(warp, 1f - w), 0.4f + 0.6f * w);
                Fill.rect(end, y + offset, 2f, 1.25f);
            }
        }

        if(Lod.l1){
            float out = out(build), a = Lod.alpha1, z = Draw.z();
            if(out < 1f){
                //the finished piece tightens
                Draw.color(Tmp.c1.set(Color.white).lerp(warp, out), a * (1f - out));
                Fill.poly(x, y, 8, radius * 1.08f * (1f - 0.5f * Interp.pow2Out.apply(out)), 22.5f);
                Draw.z(Layer.block + 0.01f);
                drawRing(x, y, 8, 22.5f, out, a, 4f, 8.5f, warp);
                drawOutput(x, y, out, a, 6.5f, warp);
                Draw.z(z);
            }
        }
        Draw.reset();
    }

    @Override
    public void load(Block block){
        super.load(block);
        icon = Core.atlas.find(block.name + "-weave");
    }

    @Override
    public TextureRegion[] icons(Block block){
        return new TextureRegion[]{icon};
    }
}

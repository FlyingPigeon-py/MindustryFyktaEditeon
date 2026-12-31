package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.world.*;

/** Lightning from four sides feeds a star, which collapses and strikes. */
public class DrawSurge extends DrawCycle{
    public Color dark = Color.valueOf("7a5a4a"), color = Color.valueOf("f3e979"), glow = Color.valueOf("ffb380");
    public float radius = 4.2f, arcStart = 9f, lightRadius = 60f;

    @Override
    public void load(Block block){
        super.load(block);
        block.emitLight = true;
        block.lightClipSize = Math.max(block.lightClipSize, lightRadius * 2f);
    }

    protected float charge(float p){
        return Mathf.curve(p, 0.22f, 0.86f);
    }

    protected void star(float x, float y, float r, float inner, float rotation){
        for(int i = 0; i < 4; i++){
            Drawf.tri(x, y, inner * 2f, r, i * 90f + rotation);
        }
        Fill.square(x, y, inner, 45f + rotation);
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y, out = out(build), charge = charge(p), collapse = Interp.pow3In.apply(Mathf.curve(p, 0.86f, 1f));
        float z = Draw.z();
        Draw.z(Layer.block + 0.01f);

        if(charge > 0f){
            float r = (1f + (radius - 1f) * charge) * (1f - collapse * 0.7f) + Mathf.absin(build.totalProgress(), 3f, 0.25f) * w;
            Draw.color(Tmp.c1.set(glow).lerp(dark, 1f - w));
            star(x, y, r, r * 0.38f, 0f);
            Draw.color(Tmp.c1.set(color).lerp(Color.white, collapse), w);
            star(x, y, r * 0.72f, r * 0.27f, 0f);
            Draw.color(1f, 1f, 1f, w * charge);
            Fill.square(x, y, r * 0.16f, 45f);
        }

        if(Lod.l1){
            float a = Lod.alpha1;

            //one more side joins in with every quarter
            if(charge > 0f && w > 0.1f){
                int time = (int)(build.totalProgress() / 3f);
                for(int i = 0; i < 4; i++){
                    if(charge < i * 0.22f) break;
                    rand.setSeed(build.pos() + time * 31L + i * 7L);
                    //flickers less in the beginning than at the end
                    if(rand.chance(0.45f - charge * 0.3f)) continue;
                    float rot = 90f - i * 90f, dx = Angles.trnsx(rot, 1f), dy = Angles.trnsy(rot, 1f), lx = x + dx * arcStart, ly = y + dy * arcStart;
                    Lines.stroke(0.7f + 0.5f * charge, Tmp.c1.set(color).lerp(Color.white, 0.4f));
                    Draw.alpha(a * w);
                    for(int j = 1; j <= 4; j++){
                        float dst = Mathf.lerp(arcStart, 1f, j / 4f), side = j == 4 ? 0f : rand.range(1.3f), nx = x + dx * dst - dy * side, ny = y + dy * dst + dx * side;
                        Lines.line(lx, ly, nx, ny);
                        lx = nx;
                        ly = ny;
                    }
                }
            }

            drawInputs(x, y, p, a * w, 10f, 1.6f, 0f, 0.3f);

            if(out < 1f){
                float strike = Mathf.clamp(out * 1.7f);
                if(strike < 1f){
                    Draw.color(Tmp.c1.set(Color.white).lerp(color, strike), a);
                    star(x, y, 12f * (1f - strike * 0.4f), 2.6f * (1f - strike), 0f);
                }
                drawRing(x, y, 4, 0f, out, a, 4f, 14f, color);
                drawSparks(build, out, a, 8, 5f, 14f, Tmp.c1.set(Color.white).lerp(color, out));
                drawOutput(x, y, out, a, 7f, Tmp.c1.set(color).lerp(glow, out));
            }
        }

        Draw.reset();
        Draw.z(z);
    }

    @Override
    public void drawLight(Building build){
        float power = Math.max(charge(build.progress()), 1f - out(build)) * build.warmup();
        Drawf.light(build.x, build.y, lightRadius * (0.5f + 0.5f * power), color, 0.65f * power);
    }
}

package mindustry.world.draw;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.world.*;

/** Four rams compress a piece of material in several hits, each one is harder than the last. */
public class DrawRams extends DrawCycle{
    /** Progress at which every hit lands. */
    public float[] hits = {0.36f, 0.62f, 0.92f};
    /** Reach of every hit, and the size of the piece after it. */
    public float[] reach = {1.15f, 1.75f, 2.5f}, sizes = {2.65f, 2.05f, 1.45f};
    public float startSize = 3f, headOffset = 5.5f, rodStart = 7.4f;

    protected TextureRegion[] heads = new TextureRegion[4], rods = new TextureRegion[4];
    protected TextureRegion icon;
    protected Color from = Color.white, to = Color.white;

    @Override
    public void load(Block block){
        super.load(block);
        for(int i = 0; i < 4; i++){
            heads[i] = Core.atlas.find(block.name + "-ram" + i);
            rods[i] = Core.atlas.find(block.name + "-rod" + i);
        }
        icon = Core.atlas.find(block.name + "-rams");
        to = output == null ? Color.white : output.color;
        from = inputs.isEmpty() ? Items.titanium.color : inputs.first().color;
    }

    /** @return distance of the rams from their resting position. */
    protected float reach(float p){
        for(int i = 0; i < hits.length; i++){
            float start = hits[i] - 0.075f, end = i == hits.length - 1 ? 1.06f : hits[i] + 0.17f;
            if(p >= start - 0.09f && p < start){
                //pull back before the hit
                return -0.45f * Interp.pow2Out.apply((p - start + 0.09f) / 0.09f);
            }else if(p >= start && p < hits[i]){
                return Mathf.lerp(-0.45f, reach[i], Interp.pow3In.apply((p - start) / 0.075f));
            }else if(p >= hits[i] && p < end){
                return reach[i] * (1f - Interp.pow2.apply(Mathf.curve(p, hits[i] + 0.03f, end)));
            }
        }
        return 0f;
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y, push = reach(p);

        //the last hit ends after the item is finished
        float out = out(build);
        push = Math.max(push, reach[reach.length - 1] * 0.35f * (1f - Interp.pow2.apply(Mathf.clamp(since(build) / 6f))));

        int done = 0;
        float shock = 0f, power = 0f;
        for(int i = 0; i < hits.length; i++){
            if(p >= hits[i]){
                done = i + 1;
                shock = Mathf.curve(p, hits[i], hits[i] + 0.16f);
                power = (i + 1f) / hits.length;
            }
        }

        //without power, everything stays where it was
        if(p > 0.1f){
            float previous = done == 0 ? startSize : sizes[done - 1];
            float size = previous * Interp.swingOut.apply(Mathf.curve(p, 0.1f, 0.24f));
            if(done < hits.length) size = Mathf.lerp(size, sizes[done], Interp.pow3In.apply(Mathf.curve(p, hits[done] - 0.03f, hits[done])));

            Tmp.c1.set(from).lerp(to, done / (float)hits.length);
            //glows after a hit
            Tmp.c1.lerp(Color.white, (done == 0 ? 0f : 1f - shock) * 0.75f * w);
            Tmp.c2.set(Tmp.c1).mul(0.72f, 0.72f, 0.76f, 1f);
            Draw.color(Tmp.c2);
            Fill.poly(x, y, 8, size * 1.14f, 22.5f);
            Draw.color(Tmp.c1);
            Fill.poly(x, y, 8, size * 0.84f, 22.5f);
            Draw.color();
        }

        for(int i = 0; i < 4; i++){
            float rot = i * 90f, dx = Angles.trnsx(rot, 1f), dy = Angles.trnsy(rot, 1f), head = -headOffset + push, length = head + rodStart;
            Draw.rect(rods[i], x + dx * (head - length / 2f), y + dy * (head - length / 2f), length, rods[i].height * rods[i].scl(), rot);
            Draw.rect(heads[i], x + dx * head, y + dy * head, rot);
        }

        if(Lod.l1){
            float z = Draw.z(), a = Lod.alpha1;
            Draw.z(Layer.block + 0.01f);

            if(done > 0 && shock < 1f && w > 0.01f){
                Lines.stroke(1.5f * power * (1f - shock), Tmp.c1.set(to).lerp(Color.white, 0.5f));
                Draw.alpha(a * w * (1f - shock));
                Lines.square(x, y, 2f + (1.5f + 4f * power) * Interp.pow3Out.apply(shock), 45f);
            }

            Tmp.c1.set(to).lerp(Color.white, 0.5f);
            drawSparks(build, out, a, 5, 4f, 10f, Tmp.c1);
            drawOutput(x, y, out, a, 5.8f, Tmp.c1);
            Draw.z(z);
        }
        Draw.reset();
    }

    @Override
    public void drawPlan(Block block, BuildPlan plan, Eachable<BuildPlan> list){
        Draw.rect(icon, plan.drawx(), plan.drawy());
    }

    @Override
    public TextureRegion[] icons(Block block){
        return new TextureRegion[]{icon};
    }
}

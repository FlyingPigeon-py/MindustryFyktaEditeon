package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.type.*;
import mindustry.world.*;
import mindustry.world.consumers.*;
import mindustry.world.blocks.production.*;
import mindustry.world.blocks.production.GenericCrafter.*;
import mindustry.world.blocks.production.Separator.*;

/** Base for animations that follow a crafting cycle: ingredients come in, something happens, and the finished item leaves. */
public abstract class DrawCycle extends DrawBlock{
    /** Ingredients that are shown coming in. Filled automatically. */
    protected final Seq<Item> inputs = new Seq<>();
    protected @Nullable Item output;
    /** Duration of the finish in ticks. */
    protected float outTime = 18f;
    /** Strength of the finish. Lower for fast blocks, or else large bases would flicker. */
    protected float soft = 1f;

    @Override
    public void load(Block block){
        inputs.clear();
        for(Consume cons : block.consumers){
            if(cons instanceof ConsumeItems items){
                //take turns, so that equal items are not next to each other
                for(int i = 0; i < 4; i++){
                    for(ItemStack stack : items.items){
                        if(i < stack.amount && inputs.size < 4) inputs.add(stack.item);
                    }
                }
            }
        }

        float time = 60f;
        if(block instanceof GenericCrafter crafter){
            output = crafter.outputItem == null ? null : crafter.outputItem.item;
            time = crafter.craftTime;
        }
        outTime = Math.min(18f, time * 0.5f);
        soft = Mathf.clamp(time / 45f, 0.5f, 1f);
    }

    /** @return ticks since something was finished. */
    protected static float since(Building build){
        return build instanceof GenericCrafterBuild b ? b.sinceCraft : build instanceof SeparatorBuild s ? s.sinceCraft : 1000f;
    }

    /** @return 0-1 while an item is leaving, 1 otherwise. */
    protected float out(Building build){
        return Mathf.clamp(since(build) / outTime);
    }

    /** Ingredients slide in from the sides one after another, getting smaller as they fall. */
    protected void drawInputs(float x, float y, float p, float alpha, float range, float size, float from, float to){
        if(inputs.isEmpty() || p <= from || p >= to) return;
        float step = (to - from) * 0.15f;
        for(int i = 0; i < 4; i++){
            float t = Mathf.curve(p, from + i * step, to - (3 - i) * step);
            if(t <= 0f || t >= 1f) continue;
            float dst = range * (1f - Interp.pow2In.apply(t)), rot = i * 90f + 90f;
            Draw.color(inputs.get(i % inputs.size).color, alpha);
            Fill.square(x + Angles.trnsx(rot, dst), y + Angles.trnsy(rot, dst), size * (1f - 0.5f * t * t) * Mathf.clamp(t * 5f), t * 140f + 45f);
        }
    }

    /** The finished item is thrown upwards, towards the camera. */
    protected void drawOutput(float x, float y, float out, float alpha, float size, Color glow){
        if(out >= 1f || output == null) return;
        size *= Interp.swingOut.apply(Mathf.clamp(out * 2.4f)) * (1f - Interp.pow3In.apply(Mathf.curve(out, 0.55f, 1f)));
        //glowing underneath, or else a gray item is lost on a gray block
        Draw.color(glow, alpha * (1f - out * out) * soft);
        Fill.poly(x, y, 8, size * 0.62f, 22.5f);
        Draw.color(1f, 1f, 1f, alpha);
        Draw.rect(output.fullIcon, x, y, size, size);
    }

    protected void drawRing(float x, float y, int sides, float rotation, float out, float alpha, float from, float to, Color color){
        if(out >= 1f) return;
        Lines.stroke(1.2f * (1f - out) * soft, color);
        Draw.alpha(alpha * (1f - out) * soft);
        Lines.poly(x, y, sides, Mathf.lerp(from, to, Interp.pow3Out.apply(out)), rotation);
    }

    /** Short lines that fly outwards. */
    protected void drawSparks(Building build, float out, float alpha, int amount, float from, float to, Color color){
        if(out >= 1f) return;
        rand.setSeed(build.pos());
        Lines.stroke(1.1f * (1f - out * 0.7f), color);
        Draw.alpha(alpha * Mathf.clamp((1f - out) * 2f));
        float fly = Interp.pow3Out.apply(out);
        for(int i = 0; i < amount; i++){
            float rot = (i + rand.range(0.35f)) * 360f / amount + 20f, dst = Mathf.lerp(from, to * rand.random(0.7f, 1f), fly);
            Lines.lineAngle(build.x + Angles.trnsx(rot, dst), build.y + Angles.trnsy(rot, dst), rot, 2.6f * (1f - out));
        }
    }

    /** Light that follows something that rotates, longer when it is faster. The speed is 0-1, negative values turn the other way. */
    protected void drawSwirl(float x, float y, float radius, float width, int amount, float angle, float speed, float alpha, Color color){
        float abs = Math.min(Math.abs(speed), 1f);
        if(abs < 0.05f) return;
        for(int j = 0; j < 3; j++){
            //three pieces, each one is weaker and thinner
            Lines.stroke(width * (1f - j * 0.25f), color);
            Draw.alpha(alpha * abs * (0.9f - j * 0.28f));
            float len = 88f / amount * abs;
            for(int i = 0; i < amount; i++){
                Lines.arc(x, y, radius, len / 360f, i * 360f / amount + angle + (speed > 0 ? -(j + 1) * len : j * len));
            }
        }
    }
}

package mindustry.world.draw;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.world.*;
import mindustry.world.blocks.production.*;
import mindustry.world.blocks.production.Separator.*;

/** Blades of a separator. They spin up, stop abruptly, and throw the resulting item out of one of the ports. */
public class DrawEject extends DrawCycle{
    public TextureRegion region;
    public String suffix = "-spinner";
    /** Only every nth item is shown, for blocks that are too fast to follow. */
    public int every = 1;
    public float itemSize = 5f, inputRange = 0f;
    /** Turns per item. Has to be a multiple of a quarter, so that the blades end where they started. */
    public float turns = 1.25f;
    public float ringRadius = 3.5f, ringWidth = 0.9f;
    public float hubRadius = 2.1f, portStart = 4.4f, portEnd = 7.4f, portWidth = 3.4f;

    protected float time = 35f, ejectTime = 16f;

    protected float spin(float p){
        //slow start, sudden stop that goes slightly too far
        float t = Mathf.curve(p, 0.06f, 0.9f), angle = Interp.pow3In.apply(t) * 0.75f + t * 0.25f;
        return angle * turns * 360f + Mathf.sin(Mathf.curve(p, 0.9f, 1f) * Mathf.PI) * 14f;
    }

    @Override
    public void draw(Building build){
        Drawf.spinSprite(region, build.x, build.y, -spin(build.progress()));
    }

    /** Has to be drawn above the block, so it is a separate step. */
    public DrawBlock top(){
        return new DrawBlock(){
            @Override
            public void draw(Building build){
                drawTop(build);
            }
        };
    }

    protected void drawTop(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y;
        if(!Lod.l1 || !(build instanceof SeparatorBuild sep)) return;

        float z = Draw.z(), a = Lod.alpha1;
        Draw.z(Layer.block + 0.01f);

        //the center charges with the color of the liquid
        float charge = Interp.pow2In.apply(Mathf.curve(p, 0.25f, 0.95f));
        Tmp.c1.set(build.liquids.current().color).lerp(Color.white, charge * 0.35f);
        Draw.color(Tmp.c1, a * w * charge * 0.9f);
        Fill.poly(x, y, 4, hubRadius * (0.5f + 0.5f * charge), 0f);

        float speed = p > 0.89f ? 0f : (spin(p + 0.01f) - spin(p)) / (turns * 3.6f) / 2.6f;
        drawSwirl(x, y, ringRadius, ringWidth, 4, -spin(p), -speed, a * w, Tmp.c1.set(build.liquids.current().color).lerp(Color.white, 0.55f));

        if(inputRange > 0f) drawInputs(x, y, p, a * w, inputRange, 1.3f, 0.05f, 0.5f);

        int skipped = Math.floorMod(sep.seed, every);
        float out = Mathf.clamp((since(build) + skipped * time) / ejectTime);
        Item item = sep.result(skipped);
        if(out < 1f && item != null){
            float rot = sep.port(skipped) * 90f, dx = Angles.trnsx(rot, 1f), dy = Angles.trnsy(rot, 1f);
            Tmp.c1.set(item.color).lerp(Color.white, 0.3f);

            //the port lights up in the color of the item
            Draw.color(Tmp.c1, a * (1f - Interp.pow2In.apply(out)) * 0.85f);
            Lines.stroke(portWidth);
            Lines.line(x + dx * portStart, y + dy * portStart, x + dx * portEnd, y + dy * portEnd, false);

            float dst = Mathf.lerp(1f, portEnd - 0.6f, Interp.pow3Out.apply(out)), tail = Math.max(dst - 4.5f * (1f - out), 0.5f);
            Draw.color(Color.white, a * (1f - out) * 0.8f);
            Lines.stroke(1.7f * (1f - out));
            Lines.line(x + dx * tail, y + dy * tail, x + dx * dst, y + dy * dst, false);

            float size = itemSize * Mathf.clamp(out * 7f) * (1f - Interp.pow3In.apply(Mathf.curve(out, 0.6f, 1f)));
            Draw.color(1f, 1f, 1f, a);
            Draw.rect(item.fullIcon, x + dx * dst, y + dy * dst, size, size);
        }

        Draw.reset();
        Draw.z(z);
    }

    @Override
    public void drawPlan(Block block, BuildPlan plan, Eachable<BuildPlan> list){
        Drawf.spinSprite(region, plan.drawx(), plan.drawy(), 0f);
    }

    @Override
    public TextureRegion[] icons(Block block){
        return new TextureRegion[]{region};
    }

    @Override
    public void load(Block block){
        super.load(block);
        time = block instanceof Separator sep ? sep.craftTime : 35f;
        ejectTime = Math.min(16f, time * every * 0.6f);
        region = Core.atlas.find(block.name + suffix);
    }
}

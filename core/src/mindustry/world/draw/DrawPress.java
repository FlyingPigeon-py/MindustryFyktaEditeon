package mindustry.world.draw;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.world.*;

/** Draws a plate that gets lifted slowly, then slammed down while something is crafted. */
public class DrawPress extends DrawCycle{
    public TextureRegion region;
    public String suffix = "-press";
    /** Hits per crafting cycle. */
    public int hits = 2;
    /** How much smaller the plate looks when it is down. */
    public float depth = 0.13f;
    public Color dust = Color.valueOf("8f8b96"), spark = Color.valueOf("cfd6e6");

    public DrawPress(String suffix, int hits){
        this.suffix = suffix;
        this.hits = hits;
    }

    public DrawPress(){
    }

    @Override
    public void draw(Building build){
        float cycle = build.progress() * hits, phase = cycle % 1f, x = build.x, y = build.y;
        //the last hit of a cycle is when the item is finished
        float shock = cycle >= 1f ? Mathf.clamp(phase / 0.3f) : out(build), power = (cycle >= 1f ? 0.55f * build.warmup() : 1f) * soft;
        float down = phase > 0.88f ? Interp.pow3In.apply((phase - 0.88f) / 0.12f) : Interp.pow2.apply(1f - phase / 0.88f);
        down *= build.warmup();

        if(shock < 1f){
            //the whole block jolts
            float jolt = 1f + 0.035f * power * Mathf.sin(shock * Mathf.PI) * (1f - shock);
            Draw.rect(build.block.region, x, y, build.block.size * 8f * jolt, build.block.size * 8f * jolt);
        }

        float size = 1f - down * depth, shade = 1f - down * 0.16f;
        Draw.color(shade, shade, shade, 1f);
        Draw.rect(region, build.x, build.y, region.width * region.scl() * size, region.height * region.scl() * size);
        Draw.color();

        if(Lod.l1 && shock < 1f){
            float z = Draw.z(), a = Lod.alpha1, half = region.width * region.scl() / 2f;
            Draw.z(Layer.block + 0.01f);

            //dust is pushed out from below the plate
            rand.setSeed(build.pos());
            Draw.color(dust, a * power);
            for(int i = 0; i < 8; i++){
                float rot = i / 2 * 90f, side = (i % 2 == 0 ? 0.5f : -0.5f) * half + rand.range(half * 0.3f), dst = half + (2f + rand.random(2.2f)) * Interp.pow3Out.apply(shock) * (0.6f + power * 0.4f);
                float dx = Angles.trnsx(rot, 1f), dy = Angles.trnsy(rot, 1f);
                Fill.square(x + dx * dst - dy * side, y + dy * dst + dx * side, rand.random(0.8f, 1.3f) * (1f - shock), 45f * shock);
            }
            Lines.stroke(1.3f * power * (1f - shock), Color.white);
            Draw.alpha(a * (1f - shock));
            Lines.square(x, y, half + 0.6f + 2.4f * Interp.pow3Out.apply(shock));

            if(cycle < 1f) drawOutput(x, y, shock, a, 5.6f, spark);
            Draw.reset();
            Draw.z(z);
        }
    }

    @Override
    public void drawPlan(Block block, BuildPlan plan, Eachable<BuildPlan> list){
        Draw.rect(region, plan.drawx(), plan.drawy());
    }

    @Override
    public TextureRegion[] icons(Block block){
        return new TextureRegion[]{region};
    }

    @Override
    public void load(Block block){
        super.load(block);
        region = Core.atlas.find(block.name + suffix);
    }
}

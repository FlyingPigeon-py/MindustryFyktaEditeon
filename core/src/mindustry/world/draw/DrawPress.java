package mindustry.world.draw;

import arc.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.world.*;

/** Draws a plate that gets lifted slowly, then slammed down while something is crafted. */
public class DrawPress extends DrawBlock{
    public TextureRegion region;
    public String suffix = "-press";
    /** Hits per crafting cycle. */
    public int hits = 2;
    /** How much smaller the plate looks when it is down. */
    public float depth = 0.13f;

    public DrawPress(String suffix, int hits){
        this.suffix = suffix;
        this.hits = hits;
    }

    public DrawPress(){
    }

    @Override
    public void draw(Building build){
        float phase = (build.progress() * hits) % 1f;
        float down = phase > 0.88f ? Interp.pow3In.apply((phase - 0.88f) / 0.12f) : Interp.pow2.apply(1f - phase / 0.88f);
        down *= build.warmup();

        float size = 1f - down * depth, shade = 1f - down * 0.16f;
        Draw.color(shade, shade, shade, 1f);
        Draw.rect(region, build.x, build.y, region.width * region.scl() * size, region.height * region.scl() * size);
        Draw.color();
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
        region = Core.atlas.find(block.name + suffix);
    }
}

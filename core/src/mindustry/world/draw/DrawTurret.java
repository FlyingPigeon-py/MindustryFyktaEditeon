package mindustry.world.draw;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.ctype.*;
import mindustry.entities.part.*;
import mindustry.entities.part.DrawPart.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.world.*;
import mindustry.world.blocks.defense.turrets.*;
import mindustry.world.blocks.defense.turrets.Turret.*;

/** Extend to implement custom drawing behavior for a turret. */
public class DrawTurret extends DrawBlock{
    protected static final Rand rand = new Rand();
    /** Color of the inside of a turret, visible when its panels are open. */
    protected static final Color insideColor = Color.valueOf("24242c");

    /** Snaps back with a shot, and returns more slowly towards the end. */
    public static final PartProgress kick = p -> p.recoil * p.recoil;
    /** Opens right after a shot, and closes again shortly before the next one. */
    public static final PartProgress vent = p -> {
        float time = 1f - Mathf.clamp(p.recoil);
        return Interp.smooth.apply(Mathf.clamp(time / 0.12f)) * (1f - Interp.smooth.apply(Mathf.curve(time, 0.5f, 1f)));
    };
    /** Follows the charge before a shot, and closes after it. */
    public static final PartProgress charged = p -> Math.max(Interp.pow2Out.apply(Mathf.clamp(p.charge)), Interp.smooth.apply(Mathf.clamp(p.recoil)));

    /** @return fast shaking while the turret is firing. */
    public static PartProgress shake(float offset){
        return p -> p.warmup * Mathf.absin(Time.time + offset + p.x * 0.7f, 0.9f, 1f);
    }

    /** @return slow movement of a turret that is ready to fire, combined with something else. */
    public static PartProgress idle(PartProgress other, float amount){
        return p -> Math.max(other.get(p), p.warmup * Mathf.absin(Time.time + p.x, 6f, amount));
    }

    public Seq<DrawPart> parts = new Seq<>();
    public ObjectMap<UnlockableContent, DrawPart[]> ammoParts = new ObjectMap<>();
    /** Prefix to use when loading base region. */
    public String basePrefix = "";
    /** Overrides the liquid to draw in the liquid region. */
    public @Nullable Liquid liquidDraw;
    public float turretLayer = Layer.turret, shadowLayer = Layer.turret - 0.5f, heatLayer = Layer.turretHeat;
    public TextureRegion base, liquid, top, heat, preview, outline;

    public DrawTurret(String basePrefix){
        this.basePrefix = basePrefix;
    }

    public DrawTurret(){
    }

    /** Adds a part that slides into the turret. */
    public DrawTurret barrel(String suffix, float moveX, float moveY, PartProgress progress, int recoilIndex){
        var part = new RegionPart(suffix);
        part.under = true;
        part.moveX = moveX;
        part.moveY = moveY;
        part.progress = progress;
        part.recoilIndex = recoilIndex;
        parts.add(part);
        return this;
    }

    public DrawTurret barrel(String suffix, float moveY, PartProgress progress){
        return barrel(suffix, 0f, moveY, progress, -1);
    }

    /** Adds a left and right part that move away from the center. */
    public DrawTurret panels(String suffix, float moveX, float moveY, float rotation, PartProgress progress){
        for(int side : Mathf.signs){
            var part = new RegionPart(suffix + (side == -1 ? "-l" : "-r"));
            part.moveX = moveX * side;
            part.moveY = moveY;
            part.moveRot = -rotation * side;
            part.progress = progress;
            parts.add(part);
        }
        return this;
    }

    /** Adds the glowing inside of the turret below its panels. Has to be added before them. */
    public DrawTurret inside(Color hot, PartProgress progress){
        var part = new RegionPart("-vent");
        part.outline = false;
        part.color = insideColor;
        part.colorTo = hot;
        part.progress = progress;
        parts.add(part);
        return this;
    }

    /** Format: [unlockableContent1, seq1, unlockableContent2, seq2...] */
    public void setAmmoParts(Object... objects){
        for(int i = 0; i < objects.length; i+= 2){
            ammoParts.put((UnlockableContent)objects[i], ((Seq<DrawPart>)objects[i + 1]).toArray(DrawPart.class));
        }
    }

    @Override
    public void getRegionsToOutline(Block block, Seq<TextureRegion> out){
        for(var part : parts){
            part.getOutlines(out);
        }

        for(var parts : ammoParts.values()){
            for(var part : parts){
                part.getOutlines(out);
            }
        }

        if(block.region.found() && !(block.outlinedIcon > 0 && block.outlinedIcon < block.getGeneratedIcons().length && block.getGeneratedIcons()[block.outlinedIcon].equals(block.region))){
            out.add(block.region);
        }

        block.resetGeneratedIcons();
    }

    @Override
    public void drawPlan(Block block, BuildPlan plan, Eachable<BuildPlan> list){
        Draw.rect(base, plan.drawx(), plan.drawy());
        Draw.rect(preview, plan.drawx(), plan.drawy(), block.rotate ? plan.rotation * 90f - 90f : 0f);
        if(top.found()){
            Draw.rect(top, plan.drawx(), plan.drawy(), block.rotate ? plan.rotation * 90f - 90f : 0f);
        }
    }

    @Override
    public void draw(Building build){
        Turret turret = (Turret)build.block;
        TurretBuild tb = (TurretBuild)build;

        Draw.rect(base, build.x, build.y);
        Draw.color();

        Draw.z(shadowLayer);

        Drawf.shadow(preview, build.x + tb.recoilOffset.x - turret.elevation, build.y + tb.recoilOffset.y - turret.elevation, tb.drawrot());

        Draw.z(turretLayer);

        drawTurret(turret, tb);
        drawHeat(turret, tb);

        if(parts.size > 0){
            if(outline.found()){
                //draw outline under everything when parts are involved
                Draw.z(turretLayer - 0.01f);
                Draw.rect(outline, build.x + tb.recoilOffset.x, build.y + tb.recoilOffset.y, tb.drawrot());
                Draw.z(turretLayer);
            }

            float progress = tb.progress();

            //TODO no smooth reload
            var params = DrawPart.params.set(build.warmup(), 1f - progress, 1f - progress, tb.heat, tb.curRecoil, tb.charge, tb.x + tb.recoilOffset.x, tb.y + tb.recoilOffset.y, tb.rotation);

            for(var part : parts){
                params.setRecoil(part.recoilIndex >= 0 && tb.curRecoils != null ? tb.curRecoils[part.recoilIndex] : tb.curRecoil);
                part.draw(params);
            }
        }
        if(ammoParts.size > 0 && tb.getAmmoContent() != null){
            float progress = tb.progress();
            var params = DrawPart.params.set(build.warmup(), 1f - progress, 1f - progress, tb.heat, tb.curRecoil, tb.charge, tb.x + tb.recoilOffset.x, tb.y + tb.recoilOffset.y, tb.rotation);

            var parts = ammoParts.get(tb.getAmmoContent());
            if(parts != null){
                for(var part : parts){
                    params.setRecoil(part.recoilIndex >= 0 && tb.curRecoils != null ? tb.curRecoils[part.recoilIndex] : tb.curRecoil);
                    part.draw(params);
                }
            }
        }
    }

    public void drawTurret(Turret block, TurretBuild build){
        if(block.region.found()){
            Draw.rect(block.region, build.x + build.recoilOffset.x, build.y + build.recoilOffset.y, build.drawrot());
        }

        if(liquid.found()){
            Liquid toDraw = liquidDraw == null ? build.liquids.current() : liquidDraw;
            Drawf.liquid(liquid, build.x + build.recoilOffset.x, build.y + build.recoilOffset.y, build.liquids.get(toDraw) / block.liquidCapacity, toDraw.color.write(Tmp.c1).a(1f), build.drawrot());
        }

        if(top.found()){
            Draw.rect(top, build.x + build.recoilOffset.x, build.y + build.recoilOffset.y, build.drawrot());
        }
    }

    public void drawHeat(Turret block, TurretBuild build){
        if(build.heat <= 0.00001f || !heat.found()) return;

        Drawf.additive(heat, block.heatColor.write(Tmp.c1).a(build.heat), build.x + build.recoilOffset.x, build.y + build.recoilOffset.y, build.drawrot(), heatLayer);
    }

    /** Load any relevant texture regions. */
    @Override
    public void load(Block block){
        if(!(block instanceof Turret)) throw new ClassCastException("This drawer can only be used on turrets.");

        preview = Core.atlas.find(block.name + "-preview", block.region);
        outline = Core.atlas.find(block.name + "-outline");
        liquid = Core.atlas.find(block.name + "-liquid");
        top = Core.atlas.find(block.name + "-top");
        heat = Core.atlas.find(block.name + "-heat");
        base = Core.atlas.find(block.name + "-base");

        for(var part : parts){
            part.turretShading = true;
            part.load(block.name);
        }

        for(var parts : ammoParts.values()){
            for(var part : parts){
                part.turretShading = true;
                part.load(block.name);
            }
        }

        //TODO test this for mods, e.g. exotic
        if(!base.found() && block.minfo.mod != null) base = Core.atlas.find(block.minfo.mod.name + "-" + basePrefix + "block-" + block.size);
        if(!base.found()) base = Core.atlas.find(basePrefix + "block-" + block.size);
    }

    /** @return the generated icons to be used for this block. */
    @Override
    public TextureRegion[] icons(Block block){
        return top.found() ? new TextureRegion[]{base, preview, top} : new TextureRegion[]{base, preview};
    }
}

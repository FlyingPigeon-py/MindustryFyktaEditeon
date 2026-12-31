package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.graphics.gl.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.game.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.ConstructBlock.*;
import mindustry.world.meta.*;

import static arc.Core.*;
import static mindustry.Vars.*;

/**
 * Animations of blocks that are being built or taken apart. Every block is cut into parts of different shapes. Each part flies in from the builder,
 * lands exactly in its place while it is still glowing, and cools down to its real color. The block is complete when its last part lands.
 * Taking a block apart is the same in reverse and in red, and the block is gone when its last part is taken.
 * Small blocks that are built almost instantly, like conveyors, keep the regular animation.
 * Only used by the enhanced renderer, and does not affect the simulation.
 */
public class BuildRenderer{
    private static final int maxFinishes = 500;
    private static final float coolTime = 52f, heatTime = 11f, ringTime = 20f, quickTime = 45f;
    private static final float flyLayer = Layer.flyingUnitLow - 0.5f;
    private static final Color white = Color.valueOf("fff4c2"), yellow = Color.valueOf("ffc93f"), ember = Color.valueOf("e2571a");
    private static final Color whiteRed = Color.valueOf("ffc2b0"), red = Color.valueOf("ff3b30"), emberRed = Color.valueOf("8c1414"), tmp = new Color(), tint = new Color();
    private static final float[] quad = new float[24];
    private static final Vec2 vec = new Vec2();

    private final Seq<Finish> finishes = new Seq<>(false, 32, Finish.class);
    private final ObjectMap<Block, Shape> shapes = new ObjectMap<>();
    private Shader hologram;

    BuildRenderer(){
        Events.on(ResetEvent.class, e -> finishes.clear());
        Events.on(WorldLoadEvent.class, e -> finishes.clear());
    }

    void load(){
        hologram = new HologramShader();
    }

    //region construction sites

    /** Draws a construction site.
     * @return whether it was drawn. */
    public static boolean draw(ConstructBuild build){
        if(!renderer.enhanced.active()) return false;
        return renderer.enhanced.builds.drawSite(build);
    }

    private boolean drawSite(ConstructBuild build){
        Block block = build.current;
        float x = build.x, y = build.y, half = block.size * tilesize / 2f, rotation = build.rotdeg();
        int seed = build.pos();

        var a = build.assembly;
        //parts can not be tracked while the block is not visible
        if(a == null || a.block != block || Math.abs(Time.time - a.lastDrawn) > 30f){
            a = build.assembly = assembly(block, build.visualBuilder, build.team, progress(build), !build.wasConstructing, false);
        }
        a.lastDrawn = Time.time;
        if(a.quick) return false;

        a.setBuilder(build.visualBuilder, x, y);
        if(!state.isPaused() && Time.delta > 0f) follow(a, !build.wasConstructing, progress(build), Time.delta, x, y, ImpactRenderer.at(x, y, half));

        tint.set(Pal.accent).lerp(Pal.remove, build.constructColor);

        //light of the projector on the ground
        Draw.z(Layer.blockBuilding - 0.6f);
        Draw.color(tint, 0.20f + Mathf.absin(Time.time + seed % 60, 9f, 0.05f));
        Draw.rect(atlas.find("circle-shadow"), x, y, half * 3.3f, half * 3.3f);

        TextureRegion[] icons = block.getGeneratedIcons();
        if(!a.landed()){
            Draw.z(Layer.blockBuilding - 0.5f);
            Draw.color(tint, 1f);
            for(int i = 0; i < icons.length; i++){
                if(icons[i].found()) Draw.rect(icons[i], x, y, rotation(block, i, rotation));
            }
        }

        drawParts(a, x, y, rotation, Layer.blockBuilding + 0.5f, false);
        frame(x, y, half, build.progress, seed);
        Draw.reset();
        return true;
    }

    /** @return progress from 0 to 1. Some blocks are already gone before they are taken apart completely. */
    private static float progress(ConstructBuild build){
        float start = build.wasConstructing ? 0f : Math.min(build.current.deconstructThreshold, 0.99f);
        return Mathf.clamp((build.progress - start) / (1f - start));
    }

    /**
     * Moves all parts of a construction site. Flying parts follow the progress instead of the time, so that each of them arrives at a fixed progress,
     * and the last one at the very end, no matter how the speed of the builder changes.
     */
    private static void follow(Assembly a, boolean removing, float progress, float delta, float x, float y, @Nullable ImpactRenderer impacts){
        float last = a.progress, change = removing ? last - progress : progress - last;
        a.progress = progress;
        a.removing = removing;
        if(change > 0f){
            a.rate = Mathf.lerp(a.rate, change / delta, 0.2f);
            a.idle = 0f;
        }else{
            a.idle += delta;
        }
        boolean idle = a.idle > 25f;

        for(int i = 0; i < a.state.length; i++){
            float value = a.state[i];

            if(removing){
                float left = progress - a.shape.order[i];
                if(value < 1f || left <= 0f){
                    //taken, the rest of the way does not depend on the progress
                    a.state[i] = Math.min(value, 1f);
                    advance(a, i, false, delta, x, y, impacts);
                }else if(!idle && left <= heatTime * a.rate){
                    if(change > 0f) a.state[i] = 1f + (value - 1f) * left / (left + change);
                }else{
                    a.state[i] = Math.min(value + delta / coolTime, 2f);
                }
            }else if(value >= 1f){
                advance(a, i, true, delta, x, y, impacts);
            }else if(progress >= a.land[i]){
                land(a, i, x, y, impacts);
            }else if(idle){
                //nobody is building anymore, so parts do not have to hang in the air
                advance(a, i, false, delta, x, y, impacts);
            }else if(change > 0f){
                float left = a.land[i] - progress;
                if(value > 0f || left <= flight(a, i, x, y) * a.rate){
                    a.state[i] = value + (1f - value) * change / (left + change);
                    trail(a, i, x, y, impacts);
                }
            }
        }
    }

    private static float flight(Assembly a, int i, float x, float y){
        return Mathf.clamp(Mathf.dst(a.originX, a.originY, x + a.shape.x[i], y + a.shape.y[i]) / 5f, 15f, 38f);
    }

    private static void land(Assembly a, int i, float x, float y, @Nullable ImpactRenderer impacts){
        a.state[i] = 1f;
        if(impacts != null && (!a.instant || Mathf.chance(0.35))) impacts.weld(x + a.shape.x[i], y + a.shape.y[i], a.shape.radius[i], a.removing ? red : yellow);
    }

    private static void trail(Assembly a, int i, float x, float y, @Nullable ImpactRenderer impacts){
        if(impacts == null || !Mathf.chanceDelta(a.instant ? 0.05f : 0.16f)) return;
        position(a, i, a.state[i], x, y);
        impacts.drop(vec.x, vec.y, a.removing ? red : yellow);
    }

    /** Moves a part by time. Its state goes from 0 (at the builder) to 1 (has just landed) and then to 2 (cold). */
    private static void advance(Assembly a, int i, boolean attach, float delta, float x, float y, @Nullable ImpactRenderer impacts){
        float last = a.state[i], value = last;
        if(last >= 2f && attach || last <= 0f && !attach) return;

        if(attach){
            value = last < 1f ? Math.min(last + delta / flight(a, i, x, y), 1f) : Math.min(last + delta / (coolTime * a.cooling), 2f);
        }else{
            value = last > 1f ? Math.max(last - delta / heatTime, 1f) : Math.max(last - delta / flight(a, i, x, y), 0f);
        }
        a.state[i] = value;

        if(last < 1f && value >= 1f || last == 1f && value < 1f){
            land(a, i, x, y, impacts);
            a.state[i] = value;
        }else if(value > 0f && value < 1f){
            trail(a, i, x, y, impacts);
        }
    }

    /** Sets {@link #vec} to the position of a flying part. */
    private static void position(Assembly a, int i, float value, float x, float y){
        float px = x + a.shape.x[i], py = y + a.shape.y[i], f = Interp.smooth.apply(value);
        float dx = px - a.originX, dy = py - a.originY;
        //parts fan out on their way instead of following each other
        float bend = Mathf.sin(f * Mathf.pi) * a.shape.bend[i] * 0.22f;
        vec.set(a.originX + dx * f - dy * bend, a.originY + dy * f + dx * bend);
    }

    /** @param over if true, the real block is already below, so parts in their place only have to be drawn while they are hot */
    private static void drawParts(Assembly a, float x, float y, float rotation, float layer, boolean over){
        TextureRegion[] icons = a.block.getGeneratedIcons();
        Shape shape = a.shape;
        TextureRegion glow = atlas.find("circle-shadow");

        if(!over && a.cold()){
            Draw.z(layer);
            Draw.color();
            for(int i = 0; i < icons.length; i++){
                if(icons[i].found()) Draw.rect(icons[i], x, y, rotation(a.block, i, rotation));
            }
            return;
        }

        //icons overlap each other, so each one has to be finished before the next one
        for(int icon = 0; icon < icons.length; icon++){
            if(!icons[icon].found()) continue;
            float angle = rotation(a.block, icon, rotation);

            for(int i = 0; i < a.state.length; i++){
                float value = a.state[i];

                if(value >= 1f){
                    float heat = 2f - value;
                    if(over && heat <= 0f) continue;
                    Draw.z(layer);
                    Draw.color(1f, 1f, 1f, over ? Math.min(heat * 4f, 1f) : 1f);
                    heat(heat, a.removing);
                    //a short bounce after the impact
                    float bounce = Mathf.clamp(1f - (value - 1f) * coolTime * a.cooling / 9f);
                    part(shape, i, icons[icon], angle, x + shape.x[i], y + shape.y[i], 1f + 0.10f * bounce * bounce, 0f);
                    continue;
                }

                if(over){
                    //the place of this part is still empty
                    Draw.z(layer - 0.01f);
                    Draw.color();
                    Draw.mixcol(tmp.set(Pal.accent).mul(0.42f), 0.75f);
                    part(shape, i, icons[icon], angle, x + shape.x[i], y + shape.y[i], 1f, 0f);
                }
                if(value <= 0f) continue;

                position(a, i, value, x, y);
                float away = 1f - Interp.smooth.apply(value), height = Mathf.sin(value * Mathf.pi) * 5f, scale = 1f - 0.55f * away * away;
                float spin = shape.bend[i] * 200f * away, alpha = Math.min(value * 7f, 1f);

                vec.y += height;
                if(icon == 0){
                    Draw.z(flyLayer - 0.02f);
                    Draw.color(1f, 1f, 1f, 0.28f * alpha * Sun.alpha(height));
                    Draw.mixcol(Color.black, 1f);
                    part(shape, i, icons[icon], angle, vec.x + Sun.x(height), vec.y + Sun.y(height), scale, spin);
                    Draw.mixcol();

                    float size = shape.radius[i] * 4.2f * scale;
                    Draw.z(flyLayer - 0.01f);
                    Draw.blend(EnhancedRenderer.glowBlend);
                    Draw.color(a.removing ? red : yellow, (a.instant ? 0.10f : 0.30f) * alpha);
                    Draw.rect(glow, vec.x, vec.y, size, size);
                    Draw.blend();
                }

                Draw.z(flyLayer);
                Draw.color(1f, 1f, 1f, alpha);
                heat(1f, a.removing);
                part(shape, i, icons[icon], angle, vec.x, vec.y, scale, spin);
            }
            Draw.mixcol();
        }

        //seams stay hot a bit longer than the parts
        Draw.z(layer + 0.02f);
        for(int i = 0; i < a.state.length; i++){
            float value = a.state[i];
            if(value < 1f || value >= 2f) continue;
            float heat = Mathf.pow(2f - value, 0.7f);
            Lines.stroke(0.25f + 0.4f * heat, tmp.set(a.removing ? emberRed : ember).lerp(a.removing ? red : yellow, heat).lerp(a.removing ? whiteRed : white, heat * heat * 0.6f));
            Draw.alpha(heat * 0.85f);
            float[] points = shape.points[i];
            for(int p = 0; p < points.length; p += 2){
                int n = (p + 2) % points.length;
                Lines.line(x + shape.x[i] + points[p], y + shape.y[i] + points[p + 1], x + shape.x[i] + points[n], y + shape.y[i] + points[n + 1], false);
            }
        }
        Draw.reset();
    }

    /** Color of hot metal: almost white, then yellow, then a dull orange that fades into the real color. Red if the block is taken apart. */
    private static void heat(float heat, boolean removing){
        if(heat <= 0f){
            Draw.mixcol();
        }else if(heat > 0.6f){
            Draw.mixcol(tmp.set(removing ? red : yellow).lerp(removing ? whiteRed : white, (heat - 0.6f) / 0.4f * 0.45f), Mathf.lerp(0.62f, 0.70f, (heat - 0.6f) / 0.4f));
        }else{
            Draw.mixcol(tmp.set(removing ? emberRed : ember).lerp(removing ? red : yellow, heat / 0.6f), heat / 0.6f * 0.62f);
        }
    }

    /** Draws a part of an icon. The rotation of the icon does not change the shape of the part. */
    private static void part(Shape shape, int index, TextureRegion region, float rotation, float x, float y, float scale, float spin){
        float[] points = shape.points[index];
        float color = Draw.getColorPacked(), mix = Draw.getMixColorPacked();
        float w = region.width * region.scl() / 2f, h = region.height * region.scl() / 2f;
        float cos = Mathf.cosDeg(rotation), sin = Mathf.sinDeg(rotation), scos = Mathf.cosDeg(spin) * scale, ssin = Mathf.sinDeg(spin) * scale;
        int count = points.length / 2;

        //two triangles of the polygon form one quad
        for(int i = 1; i < count - 1; i += 2){
            for(int v = 0; v < 4; v++){
                int p = (v == 0 ? 0 : Math.min(i + v - 1, count - 1)) * 2;
                //to the space of the icon, which can be smaller than the block
                float bx = shape.x[index] + points[p], by = shape.y[index] + points[p + 1];
                float ix = Mathf.clamp(bx * cos + by * sin, -w, w), iy = Mathf.clamp(by * cos - bx * sin, -h, h);
                float ox = ix * cos - iy * sin - shape.x[index], oy = ix * sin + iy * cos - shape.y[index];

                quad[v * 6] = x + ox * scos - oy * ssin;
                quad[v * 6 + 1] = y + ox * ssin + oy * scos;
                quad[v * 6 + 2] = color;
                quad[v * 6 + 3] = Mathf.lerp(region.u, region.u2, (ix / w + 1f) / 2f);
                quad[v * 6 + 4] = Mathf.lerp(region.v2, region.v, (iy / h + 1f) / 2f);
                quad[v * 6 + 5] = mix;
            }
            Draw.vert(region.texture, quad, 0, quad.length);
        }
    }

    /** Draws corners around a block, and a line between them that shows the progress. */
    private static void frame(float x, float y, float half, float progress, int seed){
        //small blocks are often built in rows, so their corners have to stay inside
        boolean small = half <= tilesize / 2f;
        float r = half + (small ? -0.6f : 0.5f) + Mathf.absin(Time.time + seed % 60, 7f, small ? 0.25f : 0.5f), len = small ? 1.7f : 1.5f + half * 0.28f, stroke = small ? 0.5f : 0.65f + half * 0.035f;

        Draw.z(Layer.blockBuilding + 0.9f);
        if(!small){
            Lines.stroke(stroke * 2.2f, Pal.gray);
            Draw.alpha(0.45f);
            corners(x, y, r, len);
        }
        Lines.stroke(stroke, tint);
        corners(x, y, r, len);

        Lines.stroke(stroke * 0.7f);
        Draw.color(tmp.set(tint).lerp(white, 0.35f), 0.9f);
        float left = Mathf.clamp(progress) * 4f, side = small ? half - 0.6f : half + 0.1f;
        for(int i = 0; i < 4 && left > 0f; i++, left -= 1f){
            //clockwise, starting at the top left corner
            float x1 = i == 0 || i == 3 ? -side : side, y1 = i < 2 ? side : -side, x2 = i < 2 ? side : -side, y2 = i == 0 || i == 3 ? side : -side, f = Math.min(left, 1f);
            Lines.line(x + x1, y + y1, x + Mathf.lerp(x1, x2, f), y + Mathf.lerp(y1, y2, f), false);
        }
    }

    private static void corners(float x, float y, float r, float len){
        for(int i = 0; i < 4; i++){
            int sx = i % 2 * 2 - 1, sy = i / 2 * 2 - 1;
            Lines.line(x + r * sx, y + r * sy, x + (r - len) * sx, y + r * sy);
            Lines.line(x + r * sx, y + r * sy, x + r * sx, y + (r - len) * sy);
        }
    }

    private static float rotation(Block block, int icon, float rotation){
        boolean all = block.regionRotated1 == -1 && block.regionRotated2 == -1;
        return block.rotate && (all || block.regionRotated1 == icon || block.regionRotated2 == icon) ? rotation + block.visualRotationOffset : 0f;
    }

    //endregion
    //region finished blocks

    /**
     * Called when a block is complete. Parts that have not arrived yet still do so.
     * @param assembly state of the construction site, or null if it was never visible
     * @return whether this replaces the regular effect.
     */
    public static boolean placed(Tile tile, Block block, @Nullable Unit builder, @Nullable Assembly assembly){
        if(headless || !renderer.enhanced.active() || block.placeEffect != Fx.placeBlock || tile.build == null) return false;
        return renderer.enhanced.builds.finish(tile, block, tile.build.rotdeg(), builder, assembly, false);
    }

    /** Called right before a block that was taken apart is removed.
     * @return whether this replaces the regular effect. */
    public static boolean broken(Tile tile, Block block, @Nullable Unit builder){
        if(headless || !renderer.enhanced.active() || block.breakEffect != Fx.breakBlock) return false;
        return renderer.enhanced.builds.finish(tile, block, tile.build == null ? 0f : tile.build.rotdeg(), builder, tile.build instanceof ConstructBuild c ? c.assembly : null, true);
    }

    /** @return false if the regular effect has to be used */
    private boolean finish(Tile tile, Block block, float rotation, @Nullable Unit builder, @Nullable Assembly assembly, boolean breaking){
        float x = tile.drawx(), y = tile.drawy();
        boolean instant = assembly == null || assembly.block != block;
        var a = instant ? assembly(block, builder, tile.team(), breaking ? 1f : 0f, breaking, true) : assembly;
        if(a.quick) return false;

        var impacts = ImpactRenderer.at(x, y, block.size * tilesize);
        if(impacts == null || finishes.size >= maxFinishes) return true;

        a.setBuilder(builder, x, y);
        a.removing = breaking;
        if(!instant){
            a.progress = breaking ? 0f : 1f;
            for(int i = 0; i < a.state.length; i++){
                if(breaking){
                    a.state[i] = Math.min(a.state[i], 1f);
                }else if(a.state[i] < 1f && a.state[i] > 0.5f){
                    //the last step of the progress was never drawn
                    land(a, i, x, y, impacts);
                }
            }
        }

        var f = new Finish();
        f.tile = tile;
        f.x = x;
        f.y = y;
        f.rotation = rotation;
        f.breaking = breaking;
        f.assembly = a;
        finishes.add(f);
        return true;
    }

    /** Has to be called once in every frame. */
    void draw(){
        Draw.drawRange(Layer.blockBuilding - 0.5f, 0.02f, () -> Draw.shader(hologram, true), Draw::shader);

        float delta = state.isPaused() ? 0f : Time.delta;
        for(int i = finishes.size - 1; i >= 0; i--){
            if(!update(finishes.items[i], delta)) finishes.remove(i);
        }

        for(int i = 0; i < finishes.size; i++){
            var f = finishes.items[i];
            var a = f.assembly;
            float half = a.block.size * tilesize / 2f;

            tint.set(f.breaking ? Pal.remove : Pal.accent);
            drawParts(a, f.x, f.y, f.rotation, f.breaking ? Layer.blockBuilding + 0.5f : Layer.turret + 1f, !f.breaking);

            float fin = Mathf.clamp(f.ring / ringTime), fout = 1f - fin;
            if(f.breaking){
                Draw.z(Layer.blockBuilding + 0.9f);
                Lines.stroke(fout * (0.6f + half * 0.04f), Pal.remove);
                Draw.alpha(fout);
                corners(f.x, f.y, half * (1f - 0.25f * Interp.pow2In.apply(fin)), 1.5f + half * 0.28f);
            }else if(f.ring > 0f && fout > 0f){
                Draw.z(Layer.turret + 1.1f);
                Lines.stroke(fout * (0.7f + half * 0.03f), Pal.accent);
                Draw.alpha(fout * 0.8f);
                Lines.square(f.x, f.y, half + Interp.pow3Out.apply(fin) * (2f + half * 0.2f));
            }
        }
        Draw.reset();
    }

    /** @return false if the animation is over */
    private boolean update(Finish f, float delta){
        var a = f.assembly;
        if(!f.breaking && (f.tile.build == null || f.tile.build.block != a.block)) return false;
        if(delta <= 0f) return true;

        f.time += delta;
        a.setBuilder(a.builder, f.x, f.y);
        var impacts = ImpactRenderer.at(f.x, f.y, a.block.size * tilesize);

        boolean moved = true;
        for(int i = 0; i < a.state.length; i++){
            //parts that did not get their turn yet leave one after another
            float delay = f.breaking ? (a.progress - a.shape.order[i]) * 30f : (a.shape.order[i] - a.progress) * 42f;
            boolean waiting = f.breaking ? a.state[i] >= 2f : a.state[i] <= 0f;
            if(!waiting || f.time >= delay) advance(a, i, !f.breaking, delta, f.x, f.y, impacts);
            if(f.breaking ? a.state[i] > 1f : a.state[i] < 1f) moved = false;
        }

        if(moved){
            if(f.ring == 0f && impacts != null){
                float size = a.block.size * tilesize;
                if(f.breaking) impacts.dismantled(f.x, f.y, size, a.block.mapColor);
                else impacts.built(f.x, f.y, size);
            }
            f.ring += delta;
        }
        return f.ring < ringTime || (f.breaking ? !a.gone() : !a.cold());
    }

    //endregion
    //region shapes

    private Assembly assembly(Block block, @Nullable Unit builder, Team team, float progress, boolean removing, boolean instant){
        float time = block.buildTime * state.rules.buildCostMultiplier / Math.max((builder == null ? 1f : builder.type.buildSpeed) * state.rules.buildSpeed(team), 0.001f);

        var result = new Assembly(block, shape(block), progress, Math.max(time, 1f), removing);
        result.quick = block.size <= 2 && (time < quickTime || instant && (block.size == 1 || block.group == BlockGroup.walls));
        result.instant = instant;
        //if all parts arrive at once, they would be too bright for too long
        if(instant) result.cooling = 0.6f;
        return result;
    }

    private Shape shape(Block block){
        Shape shape = shapes.get(block);
        if(shape == null) shapes.put(block, shape = new Shape(block));
        return shape;
    }

    /** The parts of a block, which are the cells of a mirrored voronoi diagram. All blocks of the same type are cut in the same way. */
    private static class Shape{
        private static final int[] amounts = {1, 2, 4, 6, 8, 9, 10};

        /** Centers of parts, relative to the block. */
        final float[] x, y;
        /** Corners of parts, relative to their centers. */
        final float[][] points;
        final float[] radius;
        /** Order in which parts are attached, from 0 to 1 with even steps. This is also the progress at which they are taken. */
        final float[] order;
        /** Random value from -1 to 1. */
        final float[] bend;

        Shape(Block block){
            var rand = new Rand(block.id * 7919L + 13);
            float half = block.size * tilesize / 2f, outer = half;
            for(var icon : block.getGeneratedIcons()){
                if(icon.found()) outer = Math.max(outer, Math.max(icon.width, icon.height) * icon.scl() / 2f);
            }

            int amount = amounts[Math.min(block.size, amounts.length) - 1];
            var quarter = new Seq<Vec2>();
            var sites = new Seq<Vec2>();
            sites.add(new Vec2());
            for(int i = 0; i < amount; i++){
                //take the candidate that is the furthest from all others
                Vec2 best = null;
                float bestDst = -1f;
                for(int c = 0; c < 14; c++){
                    var point = new Vec2(rand.random(0.12f, 0.92f) * half, rand.random(0.12f, 0.92f) * half);
                    //some parts are cut in half by the mirror axis, these become a single one
                    if(amount > 1 && rand.chance(0.3)){
                        if(rand.chance(0.5)) point.x = 0f;
                        else point.y = 0f;
                    }
                    float dst = point.len() * 0.9f;
                    for(var other : quarter) dst = Math.min(dst, other.dst(point));
                    if(dst > bestDst){
                        bestDst = dst;
                        best = point;
                    }
                }
                quarter.add(best);
                for(int m = 0; m < 4; m++){
                    if(best.x == 0f && m % 2 == 1 || best.y == 0f && m >= 2) continue;
                    sites.add(new Vec2(m % 2 == 1 ? -best.x : best.x, m >= 2 ? -best.y : best.y));
                }
            }

            int n = sites.size;
            x = new float[n];
            y = new float[n];
            points = new float[n][];
            radius = new float[n];
            order = new float[n];
            bend = new float[n];

            var priority = new float[n];
            for(int i = 0; i < n; i++){
                var cell = cell(sites, i, outer);
                float cx = 0f, cy = 0f;
                for(int p = 0; p < cell.size; p += 2){
                    cx += cell.items[p] / (cell.size / 2f);
                    cy += cell.items[p + 1] / (cell.size / 2f);
                }
                x[i] = cx;
                y[i] = cy;
                points[i] = cell.toArray();
                for(int p = 0; p < cell.size; p += 2){
                    points[i][p] -= cx;
                    points[i][p + 1] -= cy;
                    radius[i] += Mathf.len(points[i][p], points[i][p + 1]) / (cell.size / 2f);
                }
                bend[i] = rand.range(1f);
                priority[i] = Mathf.len(cx, cy) / half + rand.random(0.45f);
            }

            for(int i = 0; i < n; i++){
                int rank = 0;
                for(int j = 0; j < n; j++){
                    if(priority[j] < priority[i] || priority[j] == priority[i] && j < i) rank++;
                }
                order[i] = (float)rank / n;
            }
        }

        /** @return corners of the area that is closer to a site than to any other. */
        private static FloatSeq cell(Seq<Vec2> sites, int index, float half){
            var result = FloatSeq.with(-half, -half, half, -half, half, half, -half, half);
            var site = sites.get(index);
            for(int i = 0; i < sites.size; i++){
                if(i == index) continue;
                var other = sites.get(i);
                float nx = other.x - site.x, ny = other.y - site.y, limit = nx * (other.x + site.x) / 2f + ny * (other.y + site.y) / 2f;

                var next = new FloatSeq();
                for(int p = 0; p < result.size; p += 2){
                    int q = (p + 2) % result.size;
                    float x1 = result.items[p], y1 = result.items[p + 1], x2 = result.items[q], y2 = result.items[q + 1];
                    float d1 = nx * x1 + ny * y1 - limit, d2 = nx * x2 + ny * y2 - limit;
                    if(d1 <= 0f) next.add(x1, y1);
                    if(d1 < 0f && d2 > 0f || d1 > 0f && d2 < 0f){
                        float f = d1 / (d1 - d2);
                        next.add(x1 + (x2 - x1) * f, y1 + (y2 - y1) * f);
                    }
                }
                result = next;
            }
            return result;
        }
    }

    //endregion

    /** Where the parts of one block currently are. */
    public static class Assembly{
        final Block block;
        final Shape shape;
        /** See {@link BuildRenderer#advance}. */
        final float[] state;
        /** Progress at which each part has to land. */
        final float[] land;
        /** Progress of the last frame, and its average change per tick. */
        float progress, rate;
        float originX, originY, idle, lastDrawn;
        /** If quick, the regular animation is used. */
        boolean hasOrigin, instant, quick, removing;
        /** Multiplier of the time that parts need to cool down. */
        float cooling = 1f;
        @Nullable Unit builder;

        /** @param time expected time to build the entire block */
        Assembly(Block block, Shape shape, float progress, float time, boolean removing){
            this.block = block;
            this.shape = shape;
            this.progress = progress;
            this.removing = removing;
            rate = 1f / time;
            lastDrawn = Time.time;

            int n = shape.x.length;
            state = new float[n];
            land = new float[n];
            //the first part needs enough time to get there
            float first = Mathf.clamp(26f / time, 1f / n, 0.5f);
            for(int i = 0; i < n; i++){
                land[i] = n == 1 ? 1f : shape.order[i] >= (n - 1.5f) / n ? 1f : first + (1f - first) * shape.order[i] * n / (n - 1f);
                state[i] = (removing ? progress > shape.order[i] : progress >= land[i]) ? 2f : 0f;
            }
        }

        void setBuilder(@Nullable Unit unit, float x, float y){
            builder = unit;
            if(unit != null && unit.isAdded()){
                originX = unit.x + Angles.trnsx(unit.rotation, unit.type.buildBeamOffset);
                originY = unit.y + Angles.trnsy(unit.rotation, unit.type.buildBeamOffset);
                hasOrigin = true;
            }else if(!hasOrigin){
                //nobody is there, so parts come from above
                originX = x;
                originY = y + block.size * tilesize / 2f + 26f;
            }
        }

        boolean landed(){
            for(float f : state) if(f < 1f) return false;
            return true;
        }

        boolean cold(){
            for(float f : state) if(f < 2f) return false;
            return true;
        }

        boolean gone(){
            for(float f : state) if(f > 0f) return false;
            return true;
        }
    }

    private static class Finish{
        Tile tile;
        Assembly assembly;
        float x, y, rotation, time, ring;
        boolean breaking;
    }

    private static class HologramShader extends Shaders.LoadShader{
        HologramShader(){
            super("enhanced/hologram", "default");
        }

        @Override
        public void apply(){
            setUniformf("u_campos", camera.position.x - camera.width / 2f, camera.position.y - camera.height / 2f);
            setUniformf("u_resolution", camera.width, camera.height);
            setUniformf("u_viewport", renderer.enhanced.width(), renderer.enhanced.height());
            setUniformf("u_time", Time.time);
        }
    }
}

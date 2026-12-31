package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.environment.*;

import static mindustry.Vars.*;

/**
 * Makes the surroundings react to units that move past them: plants bend away, water gets waves and splashes, and dust rises from loose ground.
 * <br>
 * This is only visual and only exists on this client.
 */
public class Flyby{
    /** Has to be the same as in terrain.vert. */
    public static final int maxPushes = 32;

    private static final int maxTracks = 60, maxParticles = 420, maxPoints = 48;
    /** How long plants swing after something moved past them, in ticks. */
    private static final float swing = 75f;
    private static final float margin = 70f;
    /** Values for each place in a wake: position, angle, age, size, strength. */
    private static final int wakeSize = 6;
    private static final float wakeLife = 62f;

    /** The last known state of a unit. */
    static class Track{
        float x, y, speed, moved, idle, point;
        boolean seen;
        /** Places on the water behind the unit, from old to new; see {@link #wake}. */
        final FloatSeq wake = new FloatSeq();
        final Color color = new Color();
    }

    /** A place that something has moved past. */
    static class Point{
        float x, y, radius, strength, time = swing;
    }

    enum Kind{
        ring, drop, puff, flake
    }

    static class Particle{
        Kind kind = Kind.ring;
        float x, y, z, vx, vy, vz, rotation, size, time, life, alpha;
        final Color color = new Color();
    }

    private final IntMap<Track> tracks = new IntMap<>();
    private final Particle[] particles = new Particle[maxParticles];
    private final Point[] points = new Point[maxPoints];
    private final float[] pushes = new float[maxPushes * 4];
    private final Rand rand = new Rand();
    private final Rect view = new Rect();
    private final Color color = new Color();
    private final Vec2 result = new Vec2();
    private int pushCount, nextParticle, nextPoint;
    private boolean any;

    /** How much dust the ground has, from 0 to 1. */
    private ObjectFloatMap<Block> dust;

    public Flyby(){
        for(int i = 0; i < maxParticles; i++) particles[i] = new Particle();
        for(int i = 0; i < maxPoints; i++) points[i] = new Point();
        Events.on(WorldLoadEvent.class, e -> reset());
        Events.on(ResetEvent.class, e -> reset());
    }

    private void reset(){
        tracks.clear();
        for(Particle p : particles) p.time = p.life = 0f;
        for(Point p : points) p.time = swing;
        pushCount = 0;
        any = false;
    }

    private void load(){
        dust = new ObjectFloatMap<>();
        for(Block b : new Block[]{Blocks.sand, Blocks.darksand, Blocks.snow}) dust.put(b, 1f);
        for(Block b : new Block[]{Blocks.salt, Blocks.iceSnow, Blocks.regolith}) dust.put(b, 0.75f);
        for(Block b : new Block[]{Blocks.dirt, Blocks.charr}) dust.put(b, 0.5f);
    }

    /** Positions, sizes and strengths of everything that pushes plants away at the moment. */
    float[] pushes(){
        return pushes;
    }

    int pushCount(){
        return state.isGame() ? pushCount : 0;
    }

    /** @return how far a plant at a position gets pushed away, with a length from 0 to about 1. The result is reused. Same as in terrain.vert. */
    public Vec2 push(float x, float y){
        result.setZero();
        for(int i = 0, count = pushCount(); i < count; i++){
            float dx = x - pushes[i * 4], dy = y - pushes[i * 4 + 1], radius = pushes[i * 4 + 2], len = Mathf.len(dx, dy);
            if(len >= radius) continue;
            float near = 1f - len / radius, amount = near * near * (3f - 2f * near) * pushes[i * 4 + 3] / Math.max(len, 3f);
            result.add(dx * amount, dy * amount);
        }
        return result.limit(1.2f).scl(1f + Mathf.sin(Time.time + x * 0.7f + y * 0.4f, 1.6f, 0.22f));
    }

    public void draw(){
        if(!Core.settings.getBool("flyby", true) || state.isEditor()){
            if(any) reset();
            return;
        }
        if(dust == null) load();

        Core.camera.bounds(view).grow(margin * 2f);
        //too small to be visible otherwise
        float visible = Mathf.clamp((renderer.getDisplayScale() - 0.8f) / 0.5f);

        if(!state.isPaused()) update(visible > 0f);
        if(visible <= 0f) return;

        for(var track : tracks.values()) wake(track, visible);
        for(Particle p : particles){
            if(p.time < p.life && view.contains(p.x, p.y)) draw(p, visible);
        }
        Draw.reset();
    }

    private void update(boolean visible){
        float delta = Math.min(Time.delta, 4f);
        any = true;
        pushCount = 0;

        for(var track : tracks.values()) track.seen = false;
        if(visible){
            for(Unit unit : Groups.unit.intersect(view.x, view.y, view.width, view.height)) update(unit, delta);
        }
        for(var it = tracks.values().iterator(); it.hasNext(); ){
            Track t = it.next();
            age(t, delta);
            if(!t.seen && t.wake.isEmpty()) it.remove();
        }

        //plants swing back after a unit is gone
        for(int i = 0; i < maxPoints; i++){
            Point p = points[Mathf.mod(nextPoint - 1 - i, maxPoints)];
            if(p.time >= swing) continue;
            p.time += delta;
            float strength = p.strength * (float)Math.exp(-p.time / 20f) * Mathf.cos(p.time, 6.2f, 1f) * Mathf.clamp((swing - p.time) / 15f);
            push(p.x, p.y, p.radius, strength);
        }

        for(Particle p : particles){
            if(p.time < p.life) update(p, delta);
        }
    }

    private void push(float x, float y, float radius, float strength){
        if(pushCount >= maxPushes || Math.abs(strength) < 0.015f) return;
        int i = pushCount++ * 4;
        pushes[i] = x;
        pushes[i + 1] = y;
        pushes[i + 2] = radius;
        pushes[i + 3] = strength;
    }

    private void update(Unit unit, float delta){
        //nothing may give away units that are not visible
        if(unit.dead || unit.inFogTo(player.team())) return;

        Track t = tracks.get(unit.id);
        if(t == null){
            if(tracks.size >= maxTracks) return;
            tracks.put(unit.id, t = new Track());
            t.x = unit.x;
            t.y = unit.y;
        }
        t.seen = true;

        float dx = unit.x - t.x, dy = unit.y - t.y, len = Mathf.len(dx, dy);
        t.x = unit.x;
        t.y = unit.y;
        //teleported
        if(len > 60f) return;

        t.speed = Mathf.lerpDelta(t.speed, len / delta, 0.25f);

        boolean flying = unit.isFlying() || unit.type.hovering;
        float size = Mathf.clamp(unit.hitSize / 12f, 0.5f, 3.2f), power = Mathf.clamp(t.speed / 1.5f);
        float radius = flying ? 13f + unit.hitSize * 0.9f : 5f + unit.hitSize * 0.65f;
        float strength = flying ? 0.22f + power * 0.78f : Mathf.clamp(t.speed * 2.5f) * 0.8f;

        push(unit.x, unit.y, radius, strength);

        t.point += len;
        if(t.point > radius * 0.55f && strength > 0.1f){
            t.point = 0f;
            Point p = points[nextPoint];
            nextPoint = (nextPoint + 1) % maxPoints;
            p.x = unit.x;
            p.y = unit.y;
            p.radius = radius;
            p.strength = strength;
            p.time = 0f;
        }

        if(!flying) return;

        Tile tile = world.tileWorld(unit.x, unit.y);
        if(tile == null) return;

        //fast units leave a trail
        float step = 6f + size * 1.5f, angle = Mathf.angle(dx, dy);
        t.moved += len;
        for(int i = 0; t.moved >= step && i < 6; i++){
            t.moved -= step;
            float back = t.moved;
            trail(t, unit.x - Angles.trnsx(angle, back), unit.y - Angles.trnsy(angle, back), angle, size, power);
        }

        //others only move the air below them
        t.idle += delta * (1f - power);
        if(t.idle > 24f){
            t.idle = rand.random(8f);
            hover(unit.x, unit.y, unit.hitSize * 0.45f, size);
        }
    }

    private void trail(Track track, float x, float y, float angle, float size, float power){
        Tile tile = world.tileWorld(x, y);
        boolean water = water(tile);

        //a strength of 0 is a gap
        if(track.wake.size < 60 * wakeSize && (water || (track.wake.size > 0 && track.wake.peek() > 0f))){
            //begins softly
            float last = track.wake.size == 0 ? 0f : track.wake.peek();
            track.wake.add(x, y, angle, 0f);
            track.wake.add(size, water && power > 0.12f ? Math.min(power, last + 0.12f) : 0f);
        }
        if(tile == null || power < 0.12f) return;

        if(tile.block().isStatic()){
            if(tile.block() instanceof StaticWall wall && wall.crowns != null && rand.chance(0.35f * power * Math.min(size, 1.6f))) flake(x, y, angle, size, tile.block());
            return;
        }

        if(water){
            foam(track.color, tile.floor(), 0.6f);
            for(int s = -1; s <= 1; s += 2){
                if(splashes(tile) && rand.chance(0.55f * power * Math.min(size, 2f))){
                    float side = 1.5f + size * 1.8f;
                    drop(x + Angles.trnsx(angle + 90f * s, side), y + Angles.trnsy(angle + 90f * s, side), angle + s * rand.random(35f, 110f), size, power, tile.floor());
                }
            }
            if(rand.chance(0.18f)) ring(x + rand.range(size * 4f), y + rand.range(size * 4f), 6f + size * 4f, 0.45f * power, tile.floor());
        }else{
            float amount = dust(tile) * power;
            for(int s = -1; s <= 1; s += 2){
                for(int i = 0; i < 2; i++){
                    if(rand.chance(amount * 0.8f)) puff(x + rand.range(2f + size), y + rand.range(2f + size), angle + 180f - s * rand.random(30f, 85f), (0.1f + power * 0.3f) * (i + 0.5f), size, amount, tile.floor());
                }
            }
        }
    }

    private static void age(Track track, float delta){
        var wake = track.wake;
        int old = 0;
        for(int i = 0; i < wake.size; i += wakeSize){
            wake.items[i + 3] += delta;
            if(wake.items[i + 3] >= wakeLife) old = i + wakeSize;
        }
        if(old > 0) wake.removeRange(0, old - 1);
    }

    /** Draws two waves that move apart behind a unit, with calmer foam between them. */
    private void wake(Track track, float visible){
        float[] w = track.wake.items;
        if(track.wake.size < wakeSize * 2) return;

        Draw.z(Layer.floor + 0.6f);
        for(int i = 0; i + wakeSize < track.wake.size; i += wakeSize){
            int n = i + wakeSize;
            if(w[i + 5] <= 0f || w[n + 5] <= 0f) continue;

            //fade out where the water ends
            float b1 = i > 0 && w[i - 1] <= 0f ? 0f : strength(w, i) * visible, b2 = n + wakeSize < track.wake.size && w[n + wakeSize + 5] <= 0f ? 0f : strength(w, n) * visible;
            float in1 = side(w, i), in2 = side(w, n);
            for(int s = -1; s <= 1; s += 2){
                float x1 = Angles.trnsx(w[i + 2] + 90f * s, 1f), y1 = Angles.trnsy(w[i + 2] + 90f * s, 1f), x2 = Angles.trnsx(w[n + 2] + 90f * s, 1f), y2 = Angles.trnsy(w[n + 2] + 90f * s, 1f);
                float a1 = water(world.tileWorld(w[i] + x1 * in1, w[i + 1] + y1 * in1)) ? b1 : 0f, a2 = water(world.tileWorld(w[n] + x2 * in2, w[n + 1] + y2 * in2)) ? b2 : 0f;
                if(a1 + a2 <= 0f) continue;

                float c1 = color.set(track.color).a(a1 * 0.2f).toFloatBits(), c2 = color.a(a2 * 0.2f).toFloatBits();
                Fill.quad(w[i], w[i + 1], c1, w[n], w[n + 1], c2, w[n] + x2 * in2, w[n + 1] + y2 * in2, c2, w[i] + x1 * in1, w[i + 1] + y1 * in1, c1);
                band(w, i, n, x1, y1, x2, y2, in1, in2, 1f, a1 * 0.85f, a2 * 0.85f, track.color);
                band(w, i, n, x1, y1, x2, y2, in1 * 0.52f, in2 * 0.52f, 0.5f, a1 * 0.4f, a2 * 0.4f, track.color);
            }
        }
    }

    private void band(float[] w, int i, int n, float x1, float y1, float x2, float y2, float in1, float in2, float wide, float a1, float a2, Color base){
        float out1 = in1 + width(w, i) * wide, out2 = in2 + width(w, n) * wide;
        float c1 = color.set(base).a(a1).toFloatBits(), c2 = color.a(a2).toFloatBits();
        Fill.quad(w[i] + x1 * in1, w[i + 1] + y1 * in1, c1, w[n] + x2 * in2, w[n + 1] + y2 * in2, c2, w[n] + x2 * out2, w[n + 1] + y2 * out2, c2, w[i] + x1 * out1, w[i + 1] + y1 * out1, c1);
    }

    private static float strength(float[] w, int i){
        float fout = 1f - w[i + 3] / wakeLife;
        return Mathf.clamp(fout * 1.4f) * Mathf.clamp(w[i + 3] / 5f) * Mathf.clamp(w[i + 5] * 2f - 0.2f);
    }

    /** @return distance of a wave to the path of the unit. */
    private static float side(float[] w, int i){
        float age = w[i + 3];
        return 1.2f + w[i + 4] * 1.5f + Interp.pow2Out.apply(age / wakeLife) * (6f + w[i + 4] * 5f) * (0.6f + w[i + 5] * 0.4f) + Mathf.sin(w[i] * 0.35f + w[i + 1] * 0.27f, 1f, 0.7f) * Mathf.clamp(age / 15f);
    }

    private static float width(float[] w, int i){
        float fout = 1f - w[i + 3] / wakeLife;
        //uneven, so that it looks like water
        return (0.8f + w[i + 4] * 0.9f) * (0.2f + fout) * (0.8f + Mathf.sin(w[i] * 0.21f - w[i + 1] * 0.31f, 1f, 0.35f));
    }

    private void hover(float x, float y, float radius, float size){
        Tile tile = world.tileWorld(x, y);
        if(tile == null || tile.block().isStatic()) return;
        if(water(tile)){
            ring(x, y, 9f + size * 6f, 0.4f, tile.floor());
        }else{
            float amount = dust(tile), offset = rand.random(360f);
            if(amount <= 0f) return;
            for(int i = 0; i < 4; i++){
                float angle = offset + i * 90f + rand.range(20f);
                puff(x + Angles.trnsx(angle, radius), y + Angles.trnsy(angle, radius), angle, 0.22f, size * 0.7f, amount * 0.45f, tile.floor());
            }
        }
    }

    private static boolean water(Tile tile){
        return tile != null && tile.floor().isLiquid && tile.build == null && !tile.block().isStatic();
    }

    /** Thick liquids only have waves. */
    private static boolean splashes(Tile tile){
        return tile.floor().cacheLayer == CacheLayer.water || tile.floor().cacheLayer == CacheLayer.cryofluid;
    }

    private float dust(Tile tile){
        return tile.build != null ? 0f : dust.get(tile.floor(), 0f);
    }

    private void foam(Color out, Floor floor, float white){
        out.set(floor.mapColor).a(1f).lerp(Color.white, white);
    }

    private Color bright(Color base, float amount){
        return color.set(Math.min(base.r * amount, 1f), Math.min(base.g * amount, 1f), Math.min(base.b * amount, 1f), 1f);
    }

    private Particle add(Kind kind, float x, float y, float life){
        Particle p = particles[nextParticle];
        nextParticle = (nextParticle + 1) % maxParticles;
        p.kind = kind;
        p.x = x;
        p.y = y;
        p.z = p.vx = p.vy = p.vz = p.time = p.rotation = 0f;
        p.life = life;
        p.alpha = p.size = 1f;
        return p;
    }

    private void ring(float x, float y, float radius, float alpha, Floor floor){
        //rings must not reach onto land
        for(int i = 0; i < 8; i++){
            for(float r = 4f; r <= radius; r += 4f){
                if(!water(world.tileWorld(x + Angles.trnsx(i * 45f, r + 2f), y + Angles.trnsy(i * 45f, r + 2f)))) radius = r - 4f;
            }
        }
        if(radius < 3f) return;
        Particle p = add(Kind.ring, x, y, 34f + radius * 1.6f);
        p.size = radius;
        p.alpha = alpha;
        p.rotation = rand.random(360f);
        foam(p.color, floor, 0.55f);
    }

    private void drop(float x, float y, float angle, float size, float power, Floor floor){
        float speed = rand.random(0.25f, 0.75f) * (0.5f + power * 0.5f);
        Particle p = add(Kind.drop, x, y, 120f);
        p.vx = Angles.trnsx(angle, speed);
        p.vy = Angles.trnsy(angle, speed);
        p.vz = rand.random(0.5f, 1f) * (0.6f + power * 0.4f);
        p.size = rand.random(0.45f, 0.95f) * (0.75f + size * 0.25f);
        p.alpha = 0.9f;
        foam(p.color, floor, 0.75f);
    }

    private void puff(float x, float y, float angle, float speed, float size, float amount, Floor floor){
        Particle p = add(Kind.puff, x, y, rand.random(32f, 58f));
        speed *= rand.random(0.6f, 1.3f);
        p.vx = Angles.trnsx(angle, speed);
        p.vy = Angles.trnsy(angle, speed);
        p.size = rand.random(2f, 4.4f) * (0.65f + size * 0.35f) * (0.6f + amount * 0.4f);
        p.alpha = 0.75f;
        p.color.set(bright(floor.mapColor, 1.3f));
    }

    /** Something that falls from a tree. */
    private void flake(float x, float y, float angle, float size, Block tree){
        boolean snow = tree == Blocks.snowPine;
        for(int i = 0, amount = rand.random(1, 3); i < amount; i++){
            float dir = angle + rand.range(110f), speed = rand.random(0.15f, 0.55f);
            Particle p = add(snow && rand.chance(0.5f) ? Kind.puff : Kind.flake, x + rand.range(size * 5f), y + rand.range(size * 5f), rand.random(45f, 80f));
            p.vx = Angles.trnsx(dir, speed);
            p.vy = Angles.trnsy(dir, speed);
            p.rotation = rand.random(360f);
            p.size = p.kind == Kind.puff ? rand.random(1.8f, 3f) : rand.random(0.8f, 1.4f);
            p.alpha = p.kind == Kind.puff ? 0.45f : 0.9f;
            p.color.set(snow ? Color.white : color.set(tree.mapColor).a(1f).lerp(Color.white, rand.random(0.15f, 0.35f)));
        }
    }

    private void update(Particle p, float delta){
        p.time += delta;
        p.x += p.vx * delta;
        p.y += p.vy * delta;
        switch(p.kind){
            case drop -> {
                p.vz -= 0.05f * delta;
                p.z += p.vz * delta;
                if(p.z <= 0f){
                    p.life = 0f;
                    Tile tile = world.tileWorld(p.x, p.y);
                    if(water(tile) && rand.chance(0.6f)) ring(p.x, p.y, 4f, 0.45f, tile.floor());
                }
            }
            case puff, flake -> {
                float drag = Mathf.clamp(1f - 0.035f * delta);
                p.vx *= drag;
                p.vy *= drag;
                p.rotation += delta * 3f;
            }
            default -> {}
        }
    }

    private void draw(Particle p, float visible){
        float fin = p.time / p.life, fout = 1f - fin, alpha = p.alpha * visible;
        switch(p.kind){
            case ring -> {
                Draw.z(Layer.floor + 0.6f);
                Draw.color(p.color, alpha * fout);
                Lines.stroke(0.3f + 0.8f * fout);
                float r = p.size * (0.15f + 0.85f * Interp.pow2Out.apply(fin));
                //with a gap, like everything else that is drawn by hand
                Lines.arc(p.x, p.y, r, 0.62f, p.rotation, 24);
                Lines.arc(p.x, p.y, r, 0.2f, p.rotation + 250f, 10);
            }
            case drop -> {
                Draw.z(Layer.floor + 0.6f);
                Draw.color(0f, 0f, 0f, 0.2f * visible);
                Fill.circle(p.x + Sun.x(p.z), p.y + p.z * 0.6f + Sun.y(p.z), p.size * 0.8f);
                Draw.z(Layer.block - 0.5f);
                Draw.color(p.color, alpha);
                Fill.circle(p.x, p.y + p.z * 0.6f, p.size * (1f + p.z * 0.03f));
            }
            case puff -> {
                //every tone is on its own layer, so that puffs next to each other become a single cloud
                float r = p.size * Math.min(0.45f + 0.75f * Interp.pow2Out.apply(Mathf.clamp(fin * 2f)), fout * 2.6f), fade = alpha * Mathf.clamp(p.time / 4f);
                Draw.z(Layer.block - 0.06f);
                Draw.color(color.set(p.color).mul(0.78f), fade * 0.5f);
                Fill.circle(p.x + Sun.x(p.size * 0.45f), p.y + Sun.y(p.size * 0.45f), r);
                Draw.z(Layer.block - 0.05f);
                Draw.color(p.color, fade);
                Fill.circle(p.x, p.y, r);
                Draw.z(Layer.block - 0.04f);
                Draw.color(bright(p.color, 1.1f), fade);
                Fill.circle(p.x + r * 0.2f, p.y + r * 0.26f, r * 0.66f);
            }
            case flake -> {
                Draw.z(Layer.block - 0.04f);
                Draw.color(p.color, alpha * Mathf.clamp(fout * 3f));
                //a leaf that turns while it falls
                float len = p.size * 1.25f, wide = p.size * (0.4f + 0.25f * Mathf.sin(p.time, 6f, 1f));
                float ax = Angles.trnsx(p.rotation, len), ay = Angles.trnsy(p.rotation, len), bx = Angles.trnsx(p.rotation + 90f, wide), by = Angles.trnsy(p.rotation + 90f, wide);
                Fill.quad(p.x - ax, p.y - ay, p.x + bx, p.y + by, p.x + ax, p.y + ay, p.x - bx, p.y - by);
            }
        }
    }
}

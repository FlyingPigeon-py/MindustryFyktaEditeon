package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.Effect.*;
import mindustry.entities.bullet.*;
import mindustry.gen.*;

/** Draws projectiles as simple two-tone shapes: a colored silhouette with a bright core. */
public class ProjectileRenderer{
    private static final Color outer = new Color(), inner = new Color();
    private static final Rand rand = new Rand();
    private static @Nullable TextureRegion soft;

    /** What is left of a projectile that has just hit something. */
    public record Fade(Trail trail, ProjectileVisual kind, BulletType type, float time, int seed){}

    /** Size of a hit, and whether it is thrown forward by a moving projectile. */
    private record Burst(float size, boolean directed){}

    /** @return whether the bullet was drawn; everything with a sprite of its own is left to the caller. */
    public static boolean draw(Bullet b, BasicBulletType type, ProjectileVisual kind, float width, float height){
        if(!type.isVanilla() || type.spin != 0f || type.rotationOffset != 0f || type.speed <= 0f) return false;
        if((kind == ProjectileVisual.shell || kind == ProjectileVisual.flak || kind == ProjectileVisual.bomb) && !type.sprite.equals("shell")) return false;
        if(kind == ProjectileVisual.missile && !type.sprite.startsWith("missile")) return false;

        float z = Draw.z(), layer = type.layer, rot = b.rotation(), dx = Mathf.cosDeg(rot), dy = Mathf.sinDeg(rot);
        //shapes grow out of the muzzle instead of popping up behind it
        float grow = Mathf.clamp(b.time / 4f + 0.2f), speed = b.vel.len();
        outer.set(type.backColor);
        inner.set(type.frontColor).lerp(Color.white, 0.6f);

        switch(kind){
            case kinetic -> {
                float radius = Mathf.clamp(type.width * 0.15f, 0.9f, 1.9f), length = Mathf.clamp(speed * 2.8f, 9f, 22f) * grow;
                halo(b.x - dx * length * 0.2f, b.y - dy * length * 0.2f, length * 1.1f, radius * 6f, rot, 0.38f, layer);
                Draw.z(layer);
                Draw.color(outer);
                needle(b.x, b.y, dx, dy, length, radius);
                Draw.color(inner);
                needle(b.x, b.y, dx, dy, length * 0.6f, radius * 0.5f);
            }
            case charged -> {
                float radius = Mathf.clamp(type.width * 0.16f, 1.6f, 2.8f), length = Mathf.clamp(speed * 2.8f, 16f, 28f) * grow;
                halo(b.x - dx * length * 0.2f, b.y - dy * length * 0.2f, length * 1.3f, radius * 7f, rot, 0.45f, layer);
                Draw.z(layer);
                Draw.color(outer);
                needle(b.x, b.y, dx, dy, length, radius);
                //a pair of swept blades, trailing slightly behind the tip
                for(int side : Mathf.signs){
                    float x = b.x - dx * radius * 1.1f - dy * radius * 1.75f * side, y = b.y - dy * radius * 1.1f + dx * radius * 1.75f * side;
                    needle(x, y, dx, dy, length * 0.42f, radius * 0.38f);
                }
                bow(b.x - dx * radius * 0.5f, b.y - dy * radius * 0.5f, rot, radius * 3.1f, radius * 0.55f, speed);
                Draw.color(inner);
                needle(b.x, b.y, dx, dy, length * 0.62f, radius * 0.52f);
            }
            case fragment -> {
                float radius = Mathf.clamp(type.width * 0.17f, 0.8f, 1.6f) * (0.45f + 0.55f * b.fout());
                halo(b.x, b.y, radius * 6f, radius * 6f, 0f, 0.35f, layer);
                Draw.z(layer);
                Draw.color(outer, inner, 0.35f);
                needle(b.x, b.y, dx, dy, radius * 5f * grow, radius);
            }
            case shell -> {
                float radius = width * 0.29f, pulse = 1f + Mathf.absin(b.time + b.id % 17, 2f, 0.07f), length = radius * 4.2f * grow;
                halo(b.x, b.y, radius * 6.2f, radius * 6.2f, 0f, 0.36f, layer);
                Draw.z(layer);
                Draw.color(outer);
                bow(b.x - dx * radius * 0.35f, b.y - dy * radius * 0.35f, rot, radius * 1.85f, radius * 0.34f, speed);
                drop(b.x, b.y, dx, dy, radius * pulse, length);
                Draw.color(inner);
                drop(b.x + dx * radius * 0.12f, b.y + dy * radius * 0.12f, dx, dy, radius * 0.58f * pulse, length * 0.52f);
            }
            case flak -> {
                boolean primed = b.fdata < 0f;
                float radius = Mathf.clamp(width * 0.42f, 2.6f, 4.2f) * (primed ? 1.45f : 1f + Mathf.absin(b.time + b.id % 13, 1.7f, 0.14f));
                float turn = b.id * 37f % 90f + b.time * (primed ? 14f : 6f);
                halo(b.x, b.y, radius * 4f, radius * 4f, 0f, primed ? 0.7f : 0.32f, layer);
                Draw.z(layer);
                Draw.color(outer);
                star(b.x, b.y, radius * 1.35f, turn);
                Draw.color(inner);
                star(b.x, b.y, radius * 0.75f, turn);
            }
            case missile -> {
                float radius = Math.max(width * 0.34f, 2.1f), length = radius * 2.7f;
                float jet = radius * (2.5f + Mathf.absin(b.time + b.id % 31, 1.1f, 0.8f)) * grow;
                float bx = b.x - dx * length * 0.5f, by = b.y - dy * length * 0.5f;
                halo(bx - dx * jet * 0.3f, by - dy * jet * 0.3f, jet * 1.8f, radius * 3.6f, rot, 0.4f, layer);
                Draw.z(layer - 0.0005f);
                Draw.color(outer);
                drop(bx, by, dx, dy, radius * 0.42f, jet);
                Draw.color(inner);
                drop(bx, by, dx, dy, radius * 0.24f, jet * 0.6f);
                Draw.z(layer);
                Draw.color(outer);
                dart(b.x, b.y, dx, dy, length, radius);
                Draw.color(inner);
                dart(b.x + dx * length * 0.05f, b.y + dy * length * 0.05f, dx, dy, length * 0.58f, radius * 0.46f);
            }
            case bomb -> {
                float radius = type.width * 0.24f * (0.75f + 0.5f * b.fout());
                halo(b.x, b.y, radius * 5f, radius * 5f, 0f, 0.4f, layer);
                Draw.z(layer);
                Draw.color(outer);
                Fill.circle(b.x, b.y, radius);
                Draw.color(inner);
                Fill.circle(b.x, b.y, radius * 0.5f);
                Draw.color(outer, 0.8f * b.fin());
                Lines.stroke(0.7f);
                Lines.circle(b.x, b.y, radius * (1.2f + 2.4f * b.fout()));
            }
            default -> {
                return false;
            }
        }

        Draw.color();
        Draw.z(z);
        return true;
    }

    /** A sliver with a short sharp tip and a long tail; its widest part is right behind the tip. */
    private static void needle(float x, float y, float dx, float dy, float length, float radius){
        float tip = Math.min(radius * 2.2f, length * 0.35f), nx = -dy * radius, ny = dx * radius;
        float ex = x + dx * tip - dx * length, ey = y + dy * tip - dy * length;
        Fill.quad(x + dx * tip, y + dy * tip, x + nx, y + ny, ex, ey, x - nx, y - ny);
    }

    /** A round head that tapers into a tail. */
    private static void drop(float x, float y, float dx, float dy, float radius, float length){
        Fill.circle(x, y, radius);
        if(length <= radius) return;
        //the tail starts where its sides touch the circle
        float ratio = radius / length, back = radius * ratio, half = radius * Mathf.sqrt(1f - ratio * ratio);
        float cx = x - dx * back, cy = y - dy * back;
        Fill.tri(cx - dy * half, cy + dx * half, cx + dy * half, cy - dx * half, x - dx * length, y - dy * length);
    }

    /** An arrowhead with a notch in its back. */
    private static void dart(float x, float y, float dx, float dy, float length, float radius){
        float tx = x + dx * length * 0.6f, ty = y + dy * length * 0.6f, nx = x - dx * length * 0.16f, ny = y - dy * length * 0.16f;
        for(int side : Mathf.signs){
            Fill.tri(tx, ty, nx, ny, x - dx * length * 0.45f - dy * radius * side, y - dy * length * 0.45f + dx * radius * side);
        }
    }

    private static void star(float x, float y, float radius, float rotation){
        float dx = Mathf.cosDeg(rotation) * radius, dy = Mathf.sinDeg(rotation) * radius, w = 0.34f;
        Fill.quad(x + dx, y + dy, x - dy * w, y + dx * w, x - dx, y - dy, x + dy * w, y - dx * w);
        Fill.quad(x - dy, y + dx, x - dx * w, y - dy * w, x + dy, y - dx, x + dx * w, y + dy * w);
    }

    private static void halo(float x, float y, float width, float height, float rotation, float alpha, float layer){
        if(!Lod.l2) return;
        if(soft == null || soft.texture.isDisposed()) soft = Core.atlas.find("circle-shadow");
        Draw.z(layer - 0.001f);
        Draw.blend(EnhancedRenderer.glowBlend);
        Draw.color(outer, alpha);
        Draw.rect(soft, x, y, width, height, rotation);
        Draw.blend();
        Draw.color();
    }

    /** The wave pushed ahead of a projectile. Only fast ones have it. */
    private static void bow(float x, float y, float rotation, float radius, float thickness, float speed){
        float power = Mathf.clamp((speed - 6f) / 3f);
        if(power > 0.05f) crescent(x, y, rotation, radius, thickness * power, 35f + 27f * power);
    }

    /** A sickle that is thickest in the middle, facing the specified direction. */
    private static void crescent(float x, float y, float rotation, float radius, float thickness, float spread){
        int steps = Lod.l1 ? 10 : 6;
        float px = 0f, py = 0f, qx = 0f, qy = 0f;
        for(int i = 0; i <= steps; i++){
            float t = i / (float)steps * 2f - 1f, angle = rotation + t * spread, w = thickness * (1f - t * t);
            float cos = Mathf.cosDeg(angle), sin = Mathf.sinDeg(angle);
            float ax = x + cos * (radius + w * 0.5f), ay = y + sin * (radius + w * 0.5f), bx = x + cos * (radius - w * 0.5f), by = y + sin * (radius - w * 0.5f);
            if(i > 0) Fill.quad(px, py, ax, ay, bx, by, qx, qy);
            px = ax;
            py = ay;
            qx = bx;
            qy = by;
        }
    }

    /** @return how far something thrown at this angle from the course of a projectile gets. */
    private static float forward(float turn){
        float ahead = 0.5f + 0.5f * Mathf.cosDeg(turn);
        return 0.32f + 1.13f * ahead * ahead;
    }

    /** Pulls angles together around the course of a projectile. */
    private static float gather(float turn){
        return turn * (0.42f + 0.58f * Math.abs(turn) / 180f);
    }

    /** Uneven spikes around a point. The seed keeps the shape the same for as long as it is shown. */
    private static void spikes(float x, float y, float radius, float width, int count, float rotation, boolean directed, long seed){
        rand.setSeed(seed);
        for(int i = 0; i < count; i++){
            float turn = Mathf.mod((i + rand.range(0.28f)) * 360f / count + 180f, 360f) - 180f, length = radius * rand.random(0.5f, 1f);
            if(directed){
                length *= forward(turn);
                turn = gather(turn);
            }
            float angle = rotation + turn;
            float dx = Mathf.cosDeg(angle), dy = Mathf.sinDeg(angle), root = length * 0.2f;
            Fill.quad(x, y, x + dx * root - dy * width, y + dy * root + dx * width, x + dx * length, y + dy * length, x + dx * root + dy * width, y + dy * root - dx * width);
        }
    }

    /** Shows the flash of a shot. */
    public static void shot(BulletType type, ProjectileVisual kind, float x, float y, float rotation){
        if(!kind.streak() || kind == ProjectileVisual.bomb || kind == ProjectileVisual.fragment || type.speed <= 0f) return;
        float size = switch(kind){
            case kinetic -> 5.5f + kind.trailWidth(type) * 4f;
            case charged -> 17f;
            case shell -> 9f + kind.trailWidth(type) * 4.5f;
            default -> 8f + kind.trailWidth(type) * 2.5f;
        };
        Fx.projectileShot.at(x, y, rotation, color(type), size);
    }

    /** Shows the hit of a projectile. */
    public static void strike(Bullet b, ProjectileVisual kind, float x, float y, float radius){
        if(!kind.streak()) return;
        var type = b.type;
        if(radius > 0f && type.splashDamage > 0f && kind != ProjectileVisual.fragment){
            Fx.projectileBlast.at(x, y, b.rotation(), color(type), new Burst(Mathf.clamp(radius * 0.85f, 11f, 62f), directed(b)));
        }else{
            float size = kind == ProjectileVisual.fragment ? 5f : kind == ProjectileVisual.charged ? 17f : 6f + kind.trailWidth(type) * 6f;
            Fx.projectileHit.at(x, y, b.rotation(), color(type), new Burst(size, directed(b)));
        }
    }

    static boolean directed(Bullet b){
        return b.vel.len2() > 0.04f && !(b.type instanceof BombBulletType);
    }

    private static Color color(BulletType type){
        return type instanceof BasicBulletType basic ? basic.backColor : type.hitColor;
    }

    private static void colors(EffectContainer e){
        outer.set(e.color);
        inner.set(e.color).lerp(Color.white, 0.75f);
    }

    /** A flash made of a long blade along the barrel and a pair of short ones to the sides. */
    public static void drawShot(EffectContainer e){
        if(!(e.data instanceof Float size)) return;
        colors(e);
        float dx = Mathf.cosDeg(e.rotation), dy = Mathf.sinDeg(e.rotation), out = 0.55f + 0.45f * e.finpow(), thin = e.fout() * e.fout();
        float x = e.x + dx * size * 0.12f, y = e.y + dy * size * 0.12f, z = Draw.z();
        halo(x + dx * size * 0.3f, y + dy * size * 0.3f, size * 2.6f, size * 1.8f, e.rotation, 0.6f * e.fout(), z);
        Draw.z(z);
        for(int pass = 0; pass < 2; pass++){
            float scale = pass == 0 ? 1f : 0.58f;
            Draw.color(pass == 0 ? outer : inner);
            blade(x, y, e.rotation, size * 1.75f * out * scale, size * 0.24f * thin * scale);
            for(int side : Mathf.signs){
                blade(x, y, e.rotation + 48f * side, size * 0.95f * out * scale, size * 0.15f * thin * scale);
                blade(x, y, e.rotation + 104f * side, size * 0.55f * out * scale, size * 0.11f * thin * scale);
            }
        }
        Draw.color();
    }

    /** A blade that starts at a point, unlike a needle, which ends there. */
    private static void blade(float x, float y, float rotation, float length, float radius){
        float dx = Mathf.cosDeg(rotation), dy = Mathf.sinDeg(rotation), mx = x + dx * length * 0.24f, my = y + dy * length * 0.24f;
        Fill.quad(x, y, mx - dy * radius, my + dx * radius, x + dx * length, y + dy * length, mx + dy * radius, my - dx * radius);
    }

    /** A small star with a few slivers that fly on. */
    public static void drawHit(EffectContainer e){
        if(!(e.data instanceof Burst burst)) return;
        float size = burst.size;
        colors(e);
        float z = Draw.z(), fade = e.fout(), out = e.finpow();
        halo(e.x, e.y, size * 2.4f, size * 2.4f, 0f, 0.5f * fade, z);
        Draw.z(z);
        Draw.color(outer);
        spikes(e.x, e.y, size * (0.6f + 0.6f * out), size * 0.13f * fade, 5, e.rotation, burst.directed, e.id);
        slivers(e, size * 2f, size * 0.09f, 4, 34f, burst.directed);
        Draw.color(inner);
        spikes(e.x, e.y, size * (0.4f + 0.3f * out), size * 0.1f * fade * fade, 5, e.rotation, burst.directed, e.id);
        Draw.color();
    }

    /** A jagged star that collapses into sickles of a shockwave, with slivers flying past them. */
    public static void drawBlast(EffectContainer e){
        if(!(e.data instanceof Burst burst)) return;
        float size = burst.size;
        colors(e);
        float z = Draw.z(), out = e.fin(Interp.pow3Out), fade = e.fout();
        float star = Mathf.clamp(1f - e.fin() * 1.9f), turn = burst.directed ? e.rotation : e.id * 47f % 360f;
        int count = size > 26f ? 11 : 8;
        halo(e.x, e.y, size * 2.5f, size * 2.5f, 0f, 0.34f * fade * fade, z);
        Draw.z(z);

        Draw.color(outer);
        sickles(e, size, turn, burst.directed, out, 0.3f * fade * fade * fade, 1f);
        slivers(e, size * 1.55f, size * 0.06f, count + 3, 180f, burst.directed);
        if(star > 0f){
            spikes(e.x, e.y, size * (0.75f + 0.45f * out), size * 0.13f * star, count, turn, burst.directed, e.id);
            Fill.circle(e.x, e.y, size * 0.34f * star);
            Draw.color(inner);
            spikes(e.x, e.y, size * (0.45f + 0.3f * out), size * 0.1f * star, count, turn, burst.directed, e.id);
            Fill.circle(e.x, e.y, size * 0.25f * star);
        }
        Draw.color(inner);
        sickles(e, size, turn, burst.directed, out, 0.13f * fade * fade * fade, 0.72f);
        Draw.color();
    }

    /** Pieces of a shockwave. Each has its own reach and width, so that they never line up into a circle. */
    private static void sickles(EffectContainer e, float size, float turn, boolean directed, float out, float thickness, float scale){
        if(thickness < 0.02f) return;
        rand.setSeed(e.id * 17L + 3L);
        for(int i = 0; i < 4; i++){
            float angle = turn + i * 90f + rand.range(26f), reach = rand.random(0.62f, 1.1f), spread = rand.random(24f, 50f) * scale;
            if(directed){
                //one behind the other in front, like the bow wave of the blast
                float off = (i - 1.5f) * 30f + rand.range(12f);
                angle = turn + off;
                reach = rand.random(0.7f, 1.35f) * forward(off * 1.4f) * 0.95f;
                spread *= 0.5f;
            }
            crescent(e.x, e.y, angle, size * (0.3f + 0.8f * out * reach), size * thickness * rand.random(0.6f, 1.3f), spread);
        }
    }

    private static void slivers(EffectContainer e, float range, float radius, int count, float cone, boolean directed){
        rand.setSeed(e.id * 31L + 7L);
        for(int i = 0; i < count; i++){
            float turn = cone >= 180f ? Mathf.mod((i + rand.range(0.4f)) * 360f / count + 180f, 360f) - 180f : rand.range(cone), reach = range * rand.random(0.55f, 1f);
            if(directed && cone >= 180f){
                reach *= forward(turn) * 1.1f;
                turn = gather(turn);
            }
            float angle = e.rotation + turn, dx = Mathf.cosDeg(angle), dy = Mathf.sinDeg(angle), dst = reach * (0.2f + 0.8f * e.fin(Interp.pow3Out));
            needle(e.x + dx * dst, e.y + dy * dst, dx, dy, reach * 0.42f * e.fout(), radius * (0.4f + 0.6f * e.fout()));
        }
    }

    /** Ragged tongues that tear off the trail at random and stay where they were left. */
    private static void tongues(Trail trail, Color color, float alpha, float width, float time, int seed){
        int count = trail.size();
        if(count < 4) return;
        float[] items = trail.points.items;
        int newest = Mathf.round(time - trail.counter);
        for(int i = 1; i < count - 1; i++){
            //every tongue belongs to the moment it was left at, so it keeps its shape while the trail moves on
            int stamp = (newest - (count - 1 - i)) * 5 + seed * 7919;
            if(Mathf.randomSeed(stamp) > 0.5f) continue;
            float dx = items[i * 3 + 3] - items[i * 3 - 3], dy = items[i * 3 + 4] - items[i * 3 - 2], len = Mathf.len(dx, dy);
            if(len < 0.001f) continue;
            dx /= len;
            dy /= len;

            float age = (count - 1 - i + trail.counter) / count, left = Math.max(1f - age / Mathf.randomSeed(stamp + 1, 0.45f, 1f), 0f);
            if(left <= 0f) continue;
            float side = Mathf.randomSeed(stamp + 2, -1f, 1f), size = Mathf.randomSeed(stamp + 3, 0.5f, 1.25f);
            float offset = side * width * (0.55f + 2.1f * Mathf.sqrt(age)), turn = -side * Mathf.randomSeed(stamp + 4, 6f, 24f);
            float cos = Mathf.cosDeg(turn), sin = Mathf.sinDeg(turn), rx = dx * cos - dy * sin, ry = dx * sin + dy * cos;
            Draw.color(color, alpha * Mathf.clamp(left * 1.8f) * Mathf.clamp(age * count / 2f));
            needle(items[i * 3] - dy * offset, items[i * 3 + 1] + dx * offset, rx, ry, width * 7.5f * size * (0.35f + 0.65f * left), width * 0.62f * size * left);
        }
        Draw.color();
    }

    /** Draws the ribbon behind a projectile. */
    public static void trail(Trail trail, ProjectileVisual kind, BulletType type, float time, int seed, float alpha){
        float width = kind.trailWidth(type), z = Draw.z();
        Draw.z(type.layer - 0.002f);
        trail.drawPlume(kind.trailColor(type), 0.7f * alpha, width * (0.4f + 0.6f * alpha), 0f);
        if(Lod.l2 && (kind == ProjectileVisual.shell || kind == ProjectileVisual.missile || kind == ProjectileVisual.charged)){
            tongues(trail, Tmp.c3.set(kind.trailColor(type)).lerp(Color.white, 0.22f), 0.85f * alpha, width, time, seed);
        }
        Draw.z(z);
    }
}

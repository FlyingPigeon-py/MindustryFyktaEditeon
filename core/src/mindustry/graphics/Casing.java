package mindustry.graphics;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.Effect.*;
import mindustry.gen.*;
import mindustry.world.*;

import static mindustry.Vars.*;

public enum Casing{
    small(1f, 2f, 2f, 6f, 30f, 54f),
    medium(2f, 3f, 2f, 10f, 20f, 62f),
    large(2.5f, 4f, 4f, 9f, 0f, 70f),
    heavy(3f, 6f, 4f, 9f, 0f, 78f);

    private final Toss[] tosses = new Toss[128];
    private static final Color dark = Color.valueOf("593718"), brass = Color.valueOf("cf9044"), rim = Color.valueOf("edbc68"), shine = Color.valueOf("ffe6a1");
    private final float width, length, port, lifetime;

    Casing(float width, float length, float port, float distance, float backAngle, float lifetime){
        this.width = width;
        this.length = length;
        this.port = port;
        this.lifetime = lifetime;

        Rand rand = new Rand(ordinal() + 1L);
        for(int i = 0; i < tosses.length; i++){
            float direction = backAngle + rand.range(18f), travel = distance * rand.random(0.65f, 0.92f);
            tosses[i] = new Toss(Mathf.cosDeg(direction) * travel, Mathf.sinDeg(direction) * travel,
                rand.range(12f), rand.random(185f, 405f), rand.random(14f, 18f) + length * 1.25f);
        }
    }

    private record Toss(float x, float y, float angle, float spin, float duration){}

    public Effect effect(boolean both){
        return new Effect(lifetime, e -> {
            if(e.time <= 5f && (!Lod.l2 || Groups.effect.size() > 384)) e.lifetime = lifetime * 0.62f;
            int side = -Mathf.sign(e.rotation);
            float normal = Math.abs(e.rotation) + 90f;
            float nx = Mathf.cosDeg(normal), ny = Mathf.sinDeg(normal);
            eject(e, side, nx, ny);
            if(both) eject(e, -side, nx, ny);
        }).layer(Layer.bullet - 1f);
    }

    private void eject(EffectContainer e, int side, float nx, float ny){
        var toss = tosses[(e.id * 31 + (side > 0 ? 67 : 0)) & (tosses.length - 1)];
        float x = e.x + nx * side * port, y = e.y + ny * side * port;
        float dx = nx * toss.x * side - ny * toss.y, dy = ny * toss.x * side + nx * toss.y;
        float angle = Math.abs(e.rotation) + toss.angle, spin = side * toss.spin;
        float time = e.time, duration = toss.duration;
        boolean simple = !Lod.l1 || e.lifetime < lifetime;
        float alpha = e.fout(0.28f);

        for(int hop = 0; hop < 3; hop++){
            float t = Mathf.clamp(time / duration);
            x += dx * t;
            y += dy * t;
            angle += spin * t;

            if(time < duration){
                float height = (1f - t) * ((hop == 0 ? width : 0f) + 0.055f * duration * duration * t);
                float tilt = hop == 0 ? Mathf.sinDeg(360f * t) : Mathf.sinDeg(180f * t) * 0.45f;
                draw(x, y + height * 0.4f, angle, height, tilt, alpha, hop == 0 ? Layer.bullet - 1f : Layer.blockOver + 1f, simple);
                return;
            }

            time -= duration;
            Tile tile = world.tileWorld(x, y);
            if(tile != null && tile.floor().isLiquid && tile.build == null && !tile.block().isStatic()){
                sink(tile, x, y, angle, time, simple);
                return;
            }

            if(hop == 2){
                float slide = Interp.pow2Out.apply(Mathf.clamp(time / 6f));
                float layer = tile != null && tile.block() != Blocks.air ? Layer.blockOver + 1f : Layer.debris;
                draw(x + dx * slide, y + dy * slide, angle + spin * slide, 0f, 0f, alpha, layer, simple);
                return;
            }

            duration *= 0.42f;
            dx *= 0.23f;
            dy *= 0.23f;
            spin *= -0.28f;
        }
    }

    private void sink(Tile tile, float x, float y, float angle, float time, boolean simple){
        float t = time / 15f;
        if(t >= 1f) return;
        if(time < 6f) draw(x, y - t * width, angle, 0f, time / 6f, 1f - time / 6f, Layer.debris, simple);
        if(simple) return;
        Draw.z(Layer.debris + 0.01f);
        Draw.color(tile.floor().mapColor, Color.white, 0.6f);
        Draw.alpha(0.55f * (1f - t));
        Lines.stroke(0.12f + (1f - t) * 0.25f);
        Lines.circle(x, y, 0.25f + (1.6f + width * 0.75f) * Interp.pow2Out.apply(t));
    }

    private void draw(float x, float y, float angle, float height, float tilt, float alpha, float layer, boolean simple){
        float len = length * (1f - 0.42f * tilt * tilt);
        if(height > 0f && (!simple || (Lod.l1 && height > 1.5f))){
            Draw.z(Layer.debris);
            Draw.color(Pal.shadow, Pal.shadow.a * Sun.alpha(height) * alpha);
            Fill.rect(x + Sun.x(height), y + Sun.y(height), len, width, angle);
        }

        Draw.z(layer);
        if(simple){
            Draw.color(brass, rim, 0.32f + 0.2f * tilt);
            Draw.alpha(alpha);
            Draw.rect("casing", x, y, width, len, angle - 90f);
            return;
        }

        float ux = Mathf.cosDeg(angle), uy = Mathf.sinDeg(angle);
        float light = ux * Sun.lightY - uy * Sun.lightX;
        Draw.color(dark, alpha);
        Fill.rect(x, y, len, width, angle);
        Draw.color(brass, rim, 0.25f + 0.2f * tilt);
        Draw.alpha(alpha);
        Fill.rect(x, y, len * 0.78f, width * 0.84f, angle);
        Draw.color(rim, alpha);
        Fill.rect(x - ux * len * 0.43f, y - uy * len * 0.43f, width * 0.24f, width * 1.08f, angle);
        Draw.color(shine, alpha * (0.45f + 0.5f * Math.abs(light)));
        Fill.rect(x - uy * light * width * 0.27f, y + ux * light * width * 0.27f, len * 0.67f, width * 0.14f, angle);
    }
}

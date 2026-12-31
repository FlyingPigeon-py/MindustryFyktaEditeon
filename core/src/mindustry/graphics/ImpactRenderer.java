package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.Texture.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import arc.util.noise.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.bullet.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.world.*;

import java.util.*;

import static arc.Core.*;
import static mindustry.Vars.*;

/**
 * Purely visual particles, light flashes and shockwaves for impacts. Nothing here affects the simulation.
 * All public methods do nothing when enhanced graphics are off.
 */
public class ImpactRenderer{
    private static final int maxParticles = 5000, maxLights = 160, maxHeat = 96, maxWaves = 24;
    private static final int smokeVariants = 4, smokeSize = 64;
    private static final int spark = 0, smoke = 1, ember = 2, debris = 3, flare = 4, fire = 5, scorch = 6;
    private static final Color hot = Color.valueOf("fff3d0"), flame = Color.valueOf("ff9a3c"), soot = Color.valueOf("3b3734"), tmp = new Color(), tmp2 = new Color();

    private final Seq<Particle> particles = new Seq<>(false, 512, Particle.class);
    private final Seq<Particle> free = new Seq<>(false, 512, Particle.class);
    private final Seq<Glow> lights = new Seq<>(false, 64, Glow.class), heats = new Seq<>(false, 64, Glow.class), waves = new Seq<>(false, 32, Glow.class);
    private final Seq<Glow> freeGlows = new Seq<>(false, 64, Glow.class);
    /** Recent explosions: x, y, radius, time. Repeated damage waves at one place count as a single explosion. */
    private final float[] recent = new float[16 * 4];
    private int recentIndex;

    private float flash, amount = 1f, scorchBudget;
    /** Rises with every explosion and decays quickly. Dims further ones, so that long battles stay readable instead of turning white. */
    private float intensity;
    /** Same, for blocks that get built or removed. */
    private float buildLoad;
    private TextureRegion soft;
    private TextureRegion[] smokes;
    /** Copies of common sprites on the same texture as the smoke, so that all particles can be drawn in one batch. */
    private TextureRegion glow, solid;

    public ImpactRenderer(){
        Events.on(ResetEvent.class, e -> clear());
        Events.on(WorldLoadEvent.class, e -> clear());
    }

    public void clear(){
        free.addAll(particles);
        particles.clear();
        for(var seq : new Seq[]{lights, heats, waves}){
            freeGlows.addAll(seq);
            seq.clear();
        }
        Arrays.fill(recent, 0f);
        flash = intensity = buildLoad = 0f;
    }

    /** @return the renderer if impacts at this position should be shown, or null. */
    public static @Nullable ImpactRenderer at(float x, float y, float range){
        if(headless || renderer == null || !renderer.enhanced.active() || !renderer.enableEffects) return null;
        float w = camera.width / 2f + range, h = camera.height / 2f + range;
        if(Math.abs(x - camera.position.x) > w || Math.abs(y - camera.position.y) > h) return null;
        return renderer.enhanced.impacts;
    }

    //region triggers

    /** Called when a bullet hits something. */
    public static void hit(Bullet b, float x, float y){
        var type = b.type;
        var out = at(x, y, 120f);
        if(out == null || type instanceof LiquidBulletType) return;

        if(type.splashDamageRadius > 6f && type.splashDamage > 0f){
            out.explode(x, y, Mathf.clamp(type.splashDamageRadius * 0.8f, 6f, 130f), bulletColor(type));
        }else{
            out.sparkle(x, y, b.rotation() + 180f, impactSize(type), bulletColor(type));
        }
    }

    /** Called when something fires a bullet. */
    public static void shoot(BulletType type, float x, float y, float rotation){
        var out = at(x, y, 60f);
        if(out == null || type instanceof LiquidBulletType || type.shootEffect == Fx.none) return;
        out.muzzle(x, y, rotation, impactSize(type), bulletColor(type));
    }

    /** Called for generic explosions, such as destroyed units and buildings. */
    public static void explosion(float x, float y, float radius, float explosiveness, float flammability){
        float size = Mathf.clamp(radius * 1.5f + Mathf.sqrt(Math.max(explosiveness, 0f)) * 3f + Mathf.sqrt(Math.max(flammability, 0f)), 5f, 110f);
        var out = at(x, y, size * 3f);
        if(out != null) out.explode(x, y, size, flame);
    }

    /** Called when any effect is created. Only the few that stand for something huge get an addition. */
    public static void effect(Effect effect, float x, float y){
        if(effect == Fx.reactorExplosion || effect == Fx.impactReactorExplosion){
            var out = at(x, y, 600f);
            if(out != null) out.explode(x, y, 170f, effect == Fx.reactorExplosion ? flame : Pal.meltdownHit);
        }else if(effect == Fx.titanExplosion || effect == Fx.titanExplosionLarge || effect == Fx.scatheExplosion){
            var out = at(x, y, 300f);
            if(out != null) out.explode(x, y, effect == Fx.titanExplosion ? 60f : 85f, flame);
        }else if(effect == Fx.coreExplosion){
            var out = at(x, y, 600f);
            if(out != null) out.explode(x, y, 140f, flame);
        }
    }

    /** Sheds light along a lightning strike. */
    public static void lightning(Seq<Vec2> points, Color color){
        if(points.isEmpty()) return;
        var out = at(points.first().x, points.first().y, 200f);
        if(out == null) return;

        for(int i = 0; i < points.size; i += 2){
            var p = points.get(i);
            out.light(p.x, p.y, 46f, 11f, color, 0.8f);
        }
        var last = points.peek();
        out.sparks(last.x, last.y, 0f, 180f, 5, 1.6f, color, 14f);
    }

    /** Called every frame for a burning tile. */
    public static void burn(float x, float y, float intensity){
        var out = at(x, y, 30f);
        if(out == null || state.isPaused()) return;

        if(Mathf.chanceDelta(0.09f * intensity * out.amount)){
            var p = out.add(ember, x + Mathf.range(4f), y + Mathf.range(4f), Mathf.random(40f, 90f), flame);
            if(p != null) p.motion(Mathf.range(0.12f) + 0.06f, Mathf.random(0.15f, 0.4f), 0.995f).size(Mathf.random(0.7f, 1.3f), 0.2f);
        }
        if(Mathf.chanceDelta(0.05f * intensity * out.amount)){
            out.puff(x + Mathf.range(3f), y + 3f, 0.08f, 0.28f, Mathf.random(4f, 7f), Mathf.random(13f, 20f), Mathf.random(70f, 130f), soot, 0.30f);
        }
        out.heat(x, y + 3f, 13f, 2f, 0.45f);
    }

    /** Draws a glowing streak behind a moving bullet. */
    public static void tracer(Bullet b){
        var type = b.type;
        float speed = b.vel.len();
        if(speed < 1.2f || type.lightOpacity <= 0f || type instanceof LiquidBulletType) return;
        var out = at(b.x, b.y, 40f);
        if(out == null || out.soft == null) return;

        float size = Mathf.clamp(impactSize(type), 0.6f, 4f);
        float fade = Mathf.clamp(b.time / 3f) * Mathf.clamp((b.lifetime - b.time) / 5f);
        float length = Math.min(speed * 4.5f, b.time * speed + 4f) + 6f;
        float width = 4.5f + size * 2.6f;
        Color color = bulletColor(type);

        Draw.blend(EnhancedRenderer.glowBlend);
        Draw.color(color, 0.5f * fade);
        Draw.rect(out.soft, b.x - Angles.trnsx(b.rotation(), length * 0.32f), b.y - Angles.trnsy(b.rotation(), length * 0.32f), length * 1.5f, width, b.rotation());
        Draw.color(color, 0.35f * fade);
        Draw.rect(out.soft, b.x, b.y, width * 2.1f, width * 2.1f);
        Draw.blend();
        Draw.color();
    }

    /** Draws a halo around a thruster. */
    public static void engine(float x, float y, float radius, Color color){
        var out = at(x, y, 20f);
        if(out == null || out.soft == null || radius < 0.4f) return;

        Draw.blend(EnhancedRenderer.glowBlend);
        Draw.color(color, 0.42f);
        Draw.rect(out.soft, x, y, radius * 6.5f, radius * 6.5f);
        Draw.blend();
        Draw.color();
    }

    /** Draws a puff of smoke in the current color, offset from the center of an effect. Without enhanced graphics this is a filled circle. */
    public static void smoke(float originX, float originY, float x, float y, float radius){
        var out = renderer.enhanced.impacts;
        if(!renderer.enhanced.active() || out.smokes == null){
            Fill.circle(originX + x, originY + y, radius);
            return;
        }

        //puffs move away from the center in a straight line, so their angle is a stable seed
        float angle = Mathf.angle(x, y);
        //all puffs of a layer are grouped together, as switching between textures is slow
        float z = Draw.z();
        Draw.z(z - 0.0005f);
        Draw.alpha(Draw.getColorAlpha() * 0.62f);
        Draw.rect(out.smokes[(int)(angle * 0.31f) % smokeVariants], originX + x, originY + y, radius * 3.3f, radius * 3.3f, angle * 3f);
        Draw.alpha(Draw.getColorAlpha() / 0.62f);
        Draw.z(z);
    }

    //endregion
    //region compositions

    private static float impactSize(BulletType type){
        return Mathf.clamp(Mathf.sqrt(Math.max(type.damage, type.splashDamage * 0.6f)) * 0.32f, 0.5f, 7f);
    }

    private static Color bulletColor(BulletType type){
        if(!type.hitColor.equals(Color.white)) return type.hitColor;
        if(type instanceof BasicBulletType basic && !basic.backColor.equals(Color.white)) return basic.backColor;
        if(type.trailLength > 0) return type.trailColor;
        return type.lightColor.equals(Pal.powerLight) ? flame : type.lightColor;
    }

    private int count(float base){
        //thin out new particles when there are already many of them
        float scaled = base * amount * (1f - 0.75f * particles.size / (float)maxParticles);
        return (int)scaled + (Mathf.chance(scaled % 1f) ? 1 : 0);
    }

    private void sparkle(float x, float y, float rotation, float size, Color color){
        sparks(x, y, rotation, 55f, count(1.5f + size * 1.8f), 0.9f + size * 0.35f, color, 9f + size * 2f);
        light(x, y, 14f + size * 7f, 7f + size, color, 0.4f);
        flare(x, y, 5f + size * 3.4f, 5f, color, 0.8f);

        if(size > 1.6f){
            for(int i = count(size * 0.5f); i > 0; i--){
                float a = rotation + Mathf.range(60f), s = Mathf.random(0.2f, 0.6f);
                puff(x, y, Angles.trnsx(a, s), Angles.trnsy(a, s), size * 1.2f, size * 3.2f, Mathf.random(25f, 45f), soot, 0.28f);
            }
        }
    }

    private void muzzle(float x, float y, float rotation, float size, Color color){
        light(x, y, 20f + size * 9f, 6f + size, color, 0.5f);

        var p = add(flare, x + Angles.trnsx(rotation, size * 1.6f), y + Angles.trnsy(rotation, size * 1.6f), 4.5f + size * 0.6f, color);
        if(p != null){
            p.size(7f + size * 5f, 5f + size * 3f);
            p.rotation = rotation;
            p.stretch = 0.42f;
        }

        sparks(x, y, rotation, 16f, count(0.6f + size * 0.8f), 1.5f + size * 0.4f, color, 7f + size * 1.5f);

        for(int i = count(0.25f + size * 0.35f); i > 0; i--){
            float a = rotation + Mathf.range(18f), s = Mathf.random(0.3f, 0.9f);
            puff(x, y, Angles.trnsx(a, s), Angles.trnsy(a, s), 1.5f + size, 4f + size * 2.4f, Mathf.random(22f, 45f), Color.gray, 0.20f);
        }
    }

    private void explode(float x, float y, float radius, Color color){
        for(int i = 0; i < recent.length; i += 4){
            if(recent[i + 2] >= radius * 0.75f && Time.time - recent[i + 3] < 5f && Time.time >= recent[i + 3] && Mathf.within(recent[i], recent[i + 1], x, y, recent[i + 2] * 0.5f)) return;
        }
        recent[recentIndex] = x;
        recent[recentIndex + 1] = y;
        recent[recentIndex + 2] = radius;
        recent[recentIndex + 3] = Time.time;
        recentIndex = (recentIndex + 4) % recent.length;

        float r = radius, root = Mathf.sqrt(r);
        float dim = 1f / (1f + intensity * 0.45f);
        intensity += Math.min(r / 30f, 3f);
        //colored blasts, like plasma, burn out in their own hue and leave little soot
        boolean fiery = color.r > 0.75f && color.r > color.b * 1.25f;

        light(x, y, 28f + Math.min(r, 90f) * 2.9f, 11f + r * 0.28f, color, (0.8f - Mathf.clamp((r - 60f) / 110f) * 0.35f) * dim);
        flare(x, y, r * 2.4f, 5f + root * 0.7f, tmp2.set(color).lerp(Color.white, 0.4f), 0.75f * dim);
        heat(x, y, r * 1.7f, 30f + r * 0.7f, 1f);

        for(int i = count(3f + r * 0.42f); i > 0; i--){
            float a = Mathf.random(360f), s = Mathf.random(0.1f, 1f) * root * 0.34f;
            var p = add(fire, x + Mathf.range(r * 0.15f), y + Mathf.range(r * 0.15f), Mathf.random(13f, 24f) + r * 0.12f, color);
            if(p != null) p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s), 0.90f).size(r * Mathf.random(0.28f, 0.5f), r * Mathf.random(0.55f, 0.85f)).alpha = dim;
        }

        for(int i = count((fiery ? 2f : 0.8f) + r * (fiery ? 0.30f : 0.12f)); i > 0; i--){
            float a = Mathf.random(360f), s = Mathf.random(0.05f, 1f) * root * 0.22f;
            puff(x + Mathf.range(r * 0.25f), y + Mathf.range(r * 0.25f), Angles.trnsx(a, s), Angles.trnsy(a, s) + 0.05f,
                r * Mathf.random(0.35f, 0.6f), r * Mathf.random(0.9f, 1.5f), Mathf.random(45f, 85f) + r * 0.7f, soot, 0.42f);
        }

        sparks(x, y, 0f, 180f, count(3f + r * 0.75f), 1.2f + root * 0.42f, color, 16f + root * 2.2f);

        for(int i = count(r * 0.28f); i > 0; i--){
            float a = Mathf.random(360f), s = Mathf.random(0.2f, 1f) * root * 0.24f;
            var p = add(ember, x, y, Mathf.random(45f, 110f), color);
            if(p != null) p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s) + 0.08f, 0.965f).size(Mathf.random(0.8f, 1.6f), 0.2f);
        }

        Tile tile = world.tileWorld(x, y);
        if(tile != null && tile.floor().hasSurface()){
            Color ground = tmp.set(tile.getFloorColor()).mul(0.75f);
            for(int i = count(r * 0.26f); i > 0; i--){
                float a = Mathf.random(360f), s = Mathf.random(0.3f, 1f) * root * 0.30f;
                var p = add(debris, x, y, Mathf.random(26f, 48f), ground);
                if(p != null){
                    p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s), 0.985f).size(Mathf.random(0.8f, 2.2f), 0.8f);
                    p.spin = Mathf.range(14f);
                    p.lift = Mathf.random(4f, 10f) + root;
                }
            }

            var burnt = add(scorch, x, y, 90f + r, color);
            if(burnt != null) burnt.size(r * 1.7f, r * 1.5f);

            if(r > 20f && scorchBudget >= 1f){
                scorchBudget -= 1f;
                Effect.scorch(x, y, (int)(r / 8f));
            }
        }

        if(r >= 13f){
            wave(x, y, r * 2.7f, 15f + r * 0.28f, Mathf.clamp(r * 0.055f, 0.8f, 5f));
        }

        if(r >= 26f){
            Effect.shake(Math.min(r * 0.07f, 8f), 8f + r * 0.18f, x, y);
        }

        if(r >= 60f){
            float distance = Mathf.dst(x, y, camera.position.x, camera.position.y);
            flash = Math.max(flash, Mathf.clamp(r / 170f) * Mathf.clamp(1.2f - distance / 500f) * 0.4f * dim);
        }
    }

    /** A part gets attached to a block, or removed from it. */
    void weld(float x, float y, float size, Color color){
        if(!Mathf.chance(1f / (1f + buildLoad * 0.12f))) return;
        fineSparks(x, y, 0f, 180f, count(1.8f), 0.75f, color);
        flare(x, y, size * 2f, 6f, color, 0.28f);
        if(Mathf.chance(0.5f)) light(x, y, 16f + size * 2f, 9f, color, 0.22f);
    }

    /** A spark falls off a hot part. */
    void drop(float x, float y, Color color){
        if(count(1f / (1f + buildLoad * 0.1f)) == 0) return;
        var p = add(ember, x, y, Mathf.random(12f, 26f), color);
        if(p != null) p.motion(Mathf.range(0.14f), Mathf.range(0.14f), 0.97f).size(Mathf.random(0.4f, 0.8f), 0.15f);
    }

    /** A block is complete. */
    void built(float x, float y, float size){
        float scale = 1f / (1f + buildLoad * 0.12f), half = size / 2f;
        buildLoad += 1f;

        light(x, y, 16f + size * 1.7f, 16f + size * 0.2f, Pal.accent, 0.38f * scale);
        for(int i = count((2f + size * 0.55f) * scale); i > 0; i--){
            float a = Mathf.random(3) * 90f, side = Mathf.range(half);
            fineSparks(x + Angles.trnsx(a, half, side), y + Angles.trnsy(a, half, side), a, 35f, 1, 0.8f + size * 0.02f, Pal.accent);
        }
        dust(x, y, size, scale);
        if(size >= 24f) wave(x, y, size * 1.5f, 14f + size * 0.2f, Math.min(size * 0.025f, 1.4f) * scale);
    }

    /** A block was taken apart. */
    void dismantled(float x, float y, float size, Color color){
        float scale = 1f / (1f + buildLoad * 0.12f);
        buildLoad += 1f;

        light(x, y, 12f + size * 1.3f, 14f, Pal.remove, 0.28f * scale);
        dust(x, y, size, scale * 1.4f);
        for(int i = count((1.5f + size * 0.22f) * scale); i > 0; i--){
            float a = Mathf.random(360f), s = Mathf.random(0.2f, 0.75f);
            var p = add(debris, x + Mathf.range(size * 0.35f), y + Mathf.range(size * 0.35f), Mathf.random(20f, 38f), color);
            if(p == null) return;
            p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s), 0.97f).size(Mathf.random(0.9f, 1.9f), 0.8f);
            p.spin = Mathf.range(12f);
            p.lift = Mathf.random(3f, 8f);
        }
    }

    /** Small sparks, as opposed to the ones of bullets. */
    private void fineSparks(float x, float y, float rotation, float cone, int count, float speed, Color color){
        for(int i = 0; i < count; i++){
            float a = rotation + Mathf.range(cone), s = speed * Mathf.random(0.4f, 1.3f);
            var p = add(spark, x, y, Mathf.random(8f, 20f), color);
            if(p == null) return;
            p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s), 0.93f).size(Mathf.random(0.35f, 0.7f), 0.15f);
        }
    }

    /** Dust that gets pushed away from the edges of a block. */
    private void dust(float x, float y, float size, float scale){
        Tile tile = world.tileWorld(x, y);
        if(tile == null || !tile.floor().hasSurface()) return;
        Color ground = tmp2.set(tile.getFloorColor()).lerp(Color.lightGray, 0.35f);
        for(int i = count((1f + size * 0.22f) * scale); i > 0; i--){
            float a = Mathf.random(3) * 90f, side = Mathf.range(size / 2f), s = Mathf.random(0.15f, 0.45f);
            puff(x + Angles.trnsx(a, size / 2f, side), y + Angles.trnsy(a, size / 2f, side), Angles.trnsx(a, s), Angles.trnsy(a, s), 2.5f + size * 0.06f, 6f + size * 0.2f, Mathf.random(24f, 44f), ground, 0.26f);
        }
    }

    //endregion
    //region emitters

    private void sparks(float x, float y, float rotation, float cone, int count, float speed, Color color, float life){
        for(int i = 0; i < count; i++){
            float a = rotation + Mathf.range(cone), s = speed * Mathf.random(0.35f, 1.25f);
            var p = add(spark, x, y, life * Mathf.random(0.6f, 1.5f), color);
            if(p == null) return;
            p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s), 0.925f).size(Mathf.random(0.9f, 1.7f), 0.3f);
        }
    }

    private void puff(float x, float y, float vx, float vy, float from, float to, float life, Color color, float alpha){
        var p = add(smoke, x, y, life, color);
        if(p == null) return;
        p.motion(vx, vy, 0.955f).size(from, to);
        p.alpha = alpha;
        p.rotation = Mathf.random(360f);
        p.spin = Mathf.range(0.5f);
        p.variant = Mathf.random(smokeVariants - 1);
    }

    private void flare(float x, float y, float size, float life, Color color, float alpha){
        var p = add(flare, x, y, life, color);
        if(p == null) return;
        p.size(size, size * 0.7f);
        p.alpha = alpha;
    }

    private @Nullable Particle add(int type, float x, float y, float life, Color color){
        if(particles.size >= maxParticles || amount <= 0f) return null;
        var p = free.isEmpty() ? new Particle() : free.pop();
        p.set(type, x, y, life, color);
        particles.add(p);
        return p;
    }

    private void glow(Seq<Glow> seq, int max, float x, float y, float radius, float life, float strength, Color color){
        if(seq.size >= max) return;
        var g = freeGlows.isEmpty() ? new Glow() : freeGlows.pop();
        g.x = x;
        g.y = y;
        g.radius = radius;
        g.lifetime = life;
        g.strength = strength;
        g.time = 0f;
        g.color.set(color);
        seq.add(g);
    }

    public void light(float x, float y, float radius, float life, Color color, float strength){
        glow(lights, maxLights, x, y, radius, life, strength, color);
    }

    public void heat(float x, float y, float radius, float life, float strength){
        glow(heats, maxHeat, x, y, radius, life, strength, Color.white);
    }

    public void wave(float x, float y, float radius, float life, float strength){
        glow(waves, maxWaves, x, y, radius, life, strength, Color.white);
    }

    //endregion
    //region updating and drawing

    /** @return brightness of a full-screen flash from a nearby large explosion, 0 to 1. */
    public float flash(){
        return flash;
    }

    public void update(){
        if(!renderer.enhanced.active()){
            if(particles.size > 0 || lights.size > 0) clear();
            return;
        }

        amount = settings.getInt("enhancedparticles", 100) / 100f;
        if(state.isPaused()) return;

        float delta = Time.delta;
        flash = flash < 0.01f ? 0f : Mathf.lerpDelta(flash, 0f, 0.13f);
        intensity = Mathf.lerpDelta(intensity, 0f, 0.022f);
        buildLoad = Mathf.lerpDelta(buildLoad, 0f, 0.05f);
        scorchBudget = Math.min(scorchBudget + delta / 40f, 3f);

        for(int i = particles.size - 1; i >= 0; i--){
            var p = particles.items[i];
            p.time += delta;
            if(p.time >= p.lifetime){
                particles.remove(i);
                free.add(p);
                continue;
            }

            float drag = Mathf.pow(p.drag, delta);
            p.x += p.vx * delta;
            p.y += p.vy * delta;
            p.vx *= drag;
            p.vy *= drag;
            p.rotation += p.spin * delta;

            if(p.type == smoke){
                //a light breeze carries smoke away
                p.x += 0.035f * delta;
                p.y += 0.05f * delta;
            }else if(p.type == ember){
                p.vx += Mathf.sin(p.time + p.seed, 9f, 0.012f) * delta;
            }
        }

        updateGlows(lights, delta);
        updateGlows(heats, delta);
        updateGlows(waves, delta);
    }

    private void updateGlows(Seq<Glow> seq, float delta){
        for(int i = seq.size - 1; i >= 0; i--){
            var g = seq.items[i];
            g.time += delta;
            if(g.time >= g.lifetime){
                seq.remove(i);
                freeGlows.add(g);
            }
        }
    }

    void draw(){
        if(soft == null || soft.texture.isDisposed()) soft = atlas.find("circle-shadow");
        if(smokes == null) createSprites();

        //on dark maps the flashes also need to push back the darkness
        if(renderer.lights.darknessEnabled()){
            for(int i = 0; i < lights.size; i++){
                var g = lights.items[i];
                renderer.lights.add(g.x, g.y, g.radius * 0.8f, g.color, g.strength * g.fout() * 0.9f, 0f);
            }
        }

        var items = particles.items;
        int size = particles.size;

        Draw.z(Layer.scorch + 1f);
        Draw.blend(EnhancedRenderer.glowBlend);
        for(int i = 0; i < size; i++){
            var p = items[i];
            if(p.type != scorch) continue;
            float f = p.fout();
            tmp.set(p.color).lerp(Color.scarlet, p.fin() * 0.6f);
            Draw.color(tmp, 0.32f * f * f);
            Draw.rect(glow, p.x, p.y, p.size(), p.size());
        }
        Draw.blend();

        //smoke is below the surface pass on purpose, this way explosions light it up
        Draw.z(Layer.bullet - 1f);
        for(int i = 0; i < size; i++){
            var p = items[i];
            if(p.type == smoke){
                float fade = Math.min(p.fin() * 7f, 1f) * p.fout();
                Draw.color(p.color, p.alpha * fade);
                float s = p.sizeFrom + (p.sizeTo - p.sizeFrom) * Interp.pow2Out.apply(p.fin());
                Draw.rect(smokes[p.variant], p.x, p.y, s, s, p.rotation);
            }else if(p.type == debris){
                float height = Mathf.sin(p.fin() * Mathf.pi) * p.lift;
                float alpha = Math.min(p.fout() * 5f, 1f), s = p.sizeFrom;
                Draw.color(0f, 0f, 0f, 0.3f * alpha);
                Draw.rect(solid, p.x - height * 0.4f, p.y - height * 0.4f, s, s, p.rotation);
                Draw.color(p.color, alpha);
                Draw.rect(solid, p.x, p.y + height, s, s, p.rotation);
            }
        }

        Draw.z(Layer.effect + 0.01f);
        Draw.blend(EnhancedRenderer.glowBlend);
        for(int i = 0; i < size; i++){
            var p = items[i];
            float fin = p.fin(), fout = 1f - fin;

            switch(p.type){
                case spark -> {
                    float len = Mathf.len(p.vx, p.vy), angle = Mathf.angle(p.vx, p.vy);
                    float w = p.size() * 2.6f, l = w + len * 8f;
                    tmp.set(hot).lerp(p.color, Math.min(fin * 1.8f, 1f));
                    Draw.color(p.color, 0.5f * fout);
                    Draw.rect(glow, p.x, p.y, l * 1.5f, w * 2f, angle);
                    Draw.color(tmp, Math.min(fout * 2f, 1f));
                    Draw.rect(glow, p.x, p.y, l, w * 0.75f, angle);
                    Draw.rect(glow, p.x, p.y, l * 0.8f, w * 0.5f, angle);
                }
                case ember -> {
                    float flicker = 0.7f + Mathf.sin(p.time + p.seed, 2.3f, 0.3f);
                    float s = p.size() * 3f;
                    Draw.color(p.color, flicker * Math.min(fout * 2f, 1f));
                    Draw.rect(glow, p.x, p.y, s, s);
                    Draw.color(hot, flicker * fout);
                    Draw.rect(glow, p.x, p.y, s * 0.5f, s * 0.5f);
                }
                case flare -> {
                    float s = p.size();
                    Draw.color(p.color, p.alpha * fout);
                    Draw.rect(glow, p.x, p.y, s, s * p.stretch, p.rotation);
                    Draw.color(hot, p.alpha * fout);
                    Draw.rect(glow, p.x, p.y, s * 0.55f, s * 0.55f * p.stretch, p.rotation);
                }
                case fire -> {
                    float s = p.sizeFrom + (p.sizeTo - p.sizeFrom) * Interp.pow2Out.apply(fin);
                    //white, then the color of the blast, then a dark red or a deep shade of that color
                    tmp2.set(p.color).mul(0.55f, 0.28f, 0.4f, 1f);
                    if(fin < 0.3f) tmp.set(hot).lerp(p.color, fin / 0.3f);
                    else tmp.set(p.color).lerp(tmp2, (fin - 0.3f) / 0.7f);
                    Draw.color(tmp, 0.5f * p.alpha * fout);
                    Draw.rect(smokes[p.variant], p.x, p.y, s, s, p.rotation);
                }
            }
        }
        Draw.blend();
        Draw.reset();
    }

    /** Draws flashes into the light buffer. */
    void drawLights(){
        for(int i = 0; i < lights.size; i++){
            var g = lights.items[i];
            float f = g.fout();
            //overlapping circles give a bright core with a long falloff
            Draw.color(g.color, g.strength * f);
            Draw.rect(soft, g.x, g.y, g.radius * 2f, g.radius * 2f);
            Draw.color(tmp.set(g.color).lerp(Color.white, 0.35f), g.strength * f * f);
            Draw.rect(soft, g.x, g.y, g.radius, g.radius);
        }
    }

    boolean hasHeat(){
        return heats.size > 0;
    }

    void drawHeat(){
        for(int i = 0; i < heats.size; i++){
            var g = heats.items[i];
            Draw.color(1f, 1f, 1f, g.strength * g.fout());
            Draw.rect(soft, g.x, g.y, g.radius * 2f, g.radius * 2f);
        }
    }

    /** Writes x, y, current radius and strength of each wave. */
    int fillWaves(float[] out, int max){
        int count = Math.min(waves.size, max);
        for(int i = 0; i < count; i++){
            var g = waves.items[i];
            out[i * 4] = g.x;
            out[i * 4 + 1] = g.y;
            out[i * 4 + 2] = g.radius * Interp.pow2Out.apply(g.fin());
            out[i * 4 + 3] = g.strength * g.fout() * g.fout();
        }
        return count;
    }

    /** Opacity of a soft circle from its center to its edge; same as the "circle-shadow" sprite, which can't be read when mods are loaded. */
    private static final float[] softCircle = {1f, 1f, 0.996f, 0.989f, 0.976f, 0.957f, 0.93f, 0.894f, 0.847f, 0.79f, 0.721f, 0.639f, 0.542f, 0.436f, 0.338f, 0.249f, 0.173f, 0.109f, 0.059f, 0.024f, 0f};

    /** Generates cloudy puffs, since a plain soft circle looks like a blurry dot when it is used for smoke. */
    private void createSprites(){
        int glowSize = 201, glowX = smokeSize * smokeVariants, solidX = glowX + glowSize + 2, solidSize = 8;
        Pixmap map = new Pixmap(solidX + solidSize, Math.max(smokeSize, glowSize));
        for(int x = 0; x < glowSize; x++){
            for(int y = 0; y < glowSize; y++){
                float pos = Mathf.len(x + 0.5f - glowSize / 2f, y + 0.5f - glowSize / 2f) / (glowSize / 2f) * (softCircle.length - 1);
                int index = (int)pos;
                float alpha = index >= softCircle.length - 1 ? 0f : Mathf.lerp(softCircle[index], softCircle[index + 1], pos - index);
                map.set(glowX + x, y, Color.rgba8888(1f, 1f, 1f, alpha));
            }
        }
        map.fillRect(solidX, 0, solidSize, solidSize, Color.whiteRgba);

        for(int v = 0; v < smokeVariants; v++){
            for(int x = 0; x < smokeSize; x++){
                for(int y = 0; y < smokeSize; y++){
                    float dx = (x + 0.5f) / smokeSize * 2f - 1f, dy = (y + 0.5f) / smokeSize * 2f - 1f;
                    float n = Simplex.noise2d(v * 31 + 7, 4, 0.55, 1.0 / 20.0, x + v * 200, y);
                    float edge = 1f - Mathf.len(dx, dy) * (1.0f + (1f - n) * 0.55f);
                    float alpha = Mathf.clamp(edge * 2.1f) * (0.45f + n * 0.75f);
                    //lighter on the side that faces the sun
                    float shade = Mathf.clamp(0.72f + (dx * 0.5f - dy * 0.5f) * 0.22f + n * 0.25f);
                    map.set(x + v * smokeSize, y, Color.rgba8888(shade, shade, shade, Mathf.clamp(alpha)));
                }
            }
        }
        Texture texture = new Texture(map);
        texture.setFilter(TextureFilter.linear);
        map.dispose();

        glow = new TextureRegion(texture, glowX, 0, glowSize, glowSize);
        //inset, so that filtering does not blend in the transparent surroundings
        solid = new TextureRegion(texture, solidX + 2, 2, solidSize - 4, solidSize - 4);

        smokes = new TextureRegion[smokeVariants];
        for(int v = 0; v < smokeVariants; v++){
            smokes[v] = new TextureRegion(texture, v * smokeSize, 0, smokeSize, smokeSize);
        }
    }

    //endregion

    static class Particle{
        int type, variant;
        float x, y, vx, vy, drag, time, lifetime, sizeFrom, sizeTo, rotation, spin, lift, alpha, stretch, seed;
        final Color color = new Color();

        void set(int type, float x, float y, float lifetime, Color color){
            this.type = type;
            this.x = x;
            this.y = y;
            this.lifetime = lifetime;
            this.color.set(color).a(1f);
            time = vx = vy = spin = lift = 0f;
            drag = alpha = stretch = sizeFrom = sizeTo = 1f;
            rotation = type == fire ? Mathf.random(360f) : 0f;
            variant = Mathf.random(smokeVariants - 1);
            seed = Mathf.random(100f);
        }

        Particle motion(float vx, float vy, float drag){
            this.vx = vx;
            this.vy = vy;
            this.drag = drag;
            return this;
        }

        Particle size(float from, float to){
            sizeFrom = from;
            sizeTo = to;
            return this;
        }

        float fin(){
            return time / lifetime;
        }

        float fout(){
            return 1f - time / lifetime;
        }

        float size(){
            return sizeFrom + (sizeTo - sizeFrom) * fin();
        }
    }

    static class Glow{
        float x, y, radius, time, lifetime, strength;
        final Color color = new Color();

        float fin(){
            return time / lifetime;
        }

        float fout(){
            return 1f - time / lifetime;
        }
    }
}

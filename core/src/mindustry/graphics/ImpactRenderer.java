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
 */
public class ImpactRenderer{
    private static final int maxParticles = 5000, maxLights = 160, maxHeat = 96, maxWaves = 24, maxRadii = 36;
    private static final float areaTravel = 0.44f;
    private static final int smokeVariants = 4, smokeSize = 64;
    private static final int spark = 0, smoke = 1, ember = 2, debris = 3, flare = 4, fire = 5, scorch = 6;
    private static final Color hot = Color.valueOf("fff3d0"), flame = Color.valueOf("ff9a3c"), soot = Color.valueOf("3b3734"), haze = Color.valueOf("d2cdc6"), tmp = new Color(), tmp2 = new Color();

    private final Seq<Particle> particles = new Seq<>(false, 512, Particle.class);
    private final Seq<Particle> free = new Seq<>(false, 512, Particle.class);
    private final Seq<Glow> lights = new Seq<>(false, 64, Glow.class), heats = new Seq<>(false, 64, Glow.class), waves = new Seq<>(false, 32, Glow.class);
    private final Seq<Glow> radii = new Seq<>(false, maxRadii, Glow.class);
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
        freeGlows.addAll(radii);
        radii.clear();
        clearEnhanced();
    }

    private void clearEnhanced(){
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
        return visible(x, y, range) ? renderer.enhanced.impacts : null;
    }

    private static boolean visible(float x, float y, float range){
        return Math.abs(x - camera.position.x) <= camera.width / 2f + range && Math.abs(y - camera.position.y) <= camera.height / 2f + range;
    }

    //region triggers

    /** Called when a bullet hits something. */
    public static void hit(Bullet b, float x, float y){
        if(headless || renderer == null || !renderer.enableEffects || b.absorbed) return;
        var type = b.type;
        var out = renderer.enhanced.impacts;
        if(type.suppressionRange > 0f && !(type instanceof LiquidBulletType) && visible(b.x, b.y, type.suppressionRange)){
            out.area(b.x, b.y, type.suppressionRange, type.suppressColor, true);
        }

        float radius = splashRadius(type);
        if(visible(x, y, 80f)) ProjectileRenderer.strike(b, ProjectileVisual.kind(type), x, y, radius);
        float pulse = type instanceof EmpBulletType emp ? emp.radius : 0f;
        boolean enhanced = renderer.enhanced.active();
        if(!enhanced && radius <= 0f && pulse <= 0f) return;
        if(!visible(x, y, Math.max(enhanced ? 120f : 0f, Math.max(radius, pulse)))) return;

        var kind = ProjectileVisual.kind(type);
        Color color = bulletColor(type);
        if(pulse > 0f) out.area(x, y, pulse, color, true);
        if(radius > 0f && !Mathf.equal(radius, pulse)) out.area(x, y, radius, color, false);
        if(enhanced) out.impact(b, x, y, radius, kind, color);
    }

    public static void fragments(Bullet b, float x, float y){
        var out = at(x, y, 36f);
        var type = b.type;
        if(out == null || type.fragBullet == null || type.fragBullets <= 0 || !ProjectileVisual.kind(type.fragBullet).matte()) return;

        float cone = Math.min(180f, (type.fragRandomSpread + Math.abs(type.fragSpread) * (type.fragBullets - 1)) * 0.5f);
        out.chips(x, y, b.rotation() + type.fragAngle, cone, out.count(Math.min(type.fragBullets, 8)), Pal.metalGrayDark);
    }

    public static float splashRadius(BulletType type){
        if(type.splashDamageRadius <= 0f || type instanceof LiquidBulletType) return 0f;
        return type.splashDamage > 0f || type.heals() || type.makeFire ||
            (type.status != null && type.status != StatusEffects.none && type.statusChance > 0f) ? type.splashDamageRadius : 0f;
    }

    /** Called when something fires a bullet. */
    public static void shoot(BulletType type, float x, float y, float rotation, Effect shoot, Effect smoke, @Nullable Unit parent){
        var kind = ProjectileVisual.kind(type);
        if(!headless && shoot != Fx.none && renderer.enableEffects && visible(x, y, 60f)) ProjectileRenderer.shot(type, kind, x, y, rotation);
        if(kind.solid() && type.isVanilla()){
            if(smoke != Fx.none) Fx.roundSmoke.at(x, y, rotation);
            return;
        }

        shoot.at(x, y, rotation, type.hitColor, parent);
        smoke.at(x, y, rotation, type.hitColor, parent);
        if(shoot != Fx.none) shoot(type, x, y, rotation);
    }

    public static void shoot(BulletType type, float x, float y, float rotation){
        var out = at(x, y, 60f);
        var kind = ProjectileVisual.kind(type);
        if(out == null || kind == ProjectileVisual.liquid || kind.solid()) return;
        if(kind == ProjectileVisual.fire || kind == ProjectileVisual.plasma || kind == ProjectileVisual.laser ||
            kind == ProjectileVisual.heal || kind == ProjectileVisual.electric){
            out.flare(x, y, 6f + impactSize(type) * 3f, 5f, bulletColor(type), 0.58f);
        }else{
            out.muzzle(x, y, rotation, impactSize(type), bulletColor(type));
        }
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
            out.light(p.x, p.y, 32f, 9f, color, 0.42f);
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
        if(b.vel.len2() < 0.04f || type.lightOpacity <= 0f) return;
        var kind = ProjectileVisual.kind(type);
        if(kind.streak() || kind == ProjectileVisual.liquid || kind == ProjectileVisual.other || kind == ProjectileVisual.rail) return;
        if(headless || renderer == null || !renderer.enableEffects || !visible(b.x, b.y, 60f)) return;
        var out = renderer.enhanced.impacts;
        if(out.soft == null || out.soft.texture.isDisposed()) out.soft = atlas.find("circle-shadow");

        float rot = b.rotation(), x = b.x, y = b.y;
        float fade = Mathf.clamp(b.time / 2f) * Mathf.clamp((b.lifetime - b.time) / 4f);
        if(!renderer.enhanced.active()) fade *= 0.72f;
        float pulse = Mathf.absin(b.time + b.id % 47, 2.2f, 1f);
        float width = type instanceof BasicBulletType basic ? basic.width : type.hitSize;
        float radius = Math.max(width, 3f), length = Math.min(b.vel.len() * 3f, 22f);
        Color color = bulletColor(type);

        switch(kind){
            case missile -> {
                float offset = type instanceof BasicBulletType basic ? basic.height * 0.55f : radius;
                x -= Angles.trnsx(rot, offset);
                y -= Angles.trnsy(rot, offset);
                radius *= 0.75f;
                length *= 0.7f + pulse * 0.45f;
            }
            case plasma -> {
                radius *= 1.35f + 0.22f * pulse;
                length *= 0.55f;
            }
            case laser, heal -> radius *= 0.78f;
            case electric -> radius *= 0.9f + pulse * 0.2f;
            case fire -> {
                radius *= 1f + b.fin();
                fade *= b.fout();
            }
            default -> { return; }
        }

        Draw.blend(EnhancedRenderer.glowBlend);
        Draw.color(color, 0.42f * fade);
        Draw.rect(out.soft, x - Angles.trnsx(rot, length * 0.45f), y - Angles.trnsy(rot, length * 0.45f), length * 1.75f, radius, rot);
        Draw.color(color, 0.35f * fade);
        Draw.rect(out.soft, x, y, radius * 2.5f, radius * 2.5f);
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

    public static Color bulletColor(BulletType type){
        var kind = ProjectileVisual.kind(type);
        if(kind == ProjectileVisual.heal) return type.healColor;
        if(!type.hitColor.equals(Color.white)) return type.hitColor;
        if(type instanceof LaserBulletType beam && beam.colors.length > 0) return beam.colors[Math.max(0, beam.colors.length - 2)];
        if(type instanceof ContinuousLaserBulletType beam && beam.colors.length > 0) return beam.colors[Math.max(0, beam.colors.length - 2)];
        if(type instanceof ContinuousFlameBulletType beam) return beam.flareColor;
        if(type instanceof PointLaserBulletType beam) return beam.color;
        if(type instanceof SapBulletType sap) return sap.color;
        if(type instanceof ShrapnelBulletType shrapnel) return shrapnel.toColor;
        if(type instanceof FireBulletType ball) return ball.colorFrom;
        if(kind == ProjectileVisual.fire) return type.shootEffect == Fx.shootPyraFlame ? Pal.lightPyraFlame : Pal.lightFlame;
        if(kind == ProjectileVisual.electric) return type.lightningColor;
        if(type.hitEffect == Fx.hitFlamePlasma) return type.healColor;
        if(kind == ProjectileVisual.plasma && !type.lightColor.equals(Pal.powerLight)) return type.lightColor;
        if(type instanceof BasicBulletType basic && !basic.backColor.equals(Color.white)) return basic.backColor;
        if(kind == ProjectileVisual.laser) return Pal.lancerLaser;
        if(kind == ProjectileVisual.plasma) return Pal.sapBullet;
        if(type.trailLength > 0) return type.trailColor;
        return type.lightColor.equals(Pal.powerLight) ? flame : type.lightColor;
    }

    private int count(float base){
        //thin out new particles when there are already many of them
        float scaled = base * amount * (1f - 0.75f * particles.size / (float)maxParticles);
        return (int)scaled + (Mathf.chance(scaled % 1f) ? 1 : 0);
    }

    private void impact(Bullet b, float x, float y, float radius, ProjectileVisual kind, Color color){
        var type = b.type;
        float angle = b.rotation(), back = angle + 180f, size = impactSize(type);
        boolean blast = radius > 0f && type.splashDamage > 0f;
        if(blast && (kind.solid() || kind == ProjectileVisual.shell || kind == ProjectileVisual.missile || kind == ProjectileVisual.bomb || kind == ProjectileVisual.other)){
            explode(x, y, Mathf.clamp(radius * 0.46f, 3f, 52f), color, radius, angle, ProjectileRenderer.directed(b));
        }

        switch(kind){
            case kinetic, charged, fragment -> {
                float scale = kind == ProjectileVisual.fragment ? 0.6f : 1f;
                sparks(x, y, angle, 38f, count((2f + size) * scale), 0.8f + size * 0.13f, color, 6f * scale);
            }
            case rail -> {
                sparks(x, y, angle, 12f, count(2f + size), 2f + size * 0.25f, color, 10f);
                fineSparks(x, y, back, 54f, count(size), 1.3f, hot);
            }
            case shell, missile, bomb -> {
                if(!blast) sparks(x, y, angle, 45f, count(2f + size), 1.6f, color, 9f);
                if(kind == ProjectileVisual.shell){
                    chips(x, y, angle, 50f, count(size), Pal.darkMetal);
                }else if(kind == ProjectileVisual.missile){
                    puff(x, y, Angles.trnsx(back, 0.55f), Angles.trnsy(back, 0.55f), 4f, 11f + size, 30f, soot, 0.29f);
                }
            }
            case flak -> {
                flare(x, y, 9f + size * 2f, 5f, color, 0.55f);
                sparks(x, y, angle, 70f, count(5f + size), 1.6f + size * 0.2f, color, 12f);
                wave(x, y, 18f + size * 4f, 16f, 3.5f);
                puff(x, y, Angles.trnsx(angle, 0.5f), Angles.trnsy(angle, 0.5f), 4f, 11f + size * 2f, 26f, Color.lightGray, 0.38f);
            }
            case laser -> {
                var p = add(flare, x, y, 4f, color);
                if(p != null){
                    p.size(9f + size * 3f, 3f);
                    p.rotation = angle + 90f;
                    p.stretch = 0.22f;
                }
                light(x, y, 11f + size * 4f, 5f, color, 0.38f);
                fineSparks(x, y, back, 70f, count(1f + size * 0.6f), 1.2f, color);
            }
            case plasma -> {
                float width = 7f + size * 2f + Math.min(16f, radius * 0.25f);
                flare(x, y, width, 11f, color, 0.7f);
                heat(x, y, width, 18f, 0.55f);
                light(x, y, width * 2f, 14f, color, 0.5f);
                sparks(x, y, back, 140f, count(2f + size), 1.4f, color, 10f);
            }
            case electric -> {
                light(x, y, 20f + size * 3f, 6f, color, 0.52f);
                fineSparks(x, y, angle, 180f, count(4f + size), 2.3f, color);
            }
            case fire -> {
                heat(x, y, 10f + size, 16f, 0.35f);
                for(int i = count(1f + size * 0.6f); i > 0; i--){
                    var p = add(ember, x, y, Mathf.random(14f, 35f), color);
                    if(p != null) p.motion(Mathf.range(0.55f), Mathf.random(0.15f, 0.65f), 0.965f).size(1f, 0.2f);
                }
            }
            case liquid -> {
                if(type instanceof LiquidBulletType liquid && liquid.liquid != null){
                    var fluid = liquid.liquid;
                    puff(x, y, Mathf.range(0.15f), 0.2f, liquid.orbSize, liquid.orbSize * 3f, 15f, fluid.gasColor, 0.18f);
                    if(fluid.temperature > 0.6f) heat(x, y, liquid.orbSize * 2f, 12f, 0.25f);
                }
            }
            case heal -> {
                light(x, y, 12f + size * 3f, 12f, color, 0.34f);
                for(int i = count(3f); i > 0; i--){
                    var p = add(flare, x + Mathf.range(3f), y, Mathf.random(10f, 17f), color);
                    if(p != null) p.motion(Mathf.range(0.12f), Mathf.random(0.25f, 0.55f), 0.98f).size(2.6f, 0.5f);
                }
            }
            case other -> {
                if(!blast) fineSparks(x, y, back, 60f, count(1f + size), 1.2f, color);
            }
        }
    }

    private void chips(float x, float y, float angle, float cone, int count, Color color){
        for(int i = 0; i < count; i++){
            float a = angle + Mathf.range(cone), speed = Mathf.random(0.4f, 1.3f);
            var p = add(debris, x, y, Mathf.random(12f, 24f), color);
            if(p == null) return;
            p.motion(Angles.trnsx(a, speed), Angles.trnsy(a, speed), 0.93f).size(Mathf.random(0.8f, 1.6f), 0.6f);
            p.spin = Mathf.range(24f);
            p.lift = Mathf.random(1.5f, 5f);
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
        explode(x, y, radius, color, 0f, 0f, false);
    }

    private void explode(float x, float y, float radius, Color color, float damageRadius, float angle, boolean directed){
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
            float a = direction(angle, directed), s = Mathf.random(0.1f, 1f) * root * 0.34f * push(a, angle, directed);
            var p = add(fire, x + Mathf.range(r * 0.15f), y + Mathf.range(r * 0.15f), Mathf.random(13f, 24f) + r * 0.12f, color);
            if(p != null) p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s), 0.90f).size(r * Mathf.random(0.28f, 0.5f), r * Mathf.random(0.55f, 0.85f)).alpha = dim;
        }

        for(int i = count((fiery ? 2f : 0.8f) + r * (fiery ? 0.30f : 0.12f)); i > 0; i--){
            float a = direction(angle, directed), s = Mathf.random(0.05f, 1f) * root * 0.22f * push(a, angle, directed);
            puff(x + Mathf.range(r * 0.25f), y + Mathf.range(r * 0.25f), Angles.trnsx(a, s), Angles.trnsy(a, s) + 0.05f,
                r * Mathf.random(0.35f, 0.6f), r * Mathf.random(0.9f, 1.5f), Mathf.random(45f, 85f) + r * 0.7f, soot, 0.42f);
        }

        if(directed){
            sparks(x, y, angle, 46f, count(2f + r * 0.58f), 1.6f + root * 0.56f, color, 16f + root * 2.2f);
            sparks(x, y, 0f, 180f, count(1f + r * 0.2f), 0.9f + root * 0.28f, color, 13f + root * 1.6f);
        }else{
            sparks(x, y, 0f, 180f, count(3f + r * 0.75f), 1.2f + root * 0.42f, color, 16f + root * 2.2f);
        }

        //a thin haze, light enough to see through; fewer wisps when a lot is going on
        for(int i = count((4f + r * 0.2f) * dim); i > 0; i--){
            float a = direction(angle, directed), s = Mathf.random(0.25f, 1f) * root * 0.24f * push(a, angle, directed);
            puff(x + Angles.trnsx(a, r * 0.3f), y + Angles.trnsy(a, r * 0.3f), Angles.trnsx(a, s), Angles.trnsy(a, s) + 0.04f,
                5f + r * Mathf.random(0.5f, 0.8f), 12f + r * Mathf.random(1.1f, 1.8f), Mathf.random(65f, 115f) + r * 0.5f, haze, 0.72f);
        }

        for(int i = count(r * 0.28f); i > 0; i--){
            float a = direction(angle, directed), s = Mathf.random(0.2f, 1f) * root * 0.24f * push(a, angle, directed);
            var p = add(ember, x, y, Mathf.random(45f, 110f), color);
            if(p != null) p.motion(Angles.trnsx(a, s), Angles.trnsy(a, s) + 0.08f, 0.965f).size(Mathf.random(0.8f, 1.6f), 0.2f);
        }

        Tile tile = world.tileWorld(x, y);
        if(tile != null && tile.floor().hasSurface()){
            Color ground = tmp.set(tile.getFloorColor()).mul(0.75f);
            for(int i = count(r * 0.26f); i > 0; i--){
                float a = direction(angle, directed), s = Mathf.random(0.3f, 1f) * root * 0.30f * push(a, angle, directed);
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

        if(damageRadius > 0f){
            if(r >= 6f){
                float shift = directed ? damageRadius * 0.22f : 0f;
                wave(x + Angles.trnsx(angle, shift), y + Angles.trnsy(angle, shift), 14f + damageRadius * 1.35f, 20f + r * 0.4f, Mathf.clamp(2f + r * 0.32f, 4f, 12f));
            }
            return;
        }

        if(r >= 13f){
            wave(x, y, r * 2.9f, 21f + r * 0.32f, Mathf.clamp(1.5f + r * 0.22f, 4f, 14f));
        }

        if(r >= 26f){
            Effect.shake(Math.min(r * 0.07f, 8f), 8f + r * 0.18f, x, y);
        }

        if(r >= 60f){
            float distance = Mathf.dst(x, y, camera.position.x, camera.position.y);
            flash = Math.max(flash, Mathf.clamp(r / 170f) * Mathf.clamp(1.2f - distance / 500f) * 0.4f * dim);
        }
    }

    /** @return a random direction; most of what a moving projectile throws keeps going the same way. */
    private static float direction(float angle, boolean directed){
        return !directed || Mathf.chance(0.22f) ? Mathf.random(360f) : angle + Mathf.range(26f) + Mathf.range(26f);
    }

    /** @return speed multiplier for things that are thrown in this direction. */
    private static float push(float direction, float angle, boolean directed){
        return !directed ? 1f : Angles.within(direction, angle, 55f) ? 1.7f : 0.55f;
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
        if(!state.isPaused()) updateGlows(radii, Time.delta);
        if(!renderer.enhanced.active()){
            if(particles.size > 0 || lights.size > 0 || waves.size > 0 || heats.size > 0 || flash > 0f) clearEnhanced();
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

    private static float areaLifetime(float radius){
        return 14f + Math.min(16f, radius * 0.16f);
    }

    private void area(float x, float y, float radius, Color color, boolean pulse){
        for(int i = 0; i < radii.size; i++){
            var g = radii.items[i];
            if(g.pulse == pulse && g.time < 6f && Mathf.equal(g.radius, radius) && Mathf.within(x, y, g.x, g.y, Math.min(4f, radius * 0.15f))) return;
        }
        if(radii.size >= maxRadii) return;

        glow(radii, maxRadii, x, y, radius, areaLifetime(radius), 0.52f, color);
        var g = radii.peek();
        g.pulse = pulse;
        g.color.lerp(Color.white, 0.28f);
    }

    public void drawRadii(){
        if(radii.isEmpty() || !renderer.enableEffects) return;
        float z = Draw.z(), stroke = Lines.getStroke();
        Draw.z(Layer.effect + 0.05f);
        float dim = 1f / (1f + radii.size * 0.045f);
        for(int i = 0; i < radii.size; i++){
            var g = radii.items[i];
            float fade = Mathf.clamp(g.fout() * 2f);
            float radius = g.radius * Interp.pow2Out.apply(Mathf.clamp(g.fin() / areaTravel));
            if(radius < 0.1f) continue;

            Draw.color(g.color, g.strength * dim * fade);
            Lines.stroke(Mathf.clamp(g.radius * 0.025f, 0.65f, 1.5f) * (0.5f + fade * 0.5f));
            if(g.pulse){
                Lines.dashCircle(g.x, g.y, radius);
            }else{
                Lines.circle(g.x, g.y, radius);
            }
        }
        Lines.stroke(stroke);
        Draw.color();
        Draw.z(z);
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
                if(Lod.l2){
                    Draw.color(0f, 0f, 0f, 0.3f * alpha * Sun.alpha(height));
                    Draw.rect(glow, p.x + Sun.x(height), p.y + height + Sun.y(height), s * 2f, s * 2f);
                }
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
                    if(Lod.l1 && size < maxParticles / 2){
                        Draw.color(p.color, 0.5f * fout);
                        Draw.rect(glow, p.x, p.y, l * 1.5f, w * 2f, angle);
                    }
                    Draw.color(tmp, Math.min(fout * 2f, 1f));
                    Draw.rect(glow, p.x, p.y, l, w * 0.75f, angle);
                    if(Lod.l2) Draw.rect(glow, p.x, p.y, l * 0.8f, w * 0.5f, angle);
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
            out[i * 4 + 3] = g.strength * g.fout() * Mathf.sqrt(g.fout());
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
        boolean pulse;
        final Color color = new Color();

        float fin(){
            return time / lifetime;
        }

        float fout(){
            return 1f - time / lifetime;
        }
    }
}

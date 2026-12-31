package mindustry.graphics;

import arc.graphics.*;
import arc.math.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.bullet.*;

public enum ProjectileVisual{
    kinetic, charged, shell, flak, missile, bomb, laser, plasma, electric, fire, liquid, heal, rail, fragment, other;

    public static ProjectileVisual kind(BulletType type){
        if(type.visual != null) return type.visual;
        if(type instanceof LiquidBulletType) return liquid;
        if(type instanceof EmpBulletType || type instanceof LightningBulletType) return electric;
        if(type instanceof RailBulletType || type instanceof PointBulletType) return rail;
        if(type instanceof ShrapnelBulletType) return fragment;
        if(type instanceof ContinuousFlameBulletType || type.hitEffect == Fx.hitFlamePlasma) return plasma;
        if(type instanceof FireBulletType || type.hitEffect == Fx.hitFlameSmall) return fire;
        if(type instanceof BombBulletType) return bomb;
        if(type instanceof ArtilleryBulletType) return shell;
        if(type instanceof FlakBulletType) return flak;
        if(type.heals()) return heal;
        if(type instanceof LaserBoltBulletType || type instanceof LaserBulletType || type instanceof ContinuousLaserBulletType ||
            type instanceof SapBulletType || type instanceof PointLaserBulletType || type.laserBullet) return laser;
        if(type instanceof MissileBulletType) return missile;
        if(type instanceof BasicBulletType basic){
            if("large-orb".equals(basic.sprite)) return plasma;
            if("large-bomb".equals(basic.sprite)) return bomb;
            return kinetic;
        }
        return other;
    }

    public static boolean impactOnly(Effect effect){
        return effect == Fx.hitBulletSmall || effect == Fx.hitBulletColor || effect == Fx.hitSquaresColor || effect == Fx.hitScepterSecondary;
    }

    public boolean solid(){
        return this == kinetic || this == charged || this == fragment;
    }

    public boolean matte(){
        return this == kinetic || this == fragment || this == shell || this == flak || this == bomb;
    }

    public boolean streak(){
        return matte() || this == charged || this == missile;
    }

    public int trailLength(BulletType type){
        if(!(type instanceof BasicBulletType) || type.speed <= 0f) return type.trailLength;
        int ticks = switch(this){
            case kinetic -> Mathf.clamp(Math.round(70f / type.speed), 8, 18);
            case charged -> Mathf.clamp(Math.round(145f / type.speed), 12, 24);
            case fragment -> 6;
            case missile -> 24;
            case shell -> 24;
            case flak -> 14;
            default -> 0;
        };
        return ticks == 0 ? type.trailLength : Math.max(type.trailLength, ticks);
    }

    /** @return half the width of the trail where it meets the projectile. */
    public float trailWidth(BulletType type){
        float width = type instanceof BasicBulletType basic ? basic.width : type.hitSize;
        return switch(this){
            case fragment -> 0.4f;
            case kinetic -> Mathf.clamp(width * 0.07f, 0.4f, 0.9f);
            case charged -> Mathf.clamp(width * 0.1f, 1f, 1.8f);
            case missile -> Mathf.clamp(width * 0.13f, 0.9f, 1.8f);
            case shell -> Mathf.clamp(width * 0.15f, 0.9f, 3.4f);
            default -> Mathf.clamp(width * 0.1f, 0.6f, 1.2f);
        };
    }

    public Color trailColor(BulletType type){
        Color tint = type instanceof BasicBulletType basic ? basic.backColor : type.trailColor;
        if(this == charged) return tint;
        if(type.trailLength > 0 && !solid()) tint = type.trailColor;
        return Tmp.c4.set(tint);
    }
}

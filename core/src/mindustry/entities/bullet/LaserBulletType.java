package mindustry.entities.bullet;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.graphics.*;

public class LaserBulletType extends BulletType{
    public Color[] colors = {Pal.lancerLaser.cpy().mul(1f, 1f, 1f, 0.4f), Pal.lancerLaser, Color.white};
    public Effect laserEffect = Fx.lancerLaserShootSmoke;
    public float length = 160f;
    public float width = 15f;
    public float lengthFalloff = 0.5f;
    public float sideLength = 29f, sideWidth = 0.7f;
    public float sideAngle = 90f;
    public float lightningSpacing = -1, lightningDelay = 0.1f, lightningAngleRand;
    public boolean largeHit = false;

    public LaserBulletType(float damage){
        this.damage = damage;
        this.speed = 0f;

        hitEffect = Fx.hitLaserBlast;
        hitColor = colors[2];
        despawnEffect = Fx.none;
        shootEffect = Fx.hitLancer;
        smokeEffect = Fx.none;
        hitSize = 4;
        lifetime = 16f;
        impact = true;
        keepVelocity = false;
        collides = false;
        pierce = true;
        hittable = false;
        absorbable = false;
        removeAfterPierce = false;
        delayFrags = true;
    }

    public LaserBulletType(){
        this(1f);
    }

    //assume it pierces at least 3 blocks
    @Override
    public float estimateDPS(){
        return super.estimateDPS() * 3f;
    }

    @Override
    public void init(){
        super.init();

        drawSize = Math.max(drawSize, length*2f);
    }

    @Override
    protected float calculateRange(){
        return Math.max(length, maxRange);
    }

    @Override
    public void init(Bullet b){
        float resultLength = Damage.collideLaser(b, length, largeHit, laserAbsorb, pierceCap), rot = b.rotation();

        laserEffect.at(b.x, b.y, rot, resultLength * 0.75f);

        if(lightningSpacing > 0){
            int idx = 0;
            for(float i = 0; i <= resultLength; i += lightningSpacing){
                float cx = b.x + Angles.trnsx(rot,  i),
                    cy = b.y + Angles.trnsy(rot, i);

                int f = idx++;

                for(int s : Mathf.signs){
                    Time.run(f * lightningDelay, () -> {
                        if(b.isAdded() && b.type == this){
                            Lightning.create(b, lightningColor,
                                lightningDamage < 0 ? damage : lightningDamage,
                                cx, cy, rot + 90*s + Mathf.range(lightningAngleRand),
                                lightningLength + Mathf.random(lightningLengthRand));
                        }
                    });
                }
            }
        }
    }

    @Override
    public void draw(Bullet b){
        float baseLen = b.fdata * Mathf.curve(b.fin(), 0f, 0.2f);
        if(baseLen <= 0f || colors.length == 0) return;

        float rot = b.rotation(), dx = Mathf.cosDeg(rot), dy = Mathf.sinDeg(rot);
        float x2 = b.x + dx * baseLen, y2 = b.y + dy * baseLen;
        float fade = b.fout();
        Color tint = colors[Math.max(0, colors.length - 2)];
        BeamRenderer.glow(b.x, b.y, x2, y2, width * 1.2f * fade, tint, 0.42f * fade, 0.88f + 0.12f * b.fin());

        float cwidth = width;
        float compound = 1f;

        for(Color color : colors){
            Draw.color(color);
            cwidth *= lengthFalloff;
            float tip = Math.min(baseLen, cwidth * 2f + width / 2f);
            float shaft = baseLen - tip;
            Lines.stroke(cwidth * fade);
            if(shaft > 0f) Lines.lineAngle(b.x, b.y, rot, shaft, false);
            Drawf.tri(b.x + dx * shaft, b.y + dy * shaft, Lines.getStroke(), tip, rot);

            Fill.circle(b.x, b.y, Math.min(cwidth * fade, baseLen));
            for(int i : Mathf.signs){
                Drawf.tri(b.x, b.y, sideWidth * fade * cwidth, Math.min(sideLength * compound, baseLen), rot + sideAngle * i);
            }

            compound *= lengthFalloff;
        }
        Draw.reset();

        BeamRenderer.light(b.x, b.y, x2, y2, width * 1.4f * fade, tint, 0.6f * fade);
    }

    @Override
    public void drawLight(Bullet b){
        //no light drawn here
    }
}

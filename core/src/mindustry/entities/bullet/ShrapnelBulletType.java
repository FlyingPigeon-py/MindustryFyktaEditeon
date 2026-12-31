package mindustry.entities.bullet;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.graphics.*;

public class ShrapnelBulletType extends BulletType{
    public float length = 100f;
    public float width = 20f;
    public Color fromColor = Color.white, toColor = Pal.lancerLaser;
    public boolean hitLarge = false;

    public int serrations = 7;
    public float serrationLenScl = 10f, serrationWidth = 4f, serrationSpacing = 8f, serrationSpaceOffset = 80f, serrationFadeOffset = 0.5f;

    public ShrapnelBulletType(){
        speed = 0f;
        hitEffect = Fx.hitLancer;
        shootEffect = smokeEffect = Fx.lightningShoot;
        lifetime = 10f;
        despawnEffect = Fx.none;
        keepVelocity = false;
        collides = false;
        pierce = true;
        hittable = false;
        absorbable = false;
        lightOpacity = 0f;
    }

    @Override
    public void init(Bullet b){
        super.init(b);

        Damage.collideLaser(b, length, hitLarge, laserAbsorb, pierceCap);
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
    public void draw(Bullet b){
        float realLength = b.fdata, rot = b.rotation();

        if(realLength <= 0f || length <= 0f) return;

        float z = Draw.z(), fade = b.fout(), dx = Mathf.cosDeg(rot), dy = Mathf.sinDeg(rot);
        Draw.z(Math.min(z, Layer.bullet - 1f));
        Draw.color(fromColor, toColor, b.fin());
        Draw.alpha(0.6f * fade);
        Drawf.tri(b.x, b.y, width * 0.22f * fade, realLength, rot);

        int count = Mathf.ceil(serrations * realLength / length);
        float offset = Mathf.clamp(fade - serrationFadeOffset) * 0.25f;
        float travel = b.finpow(), spreadScale = Math.min(width / realLength, 0.35f);
        Draw.alpha(fade * 0.85f);
        Lines.stroke(serrationWidth * 0.35f * fade);
        for(int i = 0; i < count; i++){
            float len = serrationSpacing + Math.max(0f, serrationSpaceOffset - i * serrationLenScl) * offset;
            for(int side : Mathf.signs){
                long seed = b.id * 31L + i * 3L + side;
                float start = realLength * (i + Mathf.randomSeed(seed, 0.8f)) / count;
                float head = Mathf.lerp(start, realLength, travel);
                float tail = Math.max(0f, head - len * fade);
                float spread = side * spreadScale * Mathf.randomSeed(seed + 113L, 0.15f, 0.6f);
                float vx = dx - dy * spread, vy = dy + dx * spread;
                Lines.line(b.x + vx * tail, b.y + vy * tail, b.x + vx * head, b.y + vy * head, false);
            }
        }
        Draw.reset();
        Draw.z(z);
    }
}

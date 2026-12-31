package mindustry.entities.bullet;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.graphics.*;

public class SapBulletType extends BulletType{
    public float length = 100f, lengthRand = 0f;
    public float sapStrength = 0.5f;
    public Color color = Color.white.cpy();
    public float width = 0.4f;
    public String sprite = "laser";

    public TextureRegion laserRegion;
    public TextureRegion laserEndRegion;

    @Override
    public void load(){
        super.load();

        laserRegion = Core.atlas.find(sprite);
        laserEndRegion = Core.atlas.find(sprite + "-end");
    }

    public SapBulletType(){
        speed = 0f;
        despawnEffect = Fx.none;
        pierce = true;
        collides = false;
        hitSize = 0f;
        hittable = false;
        hitEffect = Fx.hitLiquid;
        status = StatusEffects.sapped;
        lightColor = Pal.sap;
        lightOpacity = 0.6f;
        statusDuration = 60f * 3f;
        impact = true;
    }

    @Override
    public void draw(Bullet b){
        if(b.data instanceof Position data){
            float x = Mathf.lerp(data.getX(), b.x, b.fin()), y = Mathf.lerp(data.getY(), b.y, b.fin());
            float scale = Math.min(width * b.fout(), b.dst(x, y) * 0.2f);
            float phase = data instanceof Healthc && sapStrength > 0f ? b.fin() * 2f % 1f : 0f;

            BeamRenderer.glow(x, y, b.x, b.y, scale * 14f, color, 0.32f * b.fout(), phase);
            Draw.color(color);
            Drawf.laser(laserRegion, laserEndRegion, laserEndRegion, b.x, b.y, x, y, scale, false);
            if(phase > 0f && Lod.l2){
                Draw.color(Color.white, Mathf.slope(phase) * Lod.alpha2);
                Fill.circle(Mathf.lerp(x, b.x, phase), Mathf.lerp(y, b.y, phase), scale * 2.8f);
            }

            Draw.reset();
            BeamRenderer.light(b.x, b.y, x, y, 15f * b.fout(), lightColor, lightOpacity * b.fout());
        }
    }

    @Override
    public void drawLight(Bullet b){

    }

    @Override
    protected float calculateRange(){
        return Math.max(length, maxRange);
    }

    @Override
    public void init(Bullet b){
        super.init(b);

        float len = Mathf.random(length, length + lengthRand);

        Healthc target = Damage.linecast(b, b.x, b.y, b.rotation(), len);
        b.data = target;

        if(target != null){
            float result = Math.max(Math.min(target.health(), damage), 0);

            if(b.owner instanceof Healthc h){
                h.heal(result * sapStrength);
            }
        }

        if(target instanceof Hitboxc hit){
            hit.collision(b, hit.x(), hit.y());
            b.collision(hit, hit.x(), hit.y());
        }else if(target instanceof Building tile){
            if(tile.collide(b)){
                tile.collision(b);
                hit(b, tile.x, tile.y);
            }
        }else{
            b.data = new Vec2().trns(b.rotation(), len).add(b.x, b.y);
        }
    }
}

package mindustry.entities.bullet;

import arc.graphics.g2d.*;
import mindustry.content.*;
import mindustry.gen.*;
import mindustry.graphics.*;

public class LaserBoltBulletType extends BasicBulletType{
    public float width = 2f, height = 7f;

    public LaserBoltBulletType(float speed, float damage){
        super(speed, damage);

        smokeEffect = Fx.hitLaser;
        hitEffect = Fx.hitLaser;
        despawnEffect = Fx.hitLaser;
        hittable = false;
        reflectable = false;
        laserBullet = true;
        lightColor = Pal.heal;
        lightOpacity = 0.6f;
    }

    public LaserBoltBulletType(){
        this(1f, 1f);
    }

    @Override
    public void draw(Bullet b){
        drawTrail(b);
        drawParts(b);
        Draw.color(backColor, 0.26f);
        Lines.stroke(width * 2.1f);
        Lines.lineAngleCenter(b.x, b.y, b.rotation(), height);
        Draw.color(backColor);
        Lines.stroke(width);
        Lines.lineAngleCenter(b.x, b.y, b.rotation(), height);
        Draw.color(frontColor);
        Lines.stroke(width * 0.56f);
        Lines.lineAngleCenter(b.x, b.y, b.rotation(), height * 0.88f);
        Draw.reset();
    }
}

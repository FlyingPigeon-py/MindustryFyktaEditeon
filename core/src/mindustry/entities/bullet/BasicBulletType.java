package mindustry.entities.bullet;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;

/** An extended BulletType for most ammo-based bullets shot from turrets and units. Draws 1-2 sprites that can spin or shrink. */
public class BasicBulletType extends BulletType{
    public Color backColor = Pal.bulletYellowBack, frontColor = Pal.bulletYellow;
    public Color mixColorFrom = new Color(1f, 1f, 1f, 0f), mixColorTo = new Color(1f, 1f, 1f, 0f);
    public float width = 5f, height = 7f;
    public float shrinkX = 0f, shrinkY = 0.5f;
    public Interp shrinkInterp = Interp.linear;
    public float spin = 0, rotationOffset = 0f;
    public String sprite;
    public @Nullable String backSprite;

    public TextureRegion backRegion;
    public TextureRegion frontRegion;

    public BasicBulletType(float speed, float damage, String bulletSprite){
        super(speed, damage);
        this.sprite = bulletSprite;
    }

    public BasicBulletType(float speed, float damage){
        this(speed, damage, "bullet");
    }

    /** For mods. */
    public BasicBulletType(){
        this(1f, 1f, "bullet");
    }

    @Override
    public void load(){
        super.load();

        backRegion = Core.atlas.find(backSprite == null ? (sprite + "-back") : backSprite);
        frontRegion = Core.atlas.find(sprite);
    }

    @Override
    public void draw(Bullet b){
        var kind = ProjectileVisual.kind(this);
        super.draw(b);
        float shrink = shrinkInterp.apply(b.fout());
        float height = this.height * ((1f - shrinkY) + shrinkY * shrink);
        float width = this.width * ((1f - shrinkX) + shrinkX * shrink);
        float offset = -90 + (spin != 0 ? Mathf.randomSeed(b.id, 360f) + b.time * spin : 0f) + rotationOffset;

        float altitude = kind == ProjectileVisual.shell ? 72f * b.fin() * b.fout() :
            kind == ProjectileVisual.bomb ? 14f * (1f - b.fin() * b.fin()) :
            this instanceof MissileBulletType ? 5f : 0f;
        if(!underwater && altitude > 0f){
            float z = Draw.z();
            Draw.z(Math.min(Layer.darkness, z - 1f));
            Drawf.shadow(b.x + Sun.x(altitude), b.y + Sun.y(altitude), Math.max(width, height) * 1.25f, 0.45f * Sun.alpha(altitude));
            Draw.z(z);
        }

        if(ProjectileRenderer.draw(b, this, kind, width, height)) return;

        if(Lod.l2 && (kind == ProjectileVisual.plasma || kind == ProjectileVisual.electric)){
            float radius = width * (0.58f + Mathf.absin(b.time, 2.2f, 0.09f));
            Draw.color(backColor, 0.6f);
            Lines.stroke(Math.max(width * 0.06f, 0.55f));
            for(int sign : Mathf.signs){
                Lines.arc(b.x, b.y, radius, 0.21f, b.id % 360 + b.time * 5f + sign * 90f, Lod.l1 ? 24 : 12);
            }
        }

        Color mix = Tmp.c1.set(mixColorFrom).lerp(mixColorTo, b.fin());

        Draw.mixcol(mix, mix.a);

        if(kind == ProjectileVisual.missile) Draw.z(Math.min(Draw.z(), Layer.bullet - 0.05f));
        if(backRegion.found()){
            Draw.color(backColor);
            Draw.rect(backRegion, b.x, b.y, width, height, b.rotation() + offset);
        }

        Draw.color(frontColor);
        Draw.rect(frontRegion, b.x, b.y, width, height, b.rotation() + offset);

        if(this instanceof FlakBulletType && b.fdata < 0f){
            Draw.mixcol();
            Draw.color(Pal.lightOrange, Color.white, Mathf.absin(b.time, 0.6f, 1f));
            Lines.stroke(0.65f);
            Lines.poly(b.x, b.y, 6, width * 0.72f, b.rotation() + b.time * 5f);
        }
        Draw.reset();
    }
}

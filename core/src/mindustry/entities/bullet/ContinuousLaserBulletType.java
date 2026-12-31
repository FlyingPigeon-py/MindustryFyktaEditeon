package mindustry.entities.bullet;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.graphics.*;

public class ContinuousLaserBulletType extends ContinuousBulletType{
    public float fadeTime = 16f;
    public float lightStroke = 40f;
    public int divisions = 13;
    public Color[] colors = {Color.valueOf("ec745855"), Color.valueOf("ec7458aa"), Color.valueOf("ff9c5a"), Color.white};
    public float strokeFrom = 2f, strokeTo = 0.5f, pointyScaling = 0.75f;
    public float backLength = 7f, frontLength = 35f;
    public float width = 9f, oscScl = 0.8f, oscMag = 1.5f;

    public ContinuousLaserBulletType(float damage){
        this.damage = damage;
    }

    public ContinuousLaserBulletType(){
    }

    {
        shake = 1f;
        largeHit = true;
        hitEffect = Fx.hitBeam;
        hitSize = 4;
        drawSize = 420f;
        lifetime = 16f;
        hitColor = colors[2];
        incendAmount = 1;
        incendSpread = 5;
        incendChance = 0.4f;
        lightColor = Color.orange;
        lightOpacity = 0.7f;
    }

    @Override
    public void draw(Bullet b){
        float fout = Mathf.clamp(b.time > b.lifetime - fadeTime ? 1f - (b.time - (lifetime - fadeTime)) / fadeTime : 1f);
        float realLength = Damage.findLength(b, length * fout, laserAbsorb, pierceCap);
        if(realLength <= 0f || fout <= 0f || colors.length == 0) return;

        float rot = b.rotation(), front = Math.min(frontLength, realLength);
        float beamWidth = (width + Mathf.absin(Time.time, oscScl, oscMag)) * fout;
        float x2 = b.x + Angles.trnsx(rot, realLength), y2 = b.y + Angles.trnsy(rot, realLength);
        Color tint = colors[Math.max(0, colors.length - 2)];
        BeamRenderer.glow(b.x, b.y, x2, y2, beamWidth * 2.6f, tint, 0.34f * fout, (Time.time + b.id % 18) % 18f / 18f);

        for(int i = 0; i < colors.length; i++){
            Draw.color(Tmp.c1.set(colors[i]).mul(1f + Mathf.absin(Time.time, 1f, 0.1f)));

            float colorFin = i / (float)Math.max(colors.length - 1, 1);
            float baseStroke = Mathf.lerp(strokeFrom, strokeTo, colorFin);
            float stroke = beamWidth * baseStroke;
            float ellipseLenScl = Mathf.lerp(1 - i / (float)(colors.length), 1f, pointyScaling);

            Lines.stroke(stroke);
            if(realLength > front) Lines.lineAngle(b.x, b.y, rot, realLength - front, false);

            //back ellipse
            Drawf.flameFront(b.x, b.y, divisions, rot + 180f, backLength, stroke / 2f);

            //front ellipse
            Tmp.v1.trnsExact(rot, realLength - front);
            Drawf.flameFront(b.x + Tmp.v1.x, b.y + Tmp.v1.y, divisions, rot, front * ellipseLenScl, stroke / 2f);
        }

        BeamRenderer.light(b.x, b.y, x2, y2, lightStroke * fout, heals() ? tint : lightColor, lightOpacity * fout);
        Draw.reset();
    }

    @Override
    public void drawLight(Bullet b){
        //no light drawn here
    }

    @Override
    public float currentLength(Bullet b){
        float fout = Mathf.clamp(b.time > b.lifetime - fadeTime ? 1f - (b.time - (lifetime - fadeTime)) / fadeTime : 1f);
        return length * fout;
    }
}

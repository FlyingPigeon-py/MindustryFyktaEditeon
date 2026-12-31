package mindustry.world.draw;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.world.*;

/** A rotor that takes in ingredients, speeds up, jerks back and brakes. */
public class DrawMixer extends DrawCycle{
    public TextureRegion region;
    public String suffix = "-rotator";
    /** Full turns per cycle. Negative values turn the other way. */
    public int turns = 2;
    public float jerk = 38f;
    public Color color = Color.white;
    /** Radius of the light around the rotor. */
    public float radius = 3.6f, swirlWidth = 0.8f;
    public float inputRange = 7f, inputSize = 1.2f, outputSize = 5.6f, ringTo = 9f;

    public DrawMixer(int turns, float radius, Color color){
        this.turns = turns;
        this.radius = radius;
        this.color = color;
    }

    public DrawMixer(){
    }

    protected float spin(float p){
        float full = Math.abs(turns) * 360f, angle;
        if(p < 0.72f){
            float t = p / 0.72f;
            angle = (t * t * 0.8f + t * 0.2f) * (full + jerk);
        }else if(p < 0.88f){
            angle = full + jerk - Interp.pow3Out.apply((p - 0.72f) / 0.16f) * jerk * 1.6f;
        }else{
            angle = full - jerk * 0.6f * (1f - Interp.pow2In.apply((p - 0.88f) / 0.12f));
        }
        return angle * Mathf.sign(turns);
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = build.progress(), x = build.x, y = build.y, angle = spin(p);
        Drawf.spinSprite(region, x, y, angle);

        if(!Lod.l1) return;
        float a = Lod.alpha1, out = out(build), z = Draw.z();
        Draw.z(Layer.block + 0.01f);

        if(w > 0.01f){
            float speed = p > 0.98f ? 0f : (spin(p + 0.01f) - angle) / (Math.abs(turns) * 3.6f * 2.6f);
            drawSwirl(x, y, radius, swirlWidth, 4, angle + 45f, speed, a * w, color);
            drawInputs(x, y, p, a * w, inputRange, inputSize, 0f, 0.36f);
        }
        drawRing(x, y, 8, 22.5f, out, a, radius, ringTo, color);
        drawSparks(build, out, a, 5, radius, ringTo + 1f, color);
        drawOutput(x, y, out, a, outputSize, color);

        Draw.reset();
        Draw.z(z);
    }

    @Override
    public void drawPlan(Block block, BuildPlan plan, Eachable<BuildPlan> list){
        Drawf.spinSprite(region, plan.drawx(), plan.drawy(), 0f);
    }

    @Override
    public TextureRegion[] icons(Block block){
        return new TextureRegion[]{region};
    }

    @Override
    public void load(Block block){
        super.load(block);
        region = Core.atlas.find(block.name + suffix);
    }
}

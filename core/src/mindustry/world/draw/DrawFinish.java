package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import mindustry.gen.*;
import mindustry.graphics.*;

/** Only the beginning and the end of a cycle, for blocks that already have an animation of their own. */
public class DrawFinish extends DrawCycle{
    public Color color = Color.white;
    public float size = 7f, inputRange = 10f, from = 3f, to = 12f;
    public int sides = 8;

    public DrawFinish(Color color){
        this.color = color;
    }

    public DrawFinish(){
    }

    @Override
    public void draw(Building build){
        if(!Lod.l1) return;
        float w = build.warmup(), p = build.progress(), a = Lod.alpha1, out = out(build), x = build.x, y = build.y, z = Draw.z();
        Draw.z(Layer.block + 0.02f);
        if(w > 0.01f) drawInputs(x, y, p, a * w, inputRange, 1.5f, 0.03f, 0.36f);
        drawRing(x, y, sides, 180f / sides, out, a, from, to, color);
        drawSparks(build, out, a, 6, from + 1f, to, color);
        drawOutput(x, y, out, a, size, color);
        Draw.reset();
        Draw.z(z);
    }
}

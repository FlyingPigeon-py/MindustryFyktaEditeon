package mindustry.world.draw;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;

/** An item falls into a liquid and slowly dissolves in it. */
public class DrawDissolve extends DrawCycle{
    public Color color = Color.white;
    public float radius = 3f, size = 2.1f;
    /** If larger than 0, the length of the visible cycle, for blocks that are too fast to follow. */
    public float period = 0f;

    public DrawDissolve(Color color, float radius, float size, float period){
        this.color = color;
        this.radius = radius;
        this.size = size;
        this.period = period;
    }

    public DrawDissolve(){
    }

    @Override
    public void draw(Building build){
        float w = build.warmup(), p = period > 0f ? (build.totalProgress() / period) % 1f : build.progress();
        if(!Lod.l1 || inputs.isEmpty() || (p <= 0f && w <= 0f)) return;
        float a = Lod.alpha1 * (period > 0f ? w : 1f), x = build.x, y = build.y;

        float land = Mathf.curve(p, 0f, 0.1f), left = 1f - Mathf.curve(p, 0.1f, 0.95f);
        //waves from the place where it landed
        for(int i = 0; i < 2; i++){
            float wave = Mathf.curve(p, 0.1f + i * 0.12f, 0.5f + i * 0.12f);
            if(wave > 0f && wave < 1f){
                Lines.stroke(0.8f * (1f - wave), color);
                Draw.alpha(a * w * (1f - wave));
                Lines.poly(x, y, 8, radius * wave, 22.5f);
            }
        }
        drawSwirl(x, y, radius * 0.8f, 0.6f, 3, build.totalProgress() * 3f, 0.75f, a * w * Mathf.clamp(left * 3f) * land, color);

        float r = size * (land < 1f ? 1.7f - 0.7f * land : (0.25f + 0.75f * left) * Mathf.clamp(left * 8f)) * Mathf.clamp(land * 3f);
        if(r > 0.05f){
            Item item = inputs.first();
            Draw.color(Tmp.c1.set(item.color).lerp(color, (1f - left) * 0.8f), a);
            Fill.poly(x, y, 6, r, build.totalProgress() * 1.5f);
            Draw.color(Tmp.c1.lerp(Color.white, 0.35f), a);
            Fill.poly(x, y, 6, r * 0.55f, build.totalProgress() * 1.5f);
        }
        Draw.reset();
    }
}

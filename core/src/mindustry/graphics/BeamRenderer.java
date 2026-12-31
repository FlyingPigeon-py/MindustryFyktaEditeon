package mindustry.graphics;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import mindustry.entities.*;

import static mindustry.Vars.*;

public class BeamRenderer{
    public static void rail(Effect.EffectContainer e){
        if(!(e.data instanceof Float length) || length <= 0f) return;

        float dx = Mathf.cosDeg(e.rotation), dy = Mathf.sinDeg(e.rotation);
        float x2 = e.x + dx * length, y2 = e.y + dy * length, fade = e.fout();
        glow(e.x, e.y, x2, y2, 7f, e.color, 0.45f * fade, Mathf.curve(e.fin(), 0f, 0.45f));
        light(e.x, e.y, x2, y2, 18f, e.color, 0.55f * fade);

        Draw.color(e.color, Color.white, fade);
        Lines.stroke(2.2f * fade * fade);
        Lines.line(e.x, e.y, x2, y2, false);

        float spacing = Math.max(28f, length / 16f);
        for(float d = spacing * 0.5f; d < length; d += spacing){
            float t = (e.fin() - 0.4f * d / length) / 0.6f;
            if(t <= 0f || t >= 1f) continue;

            float offset = 1.5f + t * 7f;
            Draw.color(e.color, Mathf.slope(t));
            for(int side : Mathf.signs){
                float x = e.x + dx * d - dy * offset * side;
                float y = e.y + dy * d + dx * offset * side;
                Drawf.tri(x, y, 1.6f * (1f - t), 6f, e.rotation + 160f * side);
            }
        }
    }

    public static void glow(float x, float y, float x2, float y2, float radius, Color color, float alpha, float phase){
        if(!renderer.enableEffects || radius <= 0f || alpha <= 0f) return;
        if(!renderer.enhanced.active()) alpha *= 0.65f;

        float dx = x2 - x, dy = y2 - y, len = Mathf.len(dx, dy);
        if(len < 0.01f) return;

        float nx = -dy * radius / len, ny = dx * radius / len;
        float core = Color.toFloatBits(color.r, color.g, color.b, alpha);
        float edge = Color.toFloatBits(color.r, color.g, color.b, 0f);
        Draw.blend(EnhancedRenderer.glowBlend);
        Fill.quad(x, y, core, x2, y2, core, x2 + nx, y2 + ny, edge, x + nx, y + ny, edge);
        Fill.quad(x, y, core, x - nx, y - ny, edge, x2 - nx, y2 - ny, edge, x2, y2, core);

        float reach = Math.min(Math.min(phase, 1f - phase) * len, radius * 2.8f);
        if(reach > 0.1f && Lod.l2){
            Draw.color(color, alpha * Lod.alpha2 * Mathf.clamp(reach / radius));
            Draw.rect("circle-shadow", x + dx * phase, y + dy * phase, reach * 2f, radius * 1.8f, Mathf.angleExact(dx, dy));
            Draw.color();
        }
        Draw.blend();
    }

    public static void light(float x, float y, float x2, float y2, float radius, Color color, float alpha){
        float dx = x2 - x, dy = y2 - y, len = Mathf.len(dx, dy);
        if(len < 0.01f || radius <= 0f || alpha <= 0f) return;
        float inset = Math.min(radius / len, 0.49f);
        Drawf.light(x + dx * inset, y + dy * inset, x2 - dx * inset, y2 - dy * inset, inset * len, color, alpha);
    }
}

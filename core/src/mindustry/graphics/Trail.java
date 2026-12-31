package mindustry.graphics;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;

public class Trail{
    public int length;

    protected FloatSeq points;
    protected float lastX = -1, lastY = -1, lastAngle = -1, counter = 0f, lastW = 0f;

    public Trail(int length){
        this.length = length;
        points = new FloatSeq((length + 1) * 3);
    }

    public Trail copy(){
        Trail out = new Trail(length);
        out.points.addAll(points);
        out.lastX = lastX;
        out.lastY = lastY;
        out.lastAngle = lastAngle;
        out.lastW = lastW;
        out.counter = counter;
        return out;
    }

    public float width(){
        return lastW;
    }

    public void clear(){
        points.clear();
        lastX = lastY = lastAngle = -1f;
        lastW = counter = 0f;
    }

    public int size(){
        return points.size/3;
    }

    public void drawCap(Color color, float width){
        if(points.size > 0){
            Draw.color(color);
            float[] items = points.items;
            int i = points.size - 3;
            float x1 = items[i], y1 = items[i + 1], w1 = items[i + 2], w = w1 * width / (points.size/3) * i/3f * 2f;
            if(w1 <= 0.001f) return;
            Draw.rect("hcircle", x1, y1, w, w, -Mathf.radDeg * lastAngle + 180f);
            Draw.reset();
        }
    }

    /** Draws a soft ribbon that fades out towards the end of the trail. Widths are half of the ribbon at the head and at the end. */
    public void drawPlume(Color color, float alpha, float head, float end){
        int count = size();
        if(count < 2 || alpha <= 0.004f) return;

        float[] items = points.items;
        float x = items[0], y = items[1];
        if(count >= length - 1){
            x = Mathf.lerp(x, items[3], counter);
            y = Mathf.lerp(y, items[4], counter);
        }
        int step = Lod.l1 ? 2 : 4;
        float px = 0f, py = 0f, from = Color.toFloatBits(color.r, color.g, color.b, 0f);
        boolean first = true;
        for(int i = step; ; i += step){
            boolean last = i >= count;
            float x2 = last ? lastX : items[i * 3], y2 = last ? lastY : items[i * 3 + 1], w2 = last ? lastW : items[i * 3 + 2];
            float dx = x2 - x, dy = y2 - y, len = Mathf.len(dx, dy);
            if(len > 0.001f){
                float t = last ? 1f : i / (float)count, width = Mathf.lerp(end, head, t) * w2 / len;
                float nx = -dy * width, ny = dx * width;
                if(first){
                    float w = end * w2 / len;
                    px = -dy * w;
                    py = dx * w;
                    first = false;
                }
                float to = Color.toFloatBits(color.r, color.g, color.b, alpha * t * (0.35f + 0.65f * t));
                Fill.quad(x - px, y - py, from, x + px, y + py, from, x2 + nx, y2 + ny, to, x2 - nx, y2 - ny, to);
                x = x2;
                y = y2;
                px = nx;
                py = ny;
                from = to;
            }
            if(last) break;
        }
    }

    public void drawLight(Color color, float radius, float opacity){
        if(points.size < 6) return;
        int i = Math.max(0, points.size - 12);
        Drawf.light(points.items[i], points.items[i + 1], lastX, lastY, radius, color, opacity);
    }

    public void draw(Color color, float width){
        if(points.size == 0) return;
        Draw.color(color);
        float[] items = points.items;
        float lastAngle = this.lastAngle;
        float size = width / (points.size / 3);

        for(int i = 0; i < points.size; i += 3){
            float x1 = items[i], y1 = items[i + 1], w1 = items[i + 2];
            float x2, y2, w2;

            //last position is always lastX/Y/W
            if(i < points.size - 3){
                x2 = items[i + 3];
                y2 = items[i + 4];
                w2 = items[i + 5];

                if(i == 0 && points.size >= (length - 1) * 3){
                    x1 = Mathf.lerp(x1, x2, counter);
                    y1 = Mathf.lerp(y1, y2, counter);
                    w1 = Mathf.lerp(w1, w2, counter);
                }
            }else{
                x2 = lastX;
                y2 = lastY;
                w2 = lastW;
            }

            float z2 = -Angles.angleRad(x1, y1, x2, y2);
            //end of the trail (i = 0) has the same angle as the next.
            float z1 = i == 0 ? z2 : lastAngle;
            if(w1 <= 0.001f || w2 <= 0.001f) continue;

            float
                cx = Mathf.sin(z1) * i/3f * size * w1,
                cy = Mathf.cos(z1) * i/3f * size * w1,
                nx = Mathf.sin(z2) * (i/3f + 1) * size * w2,
                ny = Mathf.cos(z2) * (i/3f + 1) * size * w2;

            Fill.quad(
                x1 - cx, y1 - cy,
                x1 + cx, y1 + cy,
                x2 + nx, y2 + ny,
                x2 - nx, y2 - ny
            );

            lastAngle = z2;
        }

        Draw.reset();
    }

    /** Removes the last point from the trail at intervals. */
    public void shorten(){
        int count = (int)(counter += Time.delta);
        counter -= count;

       if(count > 0 && points.size > 0){
           points.removeRange(0, Math.min(count * 3 - 1, points.size - 1));
       }
    }

    /** Adds a new point to the trail at intervals. */
    public void update(float x, float y){
        update(x, y, 1f);
    }

    /** Adds a new point to the trail at intervals. */
    public void update(float x, float y, float width){
        int count = (int)(counter += Time.delta);
        counter -= count;

        if(count > 0){
            int toRemove = points.size + (count - 1 - length) * 3;
            if(toRemove > 0 && points.size > 0){
                points.removeRange(0, Math.min(toRemove - 1, points.size - 1));
            }

            //if lastX is -1, this trail has never updated, so only add one point - there is nothing to interpolate with
            if(count == 1 || lastX == -1f){
                points.add(x, y, width);
            }else{
                for(int i = 0; i < count; i++){
                    float f = (i + 1f) / count;
                    points.add(Mathf.lerp(lastX, x, f), Mathf.lerp(lastY, y, f), Mathf.lerp(lastW, width, f));
                }
            }
        }

        //update last position regardless, so it joins at the origin
        lastAngle = -Angles.angleRad(x, y, lastX, lastY);
        lastX = x;
        lastY = y;
        lastW = width;
    }
}

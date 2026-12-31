package mindustry.ui;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.scene.style.*;
import arc.scene.ui.*;
import arc.util.*;
import mindustry.graphics.*;

/**
 * A single highlight that is shared by all buttons. It is drawn behind the content of the hovered button,
 * and slides over when the cursor moves to another one.
 * Buttons only need to use the drawables from this class in their style.
 */
public class Glide{
    /** Color of text and icons on top of a solid highlight. */
    public static final Color ink = Color.valueOf("17120a");

    private static final float leadSpeed = 34f, trailSpeed = 19f;

    /** Edges of the highlight and of the button it belongs to, relative to the screen. */
    private static final float[] current = new float[4], target = new float[4];
    /** 1 when a button is hovered, falls to 0 after that. */
    private static float alpha, press;
    private static long lastFrame = -1, hoverFrame = -10, pressFrame = -10;

    /** @return a background for a button that is hovered. The base is drawn below the highlight. */
    public static Drawable over(@Nullable Drawable base, @Nullable Drawable outline, Drawable shape, float opacity){
        return new GlideDrawable(base, outline, shape, opacity, 0f, true, false);
    }

    /** @return a background for a button that is pressed. */
    public static Drawable down(@Nullable Drawable base, @Nullable Drawable outline, Drawable shape, float opacity){
        return new GlideDrawable(base, outline, shape, opacity, 0f, true, true);
    }

    /** @return a background for a button that is not hovered. If it was the last one, the highlight fades to the specified opacity. */
    public static Drawable up(@Nullable Drawable base, @Nullable Drawable outline, Drawable shape, float opacity, float rest){
        return new GlideDrawable(base, outline, shape, opacity, rest, false, false);
    }

    /** Makes the icons of a button readable on top of a solid highlight. */
    public static void inkIcons(Button button){
        for(var e : button.getChildren()){
            if(e instanceof Image image){
                image.update(() -> image.setColor(Tmp.c1.set(image.color).lerp(button.isOver() || button.isPressed() ? ink : button.isChecked() ? Pal.accent : Color.white, Math.min(Core.graphics.getDeltaTime() * 22f, 1f))));
            }
        }
    }

    private static void update(){
        long frame = Core.graphics.getFrameId();
        if(frame == lastFrame) return;
        //nothing was drawn for a while, the old position has no meaning anymore
        if(frame - lastFrame > 20) alpha = 0f;
        lastFrame = frame;

        float delta = Math.min(Core.graphics.getDeltaTime(), 0.05f);
        boolean hovered = frame - hoverFrame <= 1;
        alpha = Mathf.approach(alpha, hovered ? 1f : 0f, delta / (hovered ? 0.07f : 0.28f));
        press = Mathf.approach(press, frame - pressFrame <= 1 ? 1f : 0f, delta / 0.12f);

        //the edge in the direction of movement is faster, which stretches the highlight
        for(int i = 0; i < 4; i++){
            boolean lead = (i >= 2) == (target[i] > current[i]);
            current[i] = Mathf.lerp(current[i], target[i], 1f - (float)Math.exp(-delta * (lead ? leadSpeed : trailSpeed)));
            if(Math.abs(current[i] - target[i]) < 0.3f) current[i] = target[i];
        }
    }

    private static class GlideDrawable extends BaseDrawable{
        final @Nullable Drawable base;
        final @Nullable Drawable outline;
        final Drawable shape;
        final float opacity, rest;
        final boolean active, pressed;

        GlideDrawable(@Nullable Drawable base, @Nullable Drawable outline, Drawable shape, float opacity, float rest, boolean active, boolean pressed){
            super(base == null ? Styles.none : base);
            this.base = base;
            this.outline = outline;
            this.shape = shape;
            this.opacity = opacity;
            this.rest = rest;
            this.active = active;
            this.pressed = pressed;
        }

        @Override
        public void draw(float x, float y, float width, float height){
            if(base != null) base.draw(x, y, width, height);

            update();

            //groups can move their content
            float dx = Draw.trans().val[Mat.M02], dy = Draw.trans().val[Mat.M12];
            float x1 = x + dx, y1 = y + dy, x2 = x1 + width, y2 = y1 + height;

            if(active){
                boolean changed = lastFrame - hoverFrame > 3 || Math.abs(x1 - target[0]) > 1f || Math.abs(y1 - target[1]) > 1f;
                //scrolling moves the buttons as well, that should not be heard
                if(changed && (Core.input.deltaX() != 0 || Core.input.deltaY() != 0)) UISounds.playHover();

                target[0] = x1;
                target[1] = y1;
                target[2] = x2;
                target[3] = y2;
                hoverFrame = lastFrame;
                if(pressed) pressFrame = lastFrame;

                if(alpha <= 0.02f){
                    //unfolds from the left side
                    System.arraycopy(target, 0, current, 0, 4);
                    current[2] = x1 + width * 0.35f;
                }
            }else if(Math.abs(x1 - target[0]) > 1f || Math.abs(y1 - target[1]) > 1f || Math.abs(x2 - target[2]) > 1f || Math.abs(y2 - target[3]) > 1f){
                return;
            }

            float amount = Mathf.lerp(rest, opacity, alpha);
            if(amount <= 0.001f) return;

            Color color = Draw.getColor();
            float r = color.r, g = color.g, b = color.b, a = color.a;
            float cx = current[0] - dx, cy = current[1] - dy, cw = current[2] - current[0], ch = current[3] - current[1];

            //while it moves, whatever is below has to stay readable
            float moving = Mathf.clamp((Math.abs(current[0] - target[0]) + Math.abs(current[1] - target[1])) / Math.max(ch, 1f));
            amount *= 1f - 0.45f * moving;

            if(outline != null){
                Draw.color(r, g, b, a * alpha);
                outline.draw(cx, cy, cw, ch);
            }

            Tmp.c2.set(Pal.accent).lerp(Color.white, press * 0.6f);
            Draw.color(Tmp.c2.r, Tmp.c2.g, Tmp.c2.b, a * amount);
            shape.draw(cx, cy, cw, ch);
            Draw.color(r, g, b, a);
        }
    }
}

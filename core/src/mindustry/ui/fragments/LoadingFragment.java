package mindustry.ui.fragments;

import arc.*;
import arc.func.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.input.*;
import arc.math.*;
import arc.scene.*;
import arc.scene.actions.*;
import arc.scene.event.*;
import arc.scene.ui.*;
import arc.scene.ui.layout.*;
import arc.util.*;
import mindustry.graphics.*;
import mindustry.ui.*;

public class LoadingFragment{
    private Table table;
    private TextButton button;
    private Meter meter;
    private Label nameLabel;
    private @Nullable Runnable cancelListener;
    private float progValue;

    public void build(Group parent){
        parent.fill(t -> {
            //rect must fill screen completely.
            t.rect((x, y, w, h) -> {
                float sw = Core.graphics.getWidth(), sh = Core.graphics.getHeight(), line = Scl.scl(2f);
                Draw.color(0.035f, 0.031f, 0.024f, 0.94f * t.color.a);
                Fill.crect(0, 0, sw, sh);
                //same corners as on the startup screen
                float pad = Scl.scl(26f), len = Scl.scl(44f);
                Draw.color(Pal.accent, 0.55f * t.color.a);
                for(int sx : Mathf.signs){
                    for(int sy : Mathf.signs){
                        float cx = sw / 2f + sx * (sw / 2f - pad), cy = sh / 2f + sy * (sh / 2f - pad);
                        Fill.crect(sx > 0 ? cx - len : cx, cy - line / 2f, len, line);
                        Fill.crect(cx - line / 2f, sy > 0 ? cy - len : cy, line, len);
                    }
                }
                Draw.color();
            });
            t.visible = false;
            t.touchable = Touchable.enabled;
            t.add().height(110f).row();
            nameLabel = t.add("@loading").pad(10f).style(Styles.outlineLabel).get();
            t.row();
            meter = t.add(new Meter()).pad(6f).size(500f, 18f).get();
            t.row();
            button = t.button("@cancel", () -> {
                if(cancelListener != null){
                    cancelListener.run();
                }
            }).pad(20).padTop(40f).size(250f, 70f).visible(false).get();
            button.keyDown(key -> {
                if(cancelListener != null && (key == KeyCode.back || key == KeyCode.escape)){
                    cancelListener.run();
                }
            });
            table = t;
        });
    }

    public void toFront(){
        table.toFront();
    }

    public void setProgress(Floatp progress){
        meter.value = 0f;
        meter.progress = progress;
    }

    public void snapProgress(){
        if(meter.progress != null) meter.value = Mathf.clamp(meter.progress.get());
    }

    public void setProgress(float progress){
        progValue = progress;
        showProgressBar();
    }

    public void showProgressBar(){
        if(meter.progress == null){
            setProgress(() -> progValue);
        }
    }

    public boolean showingProgress(){
        return meter.progress != null;
    }

    public void setButton(Runnable listener){
        button.visible = true;
        button.requestKeyboard();
        cancelListener = listener;
    }

    public void setText(String text){
        nameLabel.setText(text);
    }

    public void setText(String text, Color color){
        nameLabel.setText(text);
        nameLabel.setColor(color);
    }

    public void show(){
        show("@loading");
    }

    public void show(String text){
        button.visible = false;
        cancelListener = null;
        meter.progress = null;
        table.clearActions();
        table.touchable = Touchable.enabled;
        nameLabel.setColor(Color.white);
        nameLabel.setText(text);
        table.visible = true;
        table.color.a = 1f;
        table.toFront();
    }

    public boolean shown(){
        return table.visible;
    }

    public void hide(){
        table.clearActions();
        table.toFront();
        button.visible = false;
        table.touchable = Touchable.disabled;
        table.actions(Actions.fadeOut(0.5f), Actions.visible(false));

        if(Core.scene.getKeyboardFocus() == button){
            Core.scene.setKeyboardFocus(null);
        }
    }

    /** Shows how much was loaded, or a moving light if that is not known. */
    static class Meter extends Element{
        @Nullable Floatp progress;
        float value;

        @Override
        public void draw(){
            validate();
            if(progress == null){
                LoadRenderer.drawMeter(x, y, width, height, -1f, parentAlpha);
                return;
            }

            float target = progress.get();
            if(Float.isNaN(target) || Float.isInfinite(target)) target = 0f;
            value = Mathf.lerpDelta(value, Mathf.clamp(target), 0.15f);
            LoadRenderer.drawMeter(x, y, width, height, value, parentAlpha);

            Font font = Fonts.outline;
            font.setColor(1f, 1f, 1f, parentAlpha);
            font.draw((int)(value * 100f) + "%", x + width / 2f, y - Scl.scl(8f), Align.center);
            font.setColor(Color.white);
        }
    }
}

package mindustry.graphics;

import arc.*;
import arc.assets.*;
import arc.graphics.*;
import arc.graphics.Texture.*;
import arc.graphics.g2d.*;
import arc.graphics.g3d.*;
import arc.graphics.gl.*;
import arc.math.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.core.*;
import mindustry.graphics.g3d.*;

import static arc.Core.*;

/** Startup screen: the logo of an old amber display lights up while the game loads. */
public class LoadRenderer implements Disposable{
    private static final Color background = new Color(0.035f, 0.031f, 0.024f, 1f);
    private static final int maxLines = 24;

    private final HologramRenderer hologram = new HologramRenderer(true);
    private final Mesh planet = MeshBuilder.buildPlanetGrid(PlanetGrid.create(3), new Color(Pal.accent).mul(0.25f).a(1f), 1f);
    private final Camera3D cam = new Camera3D();
    private final TextureRegion logo = new TextureRegion(), logoPart = new TextureRegion();
    private final ObjectSet<String> loaded = new ObjectSet<>();
    private final Seq<String> lines = new Seq<>();

    private final long startTime = Time.millis();
    private long lastTime = startTime;
    private int lastCount = -1;
    private float shown, time;

    public LoadRenderer(){
        Texture texture = new Texture(files.internal("sprites/logo.png"));
        texture.setFilter(TextureFilter.linear);
        logo.set(texture);
        hologram.flash();
    }

    /** Has to be called when everything is loaded. */
    public void finish(){
        settings.put("loadtime", (int)Time.timeSinceMillis(startTime));
        dispose();
    }

    @Override
    public void dispose(){
        planet.dispose();
        logo.texture.dispose();
        hologram.dispose();
    }

    public void draw(){
        //frames are very uneven here, as they include the time it takes to load something
        float delta = Math.min(Time.timeSinceMillis(lastTime) / 1000f, 0.25f);
        lastTime = Time.millis();
        time += delta;
        //a few textures take as long as hundreds of sounds, so the time of the last launch is used as well
        float expected = Math.max(settings.getInt("loadtime", 7000), 1000);
        float progress = (assets.getProgress() + Math.min(Time.timeSinceMillis(startTime) / expected, 1f)) / 2f;
        shown = Math.max(shown, Mathf.lerp(shown, progress, 1f - (float)Math.exp(-delta * 12f)));
        updateLines();

        graphics.clear(background);
        hologram.begin();

        float w = graphics.getWidth(), h = graphics.getHeight(), s = Scl.scl(1f);
        Draw.proj(0, 0, w, h);
        Draw.color(background);
        Fill.crect(0, 0, w, h);
        Fill.light(w / 2f, h * 0.58f, 40, Math.max(w, h) * 0.55f, Tmp.c1.set(Pal.accent).a(0.07f), Tmp.c2.set(Pal.accent).a(0f));
        drawPlanet(w, h);

        float logow = Math.min(640f * s, w - 80f * s), logoh = logow * logo.height / logo.width;
        float x = w / 2f - logow / 2f, y = h * 0.58f - logoh / 2f;
        drawLogo(x, y, logow, logoh, s);

        float barh = 16f * s, bary = y - 92f * s;
        drawMeter(x, bary, logow, barh, shown, 1f);
        drawCorners(w, h, s);

        //this font is loaded before everything that takes long
        if(assets.isLoaded("outline")) drawText(w, h, s, x, bary, logow, barh);

        Draw.reset();
        Draw.flush();
        hologram.end();
    }

    /** Remembers what was loaded since the last frame. */
    private void updateLines(){
        if(assets.getLoadedAssets() == lastCount) return;
        lastCount = assets.getLoadedAssets();

        for(String name : assets.getAssetNames()){
            if(!loaded.add(name)) continue;
            String text = OS.username == null || OS.username.isEmpty() ? name : name.replace(OS.username, "<<host>>");
            text = text.replace("\\", "/").replace("/", "::").replace("[", "[[");
            if(text.length() > 46) text = "..." + text.substring(text.length() - 43);
            lines.add(text);
        }
        if(lines.size > maxLines) lines.removeRange(0, lines.size - maxLines - 1);
    }

    private void drawPlanet(float w, float h){
        if(Shaders.mesh == null) return;
        Draw.flush();

        float scale = (float)graphics.getBackBufferWidth() / Math.max(graphics.getWidth(), 1);
        int size = (int)(Math.min(w, h) * 1.1f * scale);
        if(size <= 0) return;

        Gl.viewport((int)(w / 2f * scale) - size / 2, (int)(h * 0.58f * scale) - size / 2, size, size);
        cam.position.set(Mathf.cos(time * 0.16f) * 2.5f, 0.9f, Mathf.sin(time * 0.16f) * 2.5f);
        cam.resize(size, size);
        cam.lookAt(0, 0, 0);
        cam.fov = 48f;
        cam.update();
        Shaders.mesh.bind();
        Shaders.mesh.setUniformMatrix4("u_proj", cam.combined.val);
        planet.render(Shaders.mesh, Gl.lines);
        Gl.viewport(0, 0, graphics.getBackBufferWidth(), graphics.getBackBufferHeight());
    }

    /** The part of the logo that was already loaded is lit. */
    private void drawLogo(float x, float y, float w, float h, float s){
        Draw.color(Pal.accent, 0.15f);
        Draw.rect(logo, x + w / 2f, y + h / 2f, w, h);

        float lit = w * shown;
        if(lit < 1f) return;
        logoPart.set(logo);
        logoPart.setU2(Mathf.lerp(logo.u, logo.u2, shown));
        Draw.color();
        Draw.rect(logoPart, x + lit / 2f, y + h / 2f, lit, h);

        //the beam that lights it
        float pulse = 0.75f + Mathf.absin(time * 60f, 4f, 0.25f), reach = 26f * s;
        float color = Tmp.c1.set(Pal.accent).a(0.4f * pulse).toFloatBits(), clear = Tmp.c1.a(0f).toFloatBits();
        float bottom = y - 14f * s, top = y + h + 14f * s, edge = x + lit;
        Fill.quad(edge - reach, bottom, clear, edge, bottom, color, edge, top, color, edge - reach, top, clear);
        Draw.color(Pal.accent, pulse);
        Fill.crect(edge - s, bottom, 2f * s, top - bottom);
        Draw.color();
    }

    private void drawCorners(float w, float h, float s){
        float pad = 26f * s, len = 44f * s, line = 2f * s;
        Draw.color(Pal.accent, 0.55f);
        for(int sx : Mathf.signs){
            for(int sy : Mathf.signs){
                float cx = w / 2f + sx * (w / 2f - pad), cy = h / 2f + sy * (h / 2f - pad);
                Fill.crect(sx > 0 ? cx - len : cx, cy - line / 2f, len, line);
                Fill.crect(cx - line / 2f, sy > 0 ? cy - len : cy, line, len);
            }
        }
        Draw.color();
    }

    private void drawText(float w, float h, float s, float x, float bary, float barw, float barh){
        Font font = assets.get("outline");
        font.getData().markupEnabled = true;

        float above = bary + barh + 26f * s;
        font.setColor(Pal.accent);
        String stage = stage();
        font.draw(bundle.get("startup." + stage, stage), x, above);
        font.setColor(Color.white);
        font.draw((int)(shown * 100f) + "%", x + barw, above, Align.right);

        float pad = 48f * s, row = 22f * s, bottom = pad + 8f * s, top = bary - 50f * s;
        int rows = Math.min((int)((top - bottom) / row), 9);
        if(rows <= 0) return;

        //what was loaded, the newest line is at the bottom
        font.setColor(Pal.accent);
        font.draw(Mathf.sin(time * 9f) > 0f ? "> _" : ">", pad, bottom);
        for(int i = 0; i < Math.min(rows - 1, lines.size); i++){
            font.setColor(Tmp.c1.set(Pal.accent).a(0.75f * (1f - i / (float)rows)));
            font.draw("> " + lines.get(lines.size - 1 - i), pad, bottom + (i + 1) * row);
        }

        if(w < 1000f * s) return;
        int mods = Vars.mods == null ? 0 : Vars.mods.list().size;
        info(font, w - pad, bottom, "mods", mods + "");
        info(font, w - pad, bottom + row, "memory", app.getJavaHeap() / 1024 / 1024 + " MB");
        info(font, w - pad, bottom + row * 2, "opengl", graphics.getGLVersion().majorVersion + "." + graphics.getGLVersion().minorVersion);
        info(font, w - pad, bottom + row * 3, "build", Version.build <= 0 ? "custom" : Version.buildString());
    }

    private void info(Font font, float right, float y, String name, String value){
        font.setColor(Tmp.c1.set(Pal.accent).a(0.45f));
        font.draw(bundle.get("startup." + name, name), right - Scl.scl(220f), y);
        font.setColor(Tmp.c1.set(Pal.accent).a(0.9f));
        font.draw(value, right, y, Align.right);
    }

    private static String stage(){
        AssetDescriptor<?> current = assets.getCurrentLoading();
        String name = current == null ? "" : current.fileName.toLowerCase();

        return
            name.contains("script") ? "scripts" :
            name.contains("content") ? "content" :
            name.contains("mod") ? "mods" :
            name.contains("msav") || name.contains("maps") ? "maps" :
            name.contains("ogg") || name.contains("mp3") ? "sounds" :
            name.contains("png") || name.contains("atls") ? "textures" :
            "system";
    }

    /**
     * Draws a row of cells that light up one after another.
     * @param progress from 0 to 1. If negative, a light moves through the cells instead.
     */
    public static void drawMeter(float x, float y, float width, float height, float progress, float alpha){
        float s = Scl.scl(1f), line = 2f * s, pad = 5f * s, gap = 4f * s;
        float ix = x + pad, iw = width - pad * 2f;
        int cells = Math.max((int)((iw + gap) / (13f * s)), 1);
        float cell = (iw + gap) / cells - gap;

        Draw.color(Pal.accent, 0.4f * alpha);
        Fill.crect(x, y - line, width, line);
        Fill.crect(x, y + height, width, line);
        Fill.crect(x, y, line, height);
        Fill.crect(x + width - line, y, line, height);

        for(int i = 0; i < cells; i++){
            float light;
            if(progress < 0f){
                float distance = Mathf.mod(Time.globalTime / 70f - i / (float)cells, 1f);
                light = Mathf.clamp(1f - distance * 3.5f);
            }else{
                light = Mathf.clamp(progress * cells - i);
            }
            Draw.color(Pal.accent, (0.1f + 0.9f * light) * alpha);
            Fill.crect(ix + i * (cell + gap), y + pad - line, cell, height - (pad - line) * 2f);
        }
        Draw.color();
    }
}

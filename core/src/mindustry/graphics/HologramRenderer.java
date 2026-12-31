package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.Texture.*;
import arc.graphics.g2d.*;
import arc.graphics.gl.*;
import arc.math.*;
import arc.scene.*;
import arc.scene.ui.*;
import arc.scene.ui.layout.*;
import arc.util.*;

import static mindustry.Vars.*;

/** Draws the interface into a separate buffer and displays it as a hologram on an old screen, with scan lines and interference. */
public class HologramRenderer implements Disposable{
    private static final int maxWaves = 4;
    /** Duration of a click wave, in seconds. */
    private static final float waveDuration = 0.3f;

    private @Nullable FrameBuffer buffer;
    private @Nullable Shader shader, persistence, blur;
    /** Previous frames, at half of the resolution. */
    private final FrameBuffer[] trails = new FrameBuffer[2];
    private int trail;
    /** Blurred light, at a quarter of the resolution. */
    private final FrameBuffer[] glows = new FrameBuffer[2];
    private boolean failed, drawing;

    /** x, y, progress, strength of every wave. */
    private final float[] waves = new float[maxWaves * 4];
    private final float[] waveUniforms = new float[maxWaves * 4];
    private int waveIndex;
    private float time, burst, flash, menu, strength, nextGlitch = 5f;

    /** If true, this is displayed before the interface is loaded. */
    private final boolean startup;

    public HologramRenderer(){
        this(false);
    }

    public HologramRenderer(boolean startup){
        this.startup = startup;
        if(startup) menu = strength = 1f;
    }

    /** Causes interference. The value should be between 0 and 1. */
    public void glitch(float amount){
        if(Core.settings.getBool("hologlitch")) burst = Math.max(burst, Math.min(amount, 1f));
    }

    /** Sends a wave through the interface from this position on the screen. */
    public void wave(float x, float y, float amount){
        int i = waveIndex++ % maxWaves * 4;
        waves[i] = x;
        waves[i + 1] = y;
        waves[i + 2] = 0f;
        waves[i + 3] = amount;
    }

    public void click(){
        wave(Core.input.mouseX(), Core.input.mouseY(), 0.55f);
        glitch(0.1f);
    }

    /** Turns the display on. */
    public void flash(){
        if(Core.settings.getBool("hologlitch", true)) flash = 1f;
    }

    public void opened(){
        flash();
        glitch(0.75f);
    }

    public void closed(){
        glitch(0.4f);
    }

    /** @return strength of the effect, 0 if it is disabled. */
    public static float setting(){
        return Core.settings.getInt("hologram", mobile ? 0 : 100) / 100f;
    }

    private void updateState(){
        float delta = Math.min(Core.graphics.getDeltaTime(), 0.1f);
        time = (time + delta) % 600f;
        burst = Mathf.lerp(burst, 0f, 1f - Mathf.pow(0.0006f, delta));
        if(burst < 0.004f) burst = 0f;
        flash = Math.max(flash - delta / 0.32f, 0f);

        for(int i = 0; i < maxWaves; i++){
            waves[i * 4 + 2] += delta / waveDuration;
            if(waves[i * 4 + 2] >= 1f) waves[i * 4 + 3] = 0f;
        }

        if(startup) return;

        boolean covered = state.isMenu();
        for(Element e : Core.scene.root.getChildren()){
            if(e instanceof Dialog && e.fillParent && e.visible) covered = true;
        }
        //precise work should not be disturbed too much
        boolean work = ui.editor != null && ui.editor.isShown() || ui.logic != null && ui.logic.isShown() || ui.picker != null && ui.picker.isShown();

        float speed = Math.min(delta * 9f, 1f);
        menu = Mathf.lerp(menu, covered && !work ? 1f : 0f, speed);
        strength = Mathf.lerp(strength, work ? 0.35f : covered ? 1f : 0.75f, speed);

        //weak signal from time to time
        if((nextGlitch -= delta) <= 0f){
            nextGlitch = covered ? Mathf.random(5f, 13f) : Mathf.random(14f, 30f);
            if(!work) glitch(covered ? Mathf.random(0.15f, 0.32f) : 0.13f);
        }
    }

    private static void checkSize(FrameBuffer[] buffers, int width, int height){
        for(int i = 0; i < buffers.length; i++){
            if(buffers[i] == null || buffers[i].getWidth() != width || buffers[i].getHeight() != height){
                if(buffers[i] != null) buffers[i].dispose();
                buffers[i] = new FrameBuffer(width, height);
                buffers[i].getTexture().setFilter(TextureFilter.linear);
                buffers[i].begin(Color.clear);
                buffers[i].end();
            }
        }
    }

    private void blur(Texture source, FrameBuffer target, float x, float y){
        target.begin();
        source.bind(0);
        blur.bind();
        blur.setUniformi("u_texture", 0);
        blur.setUniformf("u_step", x / target.getWidth(), y / target.getHeight());
        Draw.blit(blur);
        target.end();
    }

    /** Everything that is drawn after this belongs to the interface. */
    public void begin(){
        drawing = false;
        if(failed || setting() <= 0.001f || Core.graphics.getBackBufferWidth() < 2 || Core.graphics.getBackBufferHeight() < 2) return;

        try{
            if(shader == null) shader = new Shaders.LoadShader("ui/hologram", "screenspace");
            if(persistence == null) persistence = new Shaders.LoadShader("ui/persistence", "screenspace");
            if(buffer == null){
                //planets need depth
                buffer = new FrameBuffer(Core.graphics.getBackBufferWidth(), Core.graphics.getBackBufferHeight(), true);
                buffer.getTexture().setFilter(TextureFilter.linear);
            }
            if(buffer.resizeCheck(Core.graphics.getBackBufferWidth(), Core.graphics.getBackBufferHeight())){
                buffer.getTexture().setFilter(TextureFilter.linear);
            }
            if(blur == null) blur = new Shaders.LoadShader("ui/blur", "screenspace");
            int tw = Math.max(Core.graphics.getBackBufferWidth() / 2, 1), th = Math.max(Core.graphics.getBackBufferHeight() / 2, 1);
            checkSize(trails, tw, th);
            checkSize(glows, Math.max(tw / 2, 1), Math.max(th / 2, 1));
        }catch(Throwable t){
            Log.err("Failed to load the hologram effect, using the plain interface.", t);
            failed = true;
            return;
        }

        updateState();
        buffer.begin(Color.clear);
        Gl.clear(Gl.depthBufferBit);
        drawing = true;
    }

    /** Displays the interface. */
    public void end(){
        if(!drawing) return;
        drawing = false;
        Draw.flush();
        buffer.end();

        float amount = setting(), pixels = (float)Core.graphics.getBackBufferWidth() / Math.max(Core.graphics.getWidth(), 1);

        Gl.disable(Gl.depthTest);
        Gl.disable(Gl.blend);
        int previous = trail;
        trail = 1 - trail;
        trails[trail].begin();
        trails[previous].getTexture().bind(1);
        buffer.getTexture().bind(0);
        persistence.bind();
        persistence.setUniformi("u_texture", 0);
        persistence.setUniformi("u_previous", 1);
        persistence.setUniformf("u_decay", Mathf.pow(0.0015f, Math.min(Core.graphics.getDeltaTime(), 0.1f)));
        Draw.blit(persistence);
        trails[trail].end();

        blur(trails[trail].getTexture(), glows[0], 1f, 0f);
        blur(glows[0].getTexture(), glows[1], 0f, 1f);

        glows[1].getTexture().bind(2);
        trails[trail].getTexture().bind(1);
        buffer.getTexture().bind(0);
        shader.bind();
        shader.setUniformi("u_texture", 0);
        shader.setUniformi("u_trail", 1);
        shader.setUniformi("u_glow", 2);
        shader.setUniformf("u_resolution", buffer.getWidth(), buffer.getHeight());
        shader.setUniformf("u_time", time);
        shader.setUniformf("u_scale", Math.max(Scl.scl(1f) * pixels, 0.75f));
        shader.setUniformf("u_strength", strength * amount);
        shader.setUniformf("u_burst", burst * Math.min(amount, 1.25f));
        shader.setUniformf("u_menu", menu * Math.min(amount, 1f));
        shader.setUniformf("u_flash", flash * Math.min(amount, 1f));
        for(int i = 0; i < maxWaves; i++){
            waveUniforms[i * 4] = waves[i * 4] * pixels;
            waveUniforms[i * 4 + 1] = waves[i * 4 + 1] * pixels;
            waveUniforms[i * 4 + 2] = waves[i * 4 + 2];
            waveUniforms[i * 4 + 3] = waves[i * 4 + 3] * Math.min(amount, 1.25f);
        }
        shader.setUniform4fv("u_waves", waveUniforms, 0, waveUniforms.length);

        Gl.enable(Gl.blend);
        Gl.blendFunc(Gl.one, Gl.oneMinusSrcAlpha);
        Draw.blit(shader);
        Blending.normal.apply();
    }

    @Override
    public void dispose(){
        if(buffer != null) buffer.dispose();
        if(shader != null) shader.dispose();
        if(persistence != null) persistence.dispose();
        for(int i = 0; i < trails.length; i++){
            if(trails[i] != null) trails[i].dispose();
            trails[i] = null;
            if(glows[i] != null) glows[i].dispose();
            glows[i] = null;
        }
        if(blur != null) blur.dispose();
        persistence = blur = null;
        buffer = null;
        shader = null;
    }
}

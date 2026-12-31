package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.Texture.*;
import arc.graphics.g2d.*;
import arc.graphics.gl.*;
import arc.math.*;
import arc.util.*;
import mindustry.world.meta.*;

import static arc.Core.*;
import static mindustry.Vars.*;

/**
 * Optional HDR pipeline that wraps the normal world rendering:
 * <ol>
 *     <li>the world is drawn into a float buffer;</li>
 *     <li>below bullets, a surface pass adds relief, dynamic lights and cloud shadows;</li>
 *     <li>bullets and effects are captured separately, and give off a multi-scale bloom;</li>
 *     <li>the final pass applies distortion, tone mapping and color grading.</li>
 * </ol>
 * When disabled or unsupported, nothing here runs and rendering is unchanged.
 */
public class EnhancedRenderer{
    private static final int bloomLevels = 5, maxWaves = 24, lightScaling = 4, heatScaling = 8;
    /** Adds color without touching the alpha of the target. */
    public static final Blending glowBlend = new Blending(Gl.srcAlpha, Gl.one, Gl.zero, Gl.one);
    private static final Blending premultiplied = new Blending(Gl.one, Gl.oneMinusSrcAlpha), add = new Blending(Gl.one, Gl.one);

    public final ImpactRenderer impacts = new ImpactRenderer();
    public final BuildRenderer builds = new BuildRenderer();

    private final ResolutionScaler scaler = new ResolutionScaler();
    private long lastFrame;

    private boolean loaded, failed, active;
    private boolean lighting, distortion, grading, clouds;
    private float relief, scale = 1f;

    private HdrBuffer scene, lit, effects, light;
    private FrameBuffer heat;
    private final HdrBuffer[] mips = new HdrBuffer[bloomLevels];
    private Texture noise;

    private Shader surface, extract, down, up, composite, overlay;
    private Shader water, slag, cryofluid, tar, shield;

    private final float[] waves = new float[maxWaves * 4];

    /** @return whether the current frame is being drawn with the enhanced pipeline. */
    public boolean active(){
        return active;
    }

    /** @return width of the buffers the world is drawn to in this frame, which can be below the window size. */
    public int width(){
        return active ? Math.max((int)(graphics.getWidth() * scale), 2) : graphics.getWidth();
    }

    public int height(){
        return active ? Math.max((int)(graphics.getHeight() * scale), 2) : graphics.getHeight();
    }

    /** @return whether lights should be collected even when the map has no darkness. */
    public boolean lightsActive(){
        return active && lighting;
    }

    /** @return the enhanced version of a surface shader, or the original one. */
    public Shader surfaceShader(Shader original){
        if(!active) return original;
        if(original == Shaders.water) return water;
        if(original == Shaders.slag) return slag;
        if(original == Shaders.cryofluid) return cryofluid;
        if(original == Shaders.tar) return tar;
        return original;
    }

    public Shader shieldShader(){
        return active ? shield : Shaders.shield;
    }

    /** Reads settings and decides whether this frame uses the pipeline. Call before anything is drawn. */
    public void update(){
        boolean enabled = settings.getBool("enhancedgraphics", !mobile) && !failed && !renderer.pixelate && !disableUI;

        if(enabled && !loaded){
            load();
            enabled = !failed;
        }

        active = enabled;
        if(!active) return;

        updateScale();

        lighting = settings.getBool("enhancedlighting", true);
        distortion = settings.getBool("enhanceddistortion", true);
        grading = settings.getBool("enhancedgrading", true);
        clouds = settings.getBool("enhancedclouds", true);
        relief = settings.getInt("enhancedrelief", 100) / 100f;
    }

    private void updateScale(){
        float time = Time.timeSinceNanos(lastFrame) / 1000000f;
        lastFrame = Time.nanos();

        if(!settings.getBool("enhancedautoscale", true)){
            scaler.reset();
        }else if(time > 250f || !state.isPlaying()){
            //loading, a paused game or a hidden window say nothing about performance
            scaler.restart();
        }else{
            scaler.update(time, 1000f / Math.min(settings.getInt("fpscap", 240), 60));
        }

        //the manual setting is the upper limit
        scale = Mathf.clamp(settings.getInt("enhancedscale", 100) / 100f * scaler.scale(), 0.5f, 1f);
    }

    private void load(){
        try{
            if(gl30 == null) throw new IllegalStateException("OpenGL 3 is required");

            int w = width(), h = height();
            scene = new HdrBuffer(w, h);
            lit = new HdrBuffer(w, h);
            effects = new HdrBuffer(w, h);
            light = new HdrBuffer(w / lightScaling, h / lightScaling);
            heat = new FrameBuffer(w / heatScaling, h / heatScaling);
            for(int i = 0; i < bloomLevels; i++){
                mips[i] = new HdrBuffer(w >> (i + 1), h >> (i + 1));
            }

            noise = assets.get("sprites/noise.png", Texture.class);

            overlay = new ScreenShader("enhanced/effects");
            surface = new ScreenShader("enhanced/surface");
            extract = new ScreenShader("enhanced/bloomextract");
            down = new ScreenShader("enhanced/bloomdown");
            up = new ScreenShader("enhanced/bloomup");
            composite = new ScreenShader("enhanced/final");

            water = new Shaders.SurfaceShader("enhanced/water");
            slag = new Shaders.SurfaceShader("enhanced/slag");
            cryofluid = new Shaders.SurfaceShader("enhanced/cryofluid");
            tar = new Shaders.SurfaceShader("enhanced/tar");
            shield = new ShieldShader();
            builds.load();

            loaded = true;
        }catch(Throwable t){
            failed = true;
            Log.err("Enhanced graphics are not supported on this device, using standard rendering.", t);
        }
    }

    /** Starts capturing the world. */
    public void begin(Color clear){
        if(!active) return;

        int w = width(), h = height();
        scene.resize(w, h);
        lit.resize(w, h);
        effects.resize(w, h);
        light.resize(w / lightScaling, h / lightScaling);
        heat.resize(w / heatScaling, h / heatScaling);
        for(int i = 0; i < bloomLevels; i++){
            mips[i].resize(w >> (i + 1), h >> (i + 1));
        }

        scene.begin(Tmp.c1.set(clear).a(1f));
    }

    /** Adds the passes that happen in the middle of the scene. */
    public void queue(){
        if(!active) return;

        impacts.draw();
        builds.draw();
        Draw.draw(Layer.bullet - 0.03f, this::drawSurface);

        if(renderer.bloom != null){
            Draw.draw(Layer.bullet - 0.02f, () -> effects.begin(Color.clear));
            Draw.draw(Layer.effect + 0.02f, this::drawBloom);
        }
    }

    private void drawSurface(){
        if(lighting){
            light.begin(Color.clear);
            Draw.sort(false);
            Draw.blend(glowBlend);
            renderer.lights.drawGlow(state.rules.lighting ? 1f : 0.4f);
            impacts.drawLights();
            Draw.reset();
            Draw.blend();
            Draw.flush();
            Draw.sort(true);
            light.end();
        }

        scene.end();
        lit.begin(Color.black);

        boolean outdoors = (state.rules.env & Env.space) == 0 && (state.rules.env & Env.underwater) == 0;

        blit(scene.getTexture(), surface, Blending.disabled, s -> {
            camera(s);
            s.setUniformf("u_pixel", 1f / scene.getWidth(), 1f / scene.getHeight());
            s.setUniformf("u_mapsize", Math.max(world.width(), 1), Math.max(world.height(), 1));
            s.setUniformf("u_sun", Sun.lightX, Sun.lightY);
            s.setUniformf("u_zoom", scene.getWidth() / Core.camera.width);
            s.setUniformf("u_relief", relief);
            s.setUniformf("u_dynamic", lighting ? 1f : 0f);
            s.setUniformf("u_clouds", clouds && outdoors ? 0.17f : 0f);
            bind(s, "u_light", light.getTexture(), 1);
            bind(s, "u_noise", noise, 2);
            bind(s, "u_mask", renderer.blocks.getShadowBuffer().getTexture(), 3);
        });
    }

    private void drawBloom(){
        effects.end();

        blit(effects.getTexture(), overlay, premultiplied, s -> {});

        //the setting goes from 0 to 16, with 6 as the default
        float intensity = settings.getInt("bloomintensity", 6) / 6f;
        if(intensity > 0f){
            //the scene is still being drawn to, so it has to be unbound before it can be read
            lit.end();

            pass(mips[0], effects.getTexture(), extract, s -> {
                s.setUniformf("u_pixel", 0.5f / mips[0].getWidth(), 0.5f / mips[0].getHeight());
                bind(s, "u_scene", lit.getTexture(), 1);
            });

            for(int i = 1; i < bloomLevels; i++){
                var from = mips[i - 1];
                pass(mips[i], from.getTexture(), down, s -> s.setUniformf("u_pixel", 1f / from.getWidth(), 1f / from.getHeight()));
            }

            //a higher blur setting moves more of the glow into the wide levels
            float spread = Mathf.clamp(0.68f + settings.getInt("bloomblur", 2) * 0.035f, 0.6f, 1.1f);

            for(int i = bloomLevels - 1; i > 0; i--){
                var from = mips[i];
                mips[i - 1].begin();
                upsample(from, spread);
                mips[i - 1].end();
            }

            lit.begin();
            upsample(mips[0], intensity * 0.30f);
        }

        Blending.normal.apply();
    }

    private void upsample(HdrBuffer from, float strength){
        blit(from.getTexture(), up, add, s -> {
            s.setUniformf("u_pixel", 1f / from.getWidth(), 1f / from.getHeight());
            s.setUniformf("u_strength", strength);
        });
    }

    /** Finishes the frame and draws the result to whatever was bound before {@link #begin(Color)}. */
    public void end(){
        if(!active) return;

        boolean hot = distortion && impacts.hasHeat();
        if(hot){
            heat.begin(Color.clear);
            Draw.blend(glowBlend);
            impacts.drawHeat();
            Draw.reset();
            Draw.blend();
            Draw.flush();
            heat.end();
        }

        lit.end();

        int count = distortion ? impacts.fillWaves(waves, maxWaves) : 0;

        blit(lit.getTexture(), composite, Blending.disabled, s -> {
            camera(s);
            s.setUniformf("u_pixel", 1f / lit.getWidth(), 1f / lit.getHeight());
            s.setUniformf("u_grade", grading ? 1f : 0f);
            s.setUniformf("u_distort", distortion ? 1f : 0f);
            s.setUniformf("u_hot", hot ? 1f : 0f);
            s.setUniformf("u_flash", impacts.flash());
            s.setUniformi("u_wavecount", count);
            if(count > 0) s.setUniform4fv("u_waves", waves, 0, count * 4);
            bind(s, "u_heat", heat.getTexture(), 1);
            bind(s, "u_noise", noise, 2);
        });

        Blending.normal.apply();
    }

    private static void camera(Shader s){
        s.setUniformf("u_campos", Core.camera.position.x - Core.camera.width / 2f, Core.camera.position.y - Core.camera.height / 2f);
        s.setUniformf("u_resolution", Core.camera.width, Core.camera.height);
        s.setUniformf("u_time", Time.time);
    }

    private static void bind(Shader s, String name, Texture texture, int unit){
        texture.bind(unit);
        s.setUniformi(name, unit);
        Gl.activeTexture(Gl.texture0);
    }

    private static void pass(FrameBuffer target, Texture texture, Shader shader, arc.func.Cons<Shader> uniforms){
        target.begin();
        blit(texture, shader, Blending.disabled, uniforms);
        target.end();
    }

    private static void blit(Texture texture, Shader shader, Blending blending, arc.func.Cons<Shader> uniforms){
        Draw.flush();
        blending.apply();
        shader.bind();
        uniforms.get(shader);
        Draw.blit(texture, shader);
    }

    static class ScreenShader extends Shaders.LoadShader{
        ScreenShader(String frag){
            super(frag, "screenspace");
        }
    }

    static class ShieldShader extends ScreenShader{
        ShieldShader(){
            super("enhanced/shield");
        }

        @Override
        public void apply(){
            setUniformf("u_time", Time.time);
            setUniformf("u_offset", Core.camera.position.x - Core.camera.width / 2f, Core.camera.position.y - Core.camera.height / 2f);
            setUniformf("u_texsize", Core.camera.width, Core.camera.height);
            setUniformf("u_invsize", 1f / Core.camera.width, 1f / Core.camera.height);
        }
    }
}

package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.graphics.gl.*;
import arc.util.*;

/**
 * Sprite batch that draws from several atlas pages at once.
 * The standard batch has to start a new draw call every time the page changes, which happens every few sprites when there are many units.
 * Here, all pages stay bound, and the page of a sprite is stored in its U coordinate: {@code u + page * 2}.
 * Textures outside the atlas and custom shaders use the standard path.
 */
public class AtlasBatch extends SpriteBatch{
    private static final int maxPages = 8;

    private final Shader pageShader;
    private final Texture[] pages = new Texture[maxPages];
    private final float[] sprite = new float[SPRITE_SIZE];
    private int pageCount;
    /** Whether the vertices waiting to be drawn have a page in their coordinates. */
    private boolean paged;
    /** Whether the samplers have to be assigned again, because the number of pages is different. */
    private boolean pagesChanged = true;

    protected AtlasBatch(){
        pageShader = createPageShader();
    }

    /** @return a batch that supports multiple pages, or the standard one if the device can't use it. */
    public static SpriteBatch create(){
        if(Core.gl30 != null){
            try{
                return new AtlasBatch();
            }catch(Throwable t){
                Log.err("Multi-page batching is not supported on this device, using the standard batch.", t);
            }
        }
        return new SpriteBatch();
    }

    /** @return index of the atlas page, or -1 if this texture has to be drawn separately. */
    protected int page(Texture texture){
        if(customShader != null) return -1;
        for(int i = 0; i < pageCount; i++){
            if(pages[i] == texture) return i;
        }
        return -1;
    }

    /** Pages can only change while nothing is waiting to be drawn. They get replaced while the game loads, so their amount says nothing. */
    private void updatePages(){
        int count = 0;
        boolean changed = false;

        if(Core.atlas != null){
            for(Texture texture : Core.atlas.getTextures()){
                if(count == maxPages) break;
                if(pages[count] != texture){
                    pages[count] = texture;
                    changed = true;
                }
                count++;
            }
        }

        if(!changed && count == pageCount) return;

        for(int i = count; i < maxPages; i++){
            pages[i] = null;
        }
        pageCount = count;
        pagesChanged = true;
    }

    private void setPaged(boolean value){
        if(paged == value) return;
        flush();
        paged = value;
        //forces the standard path to switch to its texture again
        lastTexture = null;
    }

    @Override
    protected void drawSuper(Texture texture, float[] vertices, int offset, int count){
        int page = page(texture);
        setPaged(page >= 0);

        if(page < 0){
            super.drawSuper(texture, vertices, offset, count);
            return;
        }

        float shift = page * 2f;
        while(count > 0){
            if(idx == buffer.capacity()) flush();

            int length = Math.min(buffer.capacity() - idx, count), start = buffer.position();
            buffer.put(vertices, offset, length);
            if(page > 0){
                for(int i = 3; i < length; i += VERTEX_SIZE){
                    buffer.put(start + i, vertices[offset + i] + shift);
                }
            }

            idx += length;
            offset += length;
            count -= length;
        }
    }

    @Override
    protected void drawSuper(TextureRegion region, float x, float y, float originX, float originY, float width, float height, float rotation){
        int page = page(region.texture);
        if(page < 0){
            setPaged(false);
            super.drawSuper(region, x, y, originX, originY, width, height, rotation);
        }else{
            constructVertices(sprite, 0, region, x, y, originX, originY, width, height, rotation);
            drawSuper(region.texture, sprite, 0, SPRITE_SIZE);
        }
    }

    @Override
    protected void flush(){
        boolean outer = !flushing;
        if(outer){
            flushing = true;
            flushRequests();
            flushing = false;
        }

        if(idx > 0){
            if(paged){
                flushPages();
            }else{
                super.flush();
            }
        }

        if(outer) updatePages();
    }

    private void flushPages(){
        pageShader.bind();
        combinedMatrix.set(projectionMatrix).mul(transformMatrix);
        pageShader.setUniformMatrix4("u_projTrans", combinedMatrix);

        if(pagesChanged){
            pagesChanged = false;
            for(int i = 0; i < maxPages; i++){
                //samplers without a page can't be left on an empty unit, some drivers complain about it
                pageShader.setUniformi("u_page" + i, i < pageCount ? i : 0);
            }
        }

        Gl.depthMask(false);
        blending.apply();

        //the first unit goes last, because everything else expects it to be active
        for(int i = pageCount - 1; i >= 0; i--){
            pages[i].bind(i);
        }

        int count = idx / SPRITE_SIZE * 6;

        //marks the vertices as dirty, so they get uploaded again
        mesh.getVerticesBuffer();
        buffer.position(0);
        buffer.limit(idx);

        mesh.render(pageShader, Gl.triangles, 0, count);

        buffer.limit(buffer.capacity());
        buffer.position(0);
        idx = 0;
    }

    @Override
    public void dispose(){
        super.dispose();
        pageShader.dispose();
    }

    private static Shader createPageShader(){
        StringBuilder uniforms = new StringBuilder(), samples = new StringBuilder();
        for(int i = 0; i < maxPages; i++){
            uniforms.append("uniform highp sampler2D u_page").append(i).append(";\n");
            samples.append(i == 0 ? "  if" : "  else if").append("(page < ").append(i).append(".5) c = textureGrad(u_page").append(i).append(", uv, dx, dy);\n");
        }

        return new Shader(
        """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        attribute vec4 a_mix_color;
        uniform mat4 u_projTrans;
        varying vec4 v_color;
        varying vec4 v_mix_color;
        varying vec2 v_texCoords;

        void main(){
          v_color = a_color;
          v_color.a = v_color.a * (255.0/254.0);
          v_mix_color = a_mix_color;
          v_mix_color.a *= (255.0/254.0);
          v_texCoords = a_texCoord0;
          gl_Position = u_projTrans * a_position;
        }
        """,
        """
        varying lowp vec4 v_color;
        varying lowp vec4 v_mix_color;
        varying highp vec2 v_texCoords;
        """ + uniforms + """

        void main(){
          highp float page = floor((v_texCoords.x + 0.5) * 0.5);
          highp vec2 uv = vec2(v_texCoords.x - page * 2.0, v_texCoords.y);
          //derivatives have to be taken outside of the branches
          highp vec2 dx = dFdx(v_texCoords), dy = dFdy(v_texCoords);
          vec4 c = vec4(0.0);
        """ + samples + """
          gl_FragColor = v_color * mix(c, vec4(v_mix_color.rgb, c.a), v_mix_color.a);
        }
        """);
    }
}

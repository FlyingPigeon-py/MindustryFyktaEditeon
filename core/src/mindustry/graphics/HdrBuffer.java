package mindustry.graphics;

import arc.graphics.*;
import arc.graphics.Texture.*;
import arc.graphics.gl.*;

/** A frame buffer with 16-bit float channels, so colors brighter than white are kept instead of being clamped. Requires OpenGL 3. */
public class HdrBuffer extends FrameBuffer{
    private static final int rgba16f = 0x881A, halfFloat = 0x140B;

    public HdrBuffer(int width, int height){
        super(builder(width, height));
        getTexture().setFilter(TextureFilter.linear, TextureFilter.linear);
    }

    private static FrameBufferBuilder builder(int width, int height){
        var builder = new FrameBufferBuilder(Math.max(width, 2), Math.max(height, 2));
        builder.addColorTextureAttachment(rgba16f, Gl.rgba, halfFloat);
        return builder;
    }

    @Override
    public void resize(int width, int height){
        width = Math.max(width, 2);
        height = Math.max(height, 2);

        if(width == getWidth() && height == getHeight()) return;

        dispose();
        textureAttachments.clear();
        framebufferHandle = 0;
        bufferBuilder = builder(width, height);
        build();
    }
}

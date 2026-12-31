package mindustry.graphics;

import arc.*;
import arc.files.*;
import arc.graphics.*;
import arc.graphics.Texture.*;
import arc.graphics.g2d.*;
import arc.graphics.g2d.TextureAtlas.*;
import arc.util.*;

import static mindustry.Vars.*;

/** Loads the high resolution version of the sprite atlas, in which most sprites have more pixels, but take up the same space in the world. */
public class HdTextures{
    private static final String folder = "sprites/hd/", standard = "sprites/sprites.aatls", small = "sprites/fallback/sprites.aatls";
    private static final int requiredSize = 8192, mipLevels = 2, textureMaxLevel = 0x813D;

    private static boolean active;

    public static boolean active(){
        return active;
    }

    /** @return the atlas to load. Settings are needed for this decision, but usually get loaded later on. */
    public static String select(){
        active = false;
        if(maxTextureSize < 4096) return small;

        try{
            Core.settings.load();
            active = Core.settings.getBool("hdtextures", !mobile) && maxTextureSize >= requiredSize && Core.gl30 != null
                && Core.files.internal(folder + "sprites.aatls").exists() && Core.files.internal(folder + "scales.txt").exists();
        }catch(Throwable t){
            Log.err("Failed to select HD textures.", t);
        }

        return active ? folder + "sprites.aatls" : standard;
    }

    /** Applies the resolution of each sprite after the atlas is loaded. */
    public static TextureAtlas prepare(TextureAtlas atlas){
        if(!active) return atlas;

        var regions = atlas.getRegionMap();
        for(String line : Core.files.internal(folder + "scales.txt").readString().split("\n")){
            int split = line.indexOf(' ');
            if(split == -1) continue;
            AtlasRegion region = regions.get(line.substring(split + 1).trim());
            if(region != null) region.scale = 1f / Integer.parseInt(line.substring(0, split));
        }

        for(Texture texture : atlas.getTextures()){
            filter(texture, true);
        }

        return atlas;
    }

    /** Replaces the atlas with the standard one. Mods assemble a new atlas out of all sprites, which is not possible at a high resolution. */
    public static void disable(){
        if(!active) return;
        Log.info("HD textures are not available together with mods that add sprites, using standard ones.");

        active = false;
        Core.atlas.dispose();
        Core.atlas = new TextureAtlas(Core.files.internal(standard));
        Core.atlas.setErrorRegion("error");
    }

    /** Changes the filtering of an atlas page. High resolution pages use mipmaps, as they would flicker when zoomed out. */
    public static void filter(Texture texture, boolean linear){
        if(active && linear){
            texture.bind();
            //sprites are too close to each other for smaller levels
            Gl.texParameteri(Gl.texture2d, textureMaxLevel, mipLevels);
            Gl.generateMipmap(Gl.texture2d);
            texture.setFilter(TextureFilter.mipMapLinearLinear, TextureFilter.linear);
        }else{
            TextureFilter filter = linear ? TextureFilter.linear : TextureFilter.nearest;
            texture.setFilter(filter, filter);
        }
    }

    /** Splits a region into tiles with a size in standard pixels, keeping its scale. */
    public static TextureRegion[][] split(TextureRegion region, int width, int height){
        int factor = Math.max(Math.round(1f / region.scale), 1);
        var result = region.split(width * factor, height * factor);
        if(result != null){
            for(var array : result){
                for(var part : array){
                    part.scale = region.scale;
                }
            }
        }
        return result;
    }
}

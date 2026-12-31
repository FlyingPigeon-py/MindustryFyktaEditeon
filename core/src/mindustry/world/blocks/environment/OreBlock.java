package mindustry.world.blocks.environment;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.annotations.Annotations.*;
import mindustry.graphics.*;
import mindustry.graphics.MultiPacker.*;
import mindustry.type.*;
import mindustry.world.*;

import static mindustry.Vars.*;

/**An overlay ore for a specific item type.*/
public class OreBlock extends OverlayFloor{
    /** Large sprites, from the edges of a vein to its center; null if there are none. */
    protected @Nullable TextureRegion[] veins;

    public OreBlock(String name, Item ore){
        super(name);
        this.localizedName = ore.localizedName;
        this.itemDrop = ore;
        this.variants = 3;
        this.mapColor.set(ore.color);
        this.useColor = true;
    }

    public OreBlock(Item ore){
        this("ore-" + ore.name, ore);
    }

    @Override
    public void load(){
        super.load();

        veins = null;
        if(!headless && Core.atlas.has(name + "-vein11")){
            veins = new TextureRegion[11];
            for(int i = 0; i < veins.length; i++) veins[i] = Core.atlas.find(name + "-vein" + (i + 1));
        }
    }

    @Override
    public void drawBase(Tile tile){
        if(veins == null || !TerrainRenderer.active()){
            super.drawBase(tile);
            return;
        }

        int same = 0;
        for(int i = 0; i < 8; i++){
            Tile other = world.tile(tile.x + Geometry.d8[i].x, tile.y + Geometry.d8[i].y);
            if(other != null && other.overlay() == this) same++;
        }

        //veins are richer towards their center
        int start = same <= 3 ? 0 : same <= 6 ? 3 : 7, count = same <= 3 ? 3 : 4;
        Draw.rect(veins[start + Mathf.randomSeed(tile.pos(), 0, count - 1)], tile.worldx() + Mathf.randomSeedRange(tile.pos() + 1, 1f), tile.worldy() + Mathf.randomSeedRange(tile.pos() + 2, 1f));
    }

    /** For mod use only!*/
    public OreBlock(String name){
        super(name);
        this.useColor = true;
        variants = 3;
    }

    public void setup(Item ore){
        this.localizedName = ore.localizedName + (wallOre ? " " + Core.bundle.get("wallore") : "");
        this.itemDrop = ore;
        this.mapColor.set(ore.color);
    }

    public static Pixmap withShadow(PixmapRegion base){
        Pixmap image = new Pixmap(base.width, base.height);
        float height = Math.max(0f, base.width / (float)tilesize - 1f);
        int dx = Math.round(Sun.x(height)), dy = Math.round(-Sun.y(height));

        for(int x = 0; x < base.width; x++){
            for(int y = 0; y < base.height; y++){
                image.set(x + dx, y + dy, Math.round(base.getA(x, y) * 0.3f));
            }
        }

        image.draw(base, true);
        return image;
    }

    @Override
    @OverrideCallSuper
    public void createIcons(MultiPacker packer){
        for(int i = 0; i < variants; i++){
            //use name (e.g. "ore-copper1"), fallback to "copper1" as per the old naming system
            PixmapRegion base = Core.atlas.has(name + (i + 1)) ?
                packer.get(name + (i + 1)) :
                packer.get(itemDrop.name + (i + 1));

            Pixmap image = withShadow(base);

            packer.add(PageType.environment, name + (i + 1), image);

            if(i == 0){
                packer.add(PageType.main, "block-" + name + "-full", image);
            }

            image.dispose();
        }
    }

    @Override
    public void init(){
        super.init();

        if(itemDrop != null){
            setup(itemDrop);
        }else{
            throw new IllegalArgumentException(name + " must have an item drop!");
        }
    }

    @Override
    public String getDisplayName(Tile tile){
        return itemDrop.localizedName;
    }
}

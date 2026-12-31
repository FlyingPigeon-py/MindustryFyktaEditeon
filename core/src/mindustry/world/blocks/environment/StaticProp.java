package mindustry.world.blocks.environment;

import arc.graphics.g2d.*;
import arc.math.*;
import mindustry.graphics.*;
import mindustry.world.*;

public class StaticProp extends Prop{

    public StaticProp(String name){
        super(name);
        drawDynamic = false;
        drawCached = true;
    }

    @Override
    public boolean displayShadow(Tile tile){
        return isModded() && super.displayShadow(tile);
    }

    @Override
    public void drawBaseCached(Tile tile){
        if(isVanilla() && hasShadow){
            TextureRegion sprite = variants == 0 ? region : variantRegions[Mathf.randomSeed(tile.pos(), 0, variantRegions.length - 1)];
            Drawf.sunShadow(sprite, tile.drawx(), tile.drawy(), 0f, Sun.boulderHeight);
        }
        super.drawBaseCached(tile);
    }
}

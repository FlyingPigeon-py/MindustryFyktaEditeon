package mindustry.world.blocks.environment;

import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.annotations.Annotations.*;
import mindustry.graphics.*;
import mindustry.world.*;

import static mindustry.Vars.*;

public class TreeBlock extends Block{
    public float shadowOffset = -8f;
    public @Load("@-shadow") TextureRegion shadow;

    public TreeBlock(String name){
        super(name);
        solid = true;
        clipSize = 90;
        customShadow = true;
    }

    @Override
    public void drawBase(Tile tile){

        float
        x = tile.worldx(), y = tile.worldy(),
        rot = Mathf.randomSeed(tile.pos(), 0, 4) * 90 + Mathf.sin(Time.time + x, 50f, 0.5f) + Mathf.sin(Time.time - y, 65f, 0.9f) + Mathf.sin(Time.time + y - x, 85f, 0.9f),
        height = Math.abs(shadowOffset) * 1.4f;

        int index = variants == 0 ? 0 : Mathf.randomSeed(tile.pos(), 0, variantRegions.length - 1);
        TextureRegion reg = variants == 0 ? region : variantRegions[index];
        TextureRegion shad = isVanilla() ? reg : variants == 0 ? customShadowRegion : variantShadowRegions[index];
        Vec2 push = renderer.flyby.push(x, y).scl(2.6f);

        if(shad.found()){
            Draw.z(Layer.power - 1);
            Draw.color(0f, 0f, 0f, (isVanilla() ? Pal.shadow.a : 1f) * Sun.alpha(height));
            drawTree(shad, x, y, rot, push.x + Sun.x(height), push.y + Sun.y(height));
            Draw.color();
        }

        Draw.z(Layer.power + 1);
        drawTree(reg, x, y, rot, push.x, push.y);
    }

    private void drawTree(TextureRegion reg, float x, float y, float rot, float px, float py){
        float scl = 30f, mag = 0.2f;
        Draw.rectv(reg, x, y, reg.width * reg.scl(), reg.height * reg.scl(), rot, vec -> vec.add(
        Mathf.sin(vec.y*3 + Time.time, scl, mag) + Mathf.sin(vec.x*3 - Time.time, 70, 0.8f) + px,
        Mathf.cos(vec.x*3 + Time.time + 8, scl + 6f, mag * 1.1f) + Mathf.sin(vec.y*3 - Time.time, 50, 0.2f) + py
        ));
    }

    @Override
    public void drawShadow(Tile tile){}
}

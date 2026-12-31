package mindustry.world.blocks.production;

import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.world.*;
import mindustry.world.meta.*;

public class Incinerator extends Block{
    public Effect effect = Fx.fuelburn;
    public Color flameColor = Color.valueOf("ffad9d");

    public Incinerator(String name){
        super(name);
        hasPower = true;
        hasLiquids = true;
        update = true;
        solid = true;
    }

    public class IncineratorBuild extends Building{
        public float heat;
        /** The item that is burning right now, and how much of it is left. Only used for visuals. */
        public transient @Nullable Item burning;
        public transient float burn;

        @Override
        public void updateTile(){
            heat = Mathf.approachDelta(heat, efficiency, 0.04f);
            burn = Mathf.approachDelta(burn, 0f, 1f / 16f);
        }

        @Override
        public BlockStatus status(){
            return !enabled ? BlockStatus.logicDisable : heat > 0.5f ? BlockStatus.active : BlockStatus.noInput;
        }

        @Override
        public void draw(){
            super.draw();

            if(heat > 0f){
                float g = 0.3f;
                float r = 0.06f;

                Draw.alpha(((1f - g) + Mathf.absin(Time.time, 8f, g) + Mathf.random(r) - r) * heat);

                Draw.tint(flameColor);
                //flares up with every item
                float flare = burn * (1f - burn) * 4f;
                Fill.poly(x, y, 8, 1.7f + flare * 0.9f, 22.5f);
                Draw.color(1f, 1f, 1f, heat);
                Fill.poly(x, y, 8, 0.9f + flare * 0.5f, 22.5f);

                if(Lod.l1 && burn > 0f && burning != null){
                    float size = 4.5f * Interp.pow2Out.apply(burn);
                    Draw.color(Tmp.c1.set(Color.white).lerp(flameColor, 1f - burn), Lod.alpha1);
                    Draw.rect(burning.fullIcon, x, y, size, size, (1f - burn) * 120f);
                    Lines.stroke(burn, flameColor);
                    Draw.alpha(Lod.alpha1 * burn);
                    Lines.poly(x, y, 8, 1.8f + 2.4f * Interp.pow3Out.apply(1f - burn), 22.5f);
                }

                Draw.color();
            }
        }

        @Override
        public void handleItem(Building source, Item item){
            if(burn <= 0f){
                burning = item;
                burn = 1f;
            }
            if(Mathf.chance(0.1)){
                effect.at(x, y);
            }
        }

        @Override
        public boolean acceptItem(Building source, Item item){
            return heat > 0.5f && enabled;
        }

        @Override
        public void handleLiquid(Building source, Liquid liquid, float amount){
            if(Mathf.chance(0.02)){
                effect.at(x, y);
            }
        }

        @Override
        public boolean acceptLiquid(Building source, Liquid liquid){
            return heat > 0.5f && liquid.incinerable && enabled;
        }
    }
}

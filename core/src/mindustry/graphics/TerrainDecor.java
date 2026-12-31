package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import mindustry.content.*;
import mindustry.world.*;
import mindustry.world.blocks.environment.*;

import static mindustry.Vars.*;

/**
 * Small things that grow or lie on the ground. They are only visual, and part of the cached floor.
 * <br>
 * Everything depends on the position alone, so the same map always looks the same.
 */
class TerrainDecor{
    /** Kinds of tinting. */
    private static final int none = 0, floorColor = 1;

    private final FloorRenderer floors;
    private final ObjectMap<Block, Seq<Entry>> entries = new ObjectMap<>();
    /** Plants that hang over the edge of walls. */
    private final ObjectMap<Block, Entry> hanging = new ObjectMap<>();
    private final Color color = new Color();
    private TextureRegion[] pebbles;

    static class Entry{
        TextureRegion[] regions;
        /** Average amount per tile inside a group, and the part of the area that is covered by groups. */
        float amount, area;
        /** How far the top moves in the wind. */
        float sway;
        int tint = none, seed;
        /** Color that the sprite is multiplied with. */
        Color color = Color.white;
        /** If true, this only appears where water meets land. */
        boolean shore;
        /** If true, this only appears next to walls. */
        boolean cliff;
        /** Size of groups in tiles. */
        float scale = 9f;

        Entry sway(float sway){
            this.sway = sway;
            return this;
        }

        Entry tint(){
            tint = floorColor;
            return this;
        }

        Entry color(String hex){
            color = Color.valueOf(hex);
            return this;
        }

        Entry shore(){
            shore = true;
            return this;
        }

        Entry cliff(){
            cliff = true;
            return this;
        }

        Entry scale(float scale){
            this.scale = scale;
            return this;
        }
    }

    TerrainDecor(FloorRenderer floors){
        this.floors = floors;
    }

    private Entry add(String sprite, float amount, float area, Block... blocks){
        Entry entry = new Entry();
        var found = new Seq<TextureRegion>(TextureRegion.class);
        for(int i = 1; Core.atlas.has("decor-" + sprite + i); i++) found.add(Core.atlas.find("decor-" + sprite + i));
        entry.regions = found.toArray();
        entry.amount = amount;
        entry.area = area;
        entry.seed = sprite.hashCode() & 0xffff;
        if(found.any()){
            for(Block block : blocks) entries.get(block, Seq::new).add(entry);
        }
        return entry;
    }

    void load(){
        entries.clear();
        hanging.clear();

        Block[] rock = {Blocks.stone, Blocks.craters, Blocks.charr, Blocks.basalt, Blocks.dacite, Blocks.shale, Blocks.rhyolite, Blocks.rhyoliteCrater, Blocks.roughRhyolite, Blocks.regolith,
            Blocks.yellowStone, Blocks.yellowStonePlates, Blocks.carbonStone, Blocks.ferricStone, Blocks.ferricCraters, Blocks.beryllicStone, Blocks.crystallineStone, Blocks.redStone, Blocks.denseRedStone, Blocks.arkyicStone};

        add("crack", 0.04f, 0.3f, rock).scale(14f);
        add("pebbles", 0.2f, 0.3f, rock).tint();
        add("pebbles", 0.13f, 0.3f, Blocks.sand, Blocks.darksand, Blocks.dirt, Blocks.mud, Blocks.salt, Blocks.hotrock, Blocks.magmarock).tint();
        add("pebbles", 0.12f, 0.25f, Blocks.grass, Blocks.moss, Blocks.sporeMoss, Blocks.snow, Blocks.iceSnow, Blocks.ice).tint();
        add("pebbles", 0.25f, 0.4f, Blocks.sandWater, Blocks.darksandWater, Blocks.darksandTaintedWater).tint();

        //pieces that have fallen down
        add("pebbles", 0.8f, 0.62f, rock).tint().cliff().scale(5f);
        add("pebbles", 0.6f, 0.55f, Blocks.sand, Blocks.darksand, Blocks.dirt, Blocks.snow, Blocks.ice, Blocks.iceSnow, Blocks.salt, Blocks.moss, Blocks.sporeMoss, Blocks.grass).tint().cliff().scale(5f);

        //temperate
        add("grass", 0.8f, 0.45f, Blocks.grass).sway(1f);
        add("leaves", 0.18f, 0.3f, Blocks.grass).sway(0.35f);
        add("flower", 0.4f, 0.24f, Blocks.grass).sway(0.6f).scale(7f);
        add("grass", 0.35f, 0.16f, Blocks.dirt, Blocks.stone).sway(1f);

        //dry
        add("dry-grass", 0.55f, 0.24f, Blocks.sand, Blocks.darksand, Blocks.dirt).sway(1f);
        add("dry-grass", 0.4f, 0.16f, Blocks.shale, Blocks.stone, Blocks.dacite).sway(1f);
        add("twig", 0.022f, 0.5f, Blocks.sand, Blocks.darksand, Blocks.dirt, Blocks.mud, Blocks.grass, Blocks.snow, Blocks.moss);
        add("bone", 0.028f, 0.25f, Blocks.sand, Blocks.darksand, Blocks.salt).scale(22f);

        //cold
        add("dry-grass", 0.4f, 0.18f, Blocks.snow, Blocks.iceSnow).sway(0.8f).color("d8e2ee");
        add("crystal", 0.2f, 0.18f, Blocks.ice, Blocks.iceSnow).color("b9d8ff");
        add("crystal", 0.2f, 0.18f, Blocks.redIce).color("ffc0c4");

        //spores
        add("spore-grass", 0.5f, 0.45f, Blocks.sporeMoss, Blocks.moss).sway(0.9f);
        add("spore-leaves", 0.3f, 0.35f, Blocks.sporeMoss, Blocks.moss).sway(0.3f);
        add("mushroom", 0.4f, 0.28f, Blocks.sporeMoss, Blocks.moss).scale(6f);
        add("moss-lump", 0.35f, 0.4f, Blocks.sporeMoss, Blocks.moss);

        //shores
        add("reed", 0.8f, 0.42f, Blocks.sandWater, Blocks.darksandWater, Blocks.mud).sway(1.2f).shore();
        add("shell", 0.32f, 0.5f, Blocks.sand, Blocks.darksand).shore();
        add("lily", 0.5f, 0.2f, Blocks.sandWater, Blocks.darksandWater, Blocks.water).scale(6f).sway(0.15f);
        add("spore-grass", 0.6f, 0.4f, Blocks.darksandTaintedWater).sway(1f).shore();
        add("lily", 0.4f, 0.2f, Blocks.darksandTaintedWater, Blocks.taintedWater).scale(6f).sway(0.15f).color("d9a0e8");

        //erekir
        add("crystal", 0.22f, 0.22f, Blocks.crystallineStone, Blocks.crystalFloor).color("e6b0f5");
        add("crystal", 0.12f, 0.16f, Blocks.beryllicStone).color("9fe8b4");
        add("leaves", 0.35f, 0.3f, Blocks.arkyicStone).sway(0.3f).color("c8d890");
        add("moss-lump", 0.3f, 0.35f, Blocks.redmat).color("ff9a80");
        add("moss-lump", 0.3f, 0.35f, Blocks.bluemat).color("a0a8ff");

        //on top of walls
        Block[] rocky = {Blocks.stoneWall, Blocks.daciteWall, Blocks.shaleWall, Blocks.dirtWall}, dry = {Blocks.sandWall, Blocks.duneWall};
        add("grass", 0.5f, 0.34f, rocky).sway(0.9f).color("b4bfa4");
        add("leaves", 0.12f, 0.3f, rocky).sway(0.3f).color("a9b39c");
        add("dry-grass", 0.5f, 0.36f, dry).sway(0.9f);
        add("twig", 0.05f, 0.5f, Blocks.sandWall, Blocks.duneWall, Blocks.dirtWall, Blocks.stoneWall);
        add("moss-lump", 0.45f, 0.42f, Blocks.sporeWall);
        add("mushroom", 0.4f, 0.34f, Blocks.sporeWall).scale(6f);
        add("spore-leaves", 0.25f, 0.4f, Blocks.sporeWall).sway(0.3f);
        add("crystal", 0.3f, 0.26f, Blocks.iceWall).color("c4deff");
        add("crystal", 0.3f, 0.26f, Blocks.redIceWall).color("ffc4c8");
        add("dry-grass", 0.4f, 0.28f, Blocks.snowWall).sway(0.8f).color("d8e2ee");
        add("crystal", 0.2f, 0.22f, Blocks.saltWall).color("ffe6f0");
        add("leaves", 0.3f, 0.34f, Blocks.arkyicWall).sway(0.3f).color("c8d890");
        for(Block block : content.blocks()){
            if(block instanceof StaticWall wall && wall.terrain != null && wall.crowns == null) add("pebbles", 0.16f, 0.4f, block).tint();
        }

        hang(0.36f, "84a05f", Blocks.stoneWall, Blocks.dirtWall, Blocks.shaleWall);
        hang(0.30f, "a9b884", Blocks.daciteWall);
        hang(0.16f, "9d8455", dry);
        hang(0.48f, "a873b8", Blocks.sporeWall);
        hang(0.45f, "a4bf62", Blocks.arkyicWall);

        pebbles = new TextureRegion[5];
        for(int i = 0; i < pebbles.length; i++) pebbles[i] = Core.atlas.find("decor-pebbles" + (i + 1));
    }

    private void hang(float amount, String color, Block... blocks){
        Entry entry = add("creeper", amount, 0.5f).sway(0.25f).color(color);
        if(entry.regions.length > 0){
            for(Block block : blocks) hanging.put(block, entry);
        }
    }

    /** Draws everything that is on top of a wall. */
    void drawTop(Tile tile){
        var list = entries.get(tile.block());
        if(list != null) draw(tile, list, tile.block().mapColor);

        Entry plant = hanging.get(tile.block());
        if(plant == null || TerrainRenderer.hash(tile.x, tile.y, 640) >= plant.amount * Mathf.clamp((0.56f - noise(tile.x / 9f, tile.y / 9f, 641)) * 6f)) return;
        for(var d : Geometry.d4){
            Tile other = tile.nearby(d.x, d.y);
            if(other == null || other.block().isStatic()) continue;
            float along = (TerrainRenderer.hash(tile.x, tile.y, 642) - 0.5f) * 5f;
            sprite(tile, plant.regions[(int)(TerrainRenderer.hash(tile.x, tile.y, 643) * plant.regions.length)], d.x * 3.6f + d.y * along, d.y * 3.6f + d.x * along,
                0.8f + TerrainRenderer.hash(tile.x, tile.y, 644) * 0.3f, plant.sway, plant.color.toFloatBits(), d.x, d.y);
            return;
        }
    }

    void draw(Tile tile){
        if(tile.overlay() == Blocks.pebbles && pebbles != null){
            sprite(tile, pebbles[(int)(TerrainRenderer.hash(tile.x, tile.y, 5) * pebbles.length)], 0f, 0f, 1f, 0f, tinted(tile.floor().mapColor), 0, 0);
            return;
        }

        if(tile.overlay() != Blocks.air || (tile.block().isStatic() && tile.block().fillsTile)) return;

        var list = entries.get(tile.floor());
        if(list != null) draw(tile, list, tile.floor().mapColor);
    }

    private void draw(Tile tile, Seq<Entry> list, Color base){
        for(int e = 0; e < list.size; e++){
            Entry entry = list.get(e);
            //groups fade out towards their borders
            float group = Mathf.clamp((entry.area - noise(tile.x / entry.scale, tile.y / entry.scale, entry.seed)) * 6f);
            if(group <= 0f || (entry.shore && !shore(tile)) || (entry.cliff && !cliff(tile))) continue;

            float amount = entry.amount * group;
            for(int i = 0; i < 3 && amount > 0f; i++, amount--){
                int seed = entry.seed + i * 131;
                if(TerrainRenderer.hash(tile.x, tile.y, seed) >= amount) continue;
                TextureRegion region = entry.regions[(int)(TerrainRenderer.hash(tile.x, tile.y, seed + 1) * entry.regions.length)];
                sprite(tile, region,
                    (TerrainRenderer.hash(tile.x, tile.y, seed + 2) - 0.5f) * tilesize,
                    (TerrainRenderer.hash(tile.x, tile.y, seed + 3) - 0.5f) * tilesize,
                    0.8f + TerrainRenderer.hash(tile.x, tile.y, seed + 4) * 0.35f, entry.sway, entry.tint == floorColor ? tinted(base) : entry.color.toFloatBits(), 0, 0);
            }
        }
    }

    private float tinted(Color base){
        color.set(base);
        //dark floors still need visible stones
        float add = 0.10f;
        return color.set(Math.min(color.r * 1.25f + add, 1f), Math.min(color.g * 1.25f + add, 1f), Math.min(color.b * 1.25f + add, 1f), 1f).toFloatBits();
    }

    private static boolean shore(Tile tile){
        boolean liquid = tile.floor().isLiquid;
        for(int i = 0; i < 8; i++){
            Tile other = world.tile(tile.x + Geometry.d8[i].x, tile.y + Geometry.d8[i].y);
            if(other != null && other.floor().isLiquid != liquid) return true;
        }
        return false;
    }

    private static boolean cliff(Tile tile){
        for(var d : Geometry.d4){
            Tile other = world.tile(tile.x + d.x, tile.y + d.y);
            if(other != null && other.block().isStatic() && !(other.block() instanceof StaticTree)) return true;
        }
        return false;
    }

    /** Smooth noise from 0 to 1. */
    static float noise(float x, float y, int seed){
        int ix = Mathf.floor(x), iy = Mathf.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        return Mathf.lerp(
            Mathf.lerp(TerrainRenderer.hash(ix, iy, seed), TerrainRenderer.hash(ix + 1, iy, seed), fx),
            Mathf.lerp(TerrainRenderer.hash(ix, iy + 1, seed), TerrainRenderer.hash(ix + 1, iy + 1, seed), fx), fy);
    }

    /** @param dx direction in which this hangs down from a wall, along one of the axes; (0, 0) for everything that lies on the ground */
    private void sprite(Tile tile, TextureRegion region, float ox, float oy, float size, float sway, float color, int dx, int dy){
        float w = region.width * region.scl() * size / 2f, h = region.height * region.scl() * size / 2f, x = tile.worldx() + ox, y = tile.worldy() + oy;
        //things that hang down are attached at their top, everything else is seen from above and moves as a whole
        boolean hangs = dx != 0 || dy != 0;
        float bottom = TerrainRenderer.data(1f, TerrainRenderer.plain, Math.min(sway * (hangs ? 0.8f : 0.45f), 1f)), top = hangs ? TerrainRenderer.data(1f, TerrainRenderer.plain, 0f) : bottom;
        if(!hangs) dy = -1;
        float sx = -dy * w, sy = dx * w, ux = -dx * h, uy = -dy * h;
        floors.vertex(x - sx - ux, y - sy - uy, color, bottom, region.u, region.v2);
        floors.vertex(x - sx + ux, y - sy + uy, color, top, region.u, region.v);
        floors.vertex(x + sx + ux, y + sy + uy, color, top, region.u2, region.v);
        floors.vertex(x + sx - ux, y + sy - uy, color, bottom, region.u2, region.v2);
    }
}

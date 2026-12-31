package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.game.EventType.*;
import mindustry.world.*;
import mindustry.world.blocks.environment.*;

import static mindustry.Vars.*;

/**
 * Larger things that stand around on natural ground and on top of walls: dead trees, fallen trunks, rocks, glowing crystals and plants.
 * <br>
 * This is purely visual. Nothing here blocks units or buildings, and everything that gets built over disappears.
 * Positions only depend on the map, so it always looks the same.
 */
public class Scenery{
    /** Every square of this size can contain one thing. */
    private static final int spacing = 5, chunkSize = 30;
    /** Extra distance in which things are drawn, in world units. */
    private static final float margin = 40f;
    private static final float hideInterval = 14f;

    /** Something that can be placed. */
    static class Kind{
        final String name;
        /** How far it reaches in tiles. Nothing may be built there. */
        final int reach;
        /** Height above the ground; decides about the shadow. */
        final float height;
        /** Radius of the light. */
        float light;
        /** Whether this is above units, and moves when something flies by. */
        boolean tall;
        /** Whether small lights rise from this. */
        boolean motes;
        boolean rotates = true;
        TextureRegion[] regions = {}, glow = {};

        Kind(String name, int reach, float height){
            this.name = name;
            this.reach = reach;
            this.height = height;
        }
    }

    enum Place{
        /** Next to a wall. */
        cliff,
        /** Away from walls. */
        open,
        any,
        /** On top of a wall. */
        top
    }

    /** Describes where a kind of thing appears. */
    static class Rule{
        Kind kind;
        Place place;
        float chance, scale;
        Color color;
    }

    static class Thing{
        Kind kind;
        float x, y, rotation, scale, seed, alpha = -1f, check, flare;
        int tx, ty, variant;
        boolean top, hidden;
        Color color;
    }

    private final Kind
        tree = new Kind("dead-tree", 2, 9f){{ tall = true; }},
        stump = new Kind("stump", 1, 1.6f),
        log = new Kind("log", 2, 2f),
        rocks = new Kind("rocks", 1, 2.4f){{ rotates = false; }},
        ribs = new Kind("ribs", 3, 2.4f),
        crystals = new Kind("crystals", 1, 3.4f){{ light = 46f; rotates = false; }},
        shrooms = new Kind("shrooms", 1, 1.6f){{ light = 38f; motes = true; }},
        lantern = new Kind("lantern", 1, 1.4f){{ light = 34f; motes = true; }};
    private final Kind[] kinds = {tree, stump, log, rocks, ribs, crystals, shrooms, lantern};

    private final ObjectMap<Block, Seq<Rule>> rules = new ObjectMap<>();
    private final Rect view = new Rect();
    private final Color tmp = new Color();
    private Seq<Thing>[][] chunks;
    private boolean loaded;

    public Scenery(){
        Events.on(WorldLoadEvent.class, e -> chunks = null);
        Events.on(ResetEvent.class, e -> chunks = null);
    }

    private void load(){
        loaded = true;
        for(Kind kind : kinds){
            kind.regions = find("scenery-" + kind.name);
            kind.glow = find("scenery-" + kind.name + "-glow");
        }

        //dry
        Block[] sand = {Blocks.sand, Blocks.darksand};
        rule(tree, Place.any, 0.117f, "ffffff", 1f, sand);
        rule(log, Place.open, 0.029f, "ffffff", 1f, sand);
        rule(ribs, Place.open, 0.014f, "ffffff", 1f, sand);
        rule(rocks, Place.cliff, 0.169f, "d8bd96", 0.9f, Blocks.sand);
        rule(rocks, Place.cliff, 0.169f, "6e6a66", 0.9f, Blocks.darksand);
        rule(crystals, Place.cliff, 0.09f, "ffc56e", 1.02f, sand);
        rule(ribs, Place.open, 0.02f, "ffffff", 1f, Blocks.salt);
        rule(crystals, Place.any, 0.06f, "ffb8d6", 1.02f, Blocks.salt);

        //temperate
        rule(tree, Place.any, 0.058f, "ffffff", 1f, Blocks.grass, Blocks.dirt, Blocks.mud);
        rule(stump, Place.any, 0.065f, "ffffff", 1f, Blocks.grass, Blocks.dirt);
        rule(log, Place.any, 0.065f, "ffffff", 1f, Blocks.grass, Blocks.dirt, Blocks.mud);
        rule(lantern, Place.any, 0.130f, "ffffff", 1f, Blocks.grass);
        rule(lantern, Place.cliff, 0.130f, "ffffff", 1f, Blocks.dirt);
        rule(shrooms, Place.any, 0.07f, "a6ee94", 1.19f, Blocks.mud);

        //rock
        Block[] rock = {Blocks.stone, Blocks.craters, Blocks.dacite};
        rule(tree, Place.any, 0.046f, "dcdce4", 0.95f, rock);
        rule(rocks, Place.cliff, 0.169f, "8b8b96", 0.95f, Blocks.stone, Blocks.craters);
        rule(rocks, Place.cliff, 0.169f, "a9a9ba", 0.95f, Blocks.dacite);
        rule(crystals, Place.cliff, 0.11f, "78e0cc", 1.08f, rock);
        rule(tree, Place.any, 0.052f, "a89c98", 0.95f, Blocks.basalt, Blocks.charr);
        rule(rocks, Place.cliff, 0.169f, "6c6866", 0.95f, Blocks.basalt, Blocks.charr);
        rule(crystals, Place.cliff, 0.11f, "ffab5e", 1.08f, Blocks.basalt, Blocks.charr);
        rule(rocks, Place.cliff, 0.156f, "7a74b0", 0.95f, Blocks.shale);
        rule(crystals, Place.cliff, 0.12f, "b9a4ff", 1.14f, Blocks.shale);

        //cold
        rule(tree, Place.any, 0.065f, "dbe4f0", 0.95f, Blocks.snow, Blocks.iceSnow);
        rule(stump, Place.any, 0.026f, "dbe4f0", 1f, Blocks.snow);
        rule(rocks, Place.cliff, 0.130f, "bccbe0", 0.9f, Blocks.snow, Blocks.iceSnow, Blocks.ice);
        rule(crystals, Place.cliff, 0.14f, "8cd6ff", 1.20f, Blocks.snow, Blocks.iceSnow, Blocks.ice);
        rule(crystals, Place.open, 0.04f, "8cd6ff", 1.08f, Blocks.ice, Blocks.iceSnow);
        rule(crystals, Place.any, 0.09f, "ff9fb0", 1.14f, Blocks.redIce);

        //spores
        Block[] spores = {Blocks.moss, Blocks.sporeMoss};
        rule(shrooms, Place.any, 0.11f, "7de4dc", 1.40f, spores);
        rule(tree, Place.any, 0.052f, "c0a4cc", 0.95f, spores);
        rule(log, Place.any, 0.039f, "c0a4cc", 1f, spores);

        //erekir
        rule(crystals, Place.any, 0.11f, "e8a6ff", 1.20f, Blocks.crystallineStone, Blocks.crystalFloor);
        rule(crystals, Place.cliff, 0.11f, "8ceca8", 1.14f, Blocks.beryllicStone);
        rule(crystals, Place.cliff, 0.10f, "8ab8ff", 1.14f, Blocks.carbonStone, Blocks.ferricStone);
        rule(crystals, Place.cliff, 0.09f, "ffb46a", 1.14f, Blocks.rhyolite, Blocks.roughRhyolite, Blocks.regolith, Blocks.yellowStone, Blocks.redStone, Blocks.denseRedStone);
        rule(shrooms, Place.any, 0.08f, "cdf28a", 1.33f, Blocks.arkyicStone);
        for(Block block : new Block[]{Blocks.beryllicStone, Blocks.carbonStone, Blocks.ferricStone, Blocks.rhyolite, Blocks.regolith, Blocks.yellowStone, Blocks.redStone, Blocks.crystallineStone, Blocks.arkyicStone}){
            rule(rocks, Place.cliff, 0.143f, bright(block.mapColor), 0.95f, block);
        }

        //on top of walls
        rule(tree, Place.top, 0.091f, "ffffff", 0.62f, Blocks.sandWall, Blocks.duneWall, Blocks.dirtWall);
        rule(tree, Place.top, 0.065f, "dcdce4", 0.62f, Blocks.stoneWall, Blocks.daciteWall);
        rule(crystals, Place.top, 0.11f, "ffc56e", 0.96f, Blocks.sandWall, Blocks.duneWall);
        rule(crystals, Place.top, 0.15f, "78e0cc", 1.02f, Blocks.stoneWall, Blocks.daciteWall);
        rule(crystals, Place.top, 0.18f, "8cd6ff", 1.08f, Blocks.iceWall, Blocks.snowWall);
        rule(crystals, Place.top, 0.16f, "b9a4ff", 1.02f, Blocks.shaleWall);
        rule(crystals, Place.top, 0.15f, "ffb8d6", 1.02f, Blocks.saltWall);
        rule(crystals, Place.top, 0.16f, "ff9fb0", 1.02f, Blocks.redIceWall);
        rule(crystals, Place.top, 0.19f, "e8a6ff", 1.08f, Blocks.crystallineStoneWall);
        rule(crystals, Place.top, 0.15f, "8ceca8", 1.02f, Blocks.beryllicStoneWall);
        rule(crystals, Place.top, 0.14f, "8ab8ff", 1.02f, Blocks.carbonWall, Blocks.ferricStoneWall);
        rule(crystals, Place.top, 0.12f, "ffb46a", 1.02f, Blocks.rhyoliteWall, Blocks.regolithWall, Blocks.yellowStoneWall, Blocks.redStoneWall);
        rule(shrooms, Place.top, 0.17f, "7de4dc", 1.26f, Blocks.sporeWall);
        rule(shrooms, Place.top, 0.14f, "cdf28a", 1.26f, Blocks.arkyicWall);
        rule(lantern, Place.top, 0.130f, "ffffff", 0.85f, Blocks.dirtWall);
    }

    private static TextureRegion[] find(String name){
        var found = new Seq<TextureRegion>(TextureRegion.class);
        for(int i = 1; Core.atlas.has(name + i); i++) found.add(Core.atlas.find(name + i));
        return found.toArray();
    }

    private static Color bright(Color base){
        return base.cpy().mul(1.3f).add(0.12f, 0.12f, 0.12f).clamp();
    }

    private void rule(Kind kind, Place place, float chance, String color, float scale, Block... blocks){
        rule(kind, place, chance, Color.valueOf(color), scale, blocks);
    }

    private void rule(Kind kind, Place place, float chance, Color color, float scale, Block... blocks){
        if(kind.regions.length == 0) return;
        Rule rule = new Rule();
        rule.kind = kind;
        rule.place = place;
        rule.chance = chance;
        rule.color = color;
        rule.scale = scale;
        for(Block block : blocks) rules.get(block, Seq::new).add(rule);
    }

    @SuppressWarnings("unchecked")
    private void generate(){
        chunks = new Seq[Mathf.ceil(world.width() / (float)chunkSize)][Mathf.ceil(world.height() / (float)chunkSize)];
        for(int cx = 0; cx < world.width() / spacing; cx++){
            for(int cy = 0; cy < world.height() / spacing; cy++) place(cx, cy);
        }
    }

    private void place(int cx, int cy){
        int x = cx * spacing + (int)(hash(cx, cy, 1) * spacing), y = cy * spacing + (int)(hash(cx, cy, 2) * spacing);
        Tile tile = world.tile(x, y);
        if(tile == null) return;

        boolean top = tile.block().isStatic();
        if(!top && (tile.block() != Blocks.air || tile.overlay() != Blocks.air || tile.floor().isLiquid)) return;

        Seq<Rule> list = rules.get(top ? tile.block() : tile.floor());
        if(list == null) return;

        //only close to the edge, everything else is dark
        boolean cliff = near(x, y, top ? 2 : 3, !top);
        if(top && (!cliff || tile.overlay().wallOre)) return;

        //some areas have more than others
        float amount = Mathf.clamp((TerrainDecor.noise(x / 17f, y / 17f, 411) - 0.22f) * 2.4f, 0f, 1.7f), random = hash(cx, cy, 3);
        for(int i = 0; i < list.size; i++){
            Rule rule = list.get(i);
            if(rule.place == Place.top != top || (rule.place == Place.cliff && !cliff) || (rule.place == Place.open && cliff)) continue;
            random -= rule.chance * amount;
            if(random >= 0f) continue;

            if(!top && !free(x, y, rule.kind)) return;

            Thing t = new Thing();
            t.kind = rule.kind;
            t.color = rule.color;
            t.top = top;
            t.tx = x;
            t.ty = y;
            t.x = x * tilesize + (hash(cx, cy, 4) - 0.5f) * 5f;
            t.y = y * tilesize + (hash(cx, cy, 5) - 0.5f) * 5f;
            t.seed = hash(cx, cy, 6);
            t.rotation = rule.kind.rotates ? hash(cx, cy, 7) * 360f : 0f;
            t.scale = rule.scale * (0.85f + hash(cx, cy, 8) * 0.3f);
            t.variant = (int)(hash(cx, cy, 9) * rule.kind.regions.length);
            int chunkX = x / chunkSize, chunkY = y / chunkSize;
            if(chunks[chunkX][chunkY] == null) chunks[chunkX][chunkY] = new Seq<>(Thing.class);
            chunks[chunkX][chunkY].add(t);
            return;
        }
    }

    private static float hash(int x, int y, int seed){
        return TerrainRenderer.hash(x, y, seed + 7700);
    }

    /** @return whether there is a wall, or anything else than a wall, around a tile. */
    private static boolean near(int x, int y, int range, boolean wall){
        for(int dx = -range; dx <= range; dx++){
            for(int dy = -range; dy <= range; dy++){
                Tile other = world.tile(x + dx, y + dy);
                if(other != null && other.block().isStatic() == wall) return true;
            }
        }
        return false;
    }

    /** @return whether something fits on the ground. Buildings do not matter here, as they can be removed. */
    private static boolean free(int x, int y, Kind kind){
        for(int dx = -kind.reach; dx <= kind.reach; dx++){
            for(int dy = -kind.reach; dy <= kind.reach; dy++){
                Tile other = world.tile(x + dx, y + dy);
                if(other == null || other.floor().isLiquid || !other.floor().organic()) return false;
                //branches can be above other things
                boolean inner = !kind.tall || Math.max(Math.abs(dx), Math.abs(dy)) <= 1;
                if(inner && (other.block().isStatic() || (other.build == null && other.block() != Blocks.air) || (other.overlay() != Blocks.air && other.overlay() != Blocks.pebbles))) return false;
            }
        }
        return true;
    }

    /** @return whether something was built here since the map was loaded. */
    private static boolean covered(Thing t){
        if(t.top) return !world.tile(t.tx, t.ty).block().isStatic();
        int reach = t.kind.reach;
        for(int dx = -reach; dx <= reach; dx++){
            for(int dy = -reach; dy <= reach; dy++){
                Tile other = world.tile(t.tx + dx, t.ty + dy);
                if(other != null && (other.build != null || (dx == 0 && dy == 0 && (other.block() != Blocks.air || other.floor().isLiquid)))) return true;
            }
        }
        return false;
    }

    public void draw(){
        if(!Core.settings.getBool("scenery", true) || !TerrainRenderer.active() || state.isEditor() || !state.isGame()) return;

        //too small to be visible otherwise
        float visible = Mathf.clamp((renderer.getDisplayScale() - 0.6f) / 0.4f);
        if(visible <= 0f) return;

        if(!loaded) load();
        if(chunks == null) generate();

        Core.camera.bounds(view).grow(margin * 2f);
        float size = chunkSize * tilesize;
        int x1 = Math.max((int)(view.x / size), 0), x2 = Math.min((int)((view.x + view.width) / size), chunks.length - 1);
        int y1 = Math.max((int)(view.y / size), 0), y2 = Math.min((int)((view.y + view.height) / size), chunks[0].length - 1);

        for(int cx = x1; cx <= x2; cx++){
            for(int cy = y1; cy <= y2; cy++){
                var list = chunks[cx][cy];
                if(list == null) continue;
                for(int i = 0; i < list.size; i++){
                    Thing t = list.items[i];
                    if(!view.contains(t.x, t.y)) continue;
                    update(t);
                    if(t.alpha > 0.01f) draw(t, t.alpha * visible);
                }
            }
        }
        Draw.reset();
    }

    private void update(Thing t){
        t.check -= Time.delta;
        if(t.check <= 0f){
            t.check = hideInterval + t.seed * 6f;
            t.hidden = covered(t);
            //no animation for things that just came into view
            if(t.alpha < 0f) t.alpha = t.hidden ? 0f : 1f;
        }
        t.alpha = Mathf.approachDelta(t.alpha, t.hidden ? 0f : 1f, 0.06f);
    }

    private void draw(Thing t, float alpha){
        Kind kind = t.kind;
        TextureRegion region = kind.regions[t.variant];
        Vec2 push = renderer.flyby.push(t.x, t.y);
        float px = push.x, py = push.y, near = push.len();
        t.flare = Mathf.lerpDelta(t.flare, Math.min(near, 1f), near > t.flare ? 0.2f : 0.03f);

        float x = t.x, y = t.y, rotation = t.rotation, scale = t.scale * (0.6f + 0.4f * alpha);
        if(kind.tall){
            x += px * 1.7f;
            y += py * 1.7f;
            rotation += Mathf.sin(Time.time + t.seed * 900f, 70f, 0.8f) + (px - py) * 1.6f;
        }

        float z = t.top ? Layer.blockBuilding + 0.6f : kind.tall ? Layer.power + 0.9f : Layer.block - 0.55f;

        Draw.scl(scale);
        Draw.z(t.top ? z - 0.02f : Layer.block - 0.6f);
        Drawf.sunShadow(region, x, y, rotation, kind.height * t.scale, alpha);

        Draw.z(z);
        Draw.color(t.color, alpha);
        Draw.rect(region, x, y, rotation);
        Draw.scl();
        Draw.color();

        if(kind.light > 0f && kind.glow.length > t.variant) glow(t, kind.glow[t.variant], x, y, rotation, scale, alpha, z);
    }

    private void glow(Thing t, TextureRegion region, float x, float y, float rotation, float scale, float alpha, float z){
        float pulse = 0.72f + Mathf.sin(Time.time + t.seed * 1000f, 46f, 0.16f) + t.flare * 0.75f;
        //sprites that already have colors do not get tinted, but their light still needs one
        Color color = t.kind == lantern ? Pal.lightishOrange : t.color;

        Drawf.light(x, y, t.kind.light * t.scale * (0.9f + t.flare * 0.25f), color, Math.min((state.rules.lighting ? 0.36f : 0.62f) * pulse, 1f) * alpha);

        Draw.z(z + 0.01f);
        Draw.blend(Blending.additive);
        Fill.light(x, y, 14, t.kind.light * 0.4f * t.scale, tmp.set(color).a(0.26f * pulse * alpha), Color.clear);
        Draw.color(t.color, 0.42f * pulse * alpha);
        Draw.scl(scale);
        Draw.rect(region, x, y, rotation);
        Draw.scl();

        if(t.kind.motes){
            Draw.z(Layer.flyingUnitLow - 1f);
            for(int i = 0; i < 3; i++){
                float life = (Time.time / 260f + t.seed * 7f + i / 3f) % 1f, turn = t.seed * 40f + i * 2.4f + Mathf.floor(Time.time / 260f + t.seed * 7f + i / 3f) * 1.7f;
                Draw.color(color, Mathf.sin(life * Mathf.PI) * 0.75f * alpha);
                Fill.circle(x + Mathf.cos(turn) * (4f + life * 5f) + Mathf.sin(life * 9f + turn) * 1.5f, y + Mathf.sin(turn) * 4f + life * 13f, 0.55f);
            }
        }
        Draw.blend();
        Draw.color();
    }
}

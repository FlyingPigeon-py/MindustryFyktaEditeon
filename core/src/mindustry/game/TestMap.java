package mindustry.game;

import arc.*;
import arc.func.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import arc.util.noise.*;
import mindustry.content.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.maps.Map;
import mindustry.type.*;
import mindustry.world.*;
import mindustry.world.blocks.storage.CoreBlock.*;

import static mindustry.Vars.*;

/** A generated map where everything can be built anywhere, and any units or waves can be summoned. See {@link Rules#testMap}. */
public class TestMap{
    public static final int width = 240, height = 160, coreX = 70, coreY = 80;

    private static final int spawnX = 215, spawnY = 80, navalX = 165, navalY = 30;

    /** Types of waves that can be summoned. */
    public enum WaveKind{
        standard, random, air, naval, erekir, boss
    }

    private static boolean initialized;

    public static void init(){
        if(initialized) return;
        initialized = true;

        //losing the core should not end the test
        Events.on(BlockDestroyEvent.class, e -> {
            if(!state.rules.testMap || net.client() || !(e.tile.build instanceof CoreBuild core) || core.team != state.rules.defaultTeam) return;

            Tile tile = core.tile;
            Block block = core.block;
            Team team = core.team;
            Time.run(90f, () -> {
                if(state.isGame() && state.rules.testMap && team.cores().isEmpty()){
                    tile.setNet(block, team, 0);
                }
            });
        });
    }

    public static Rules rules(){
        Rules rules = new Rules();
        rules.testMap = true;
        //blocks and units of all planets
        rules.planet = Planets.sun;
        rules.infiniteResources = true;
        rules.instantBuild = true;
        rules.coreBuildAndConfig = true;
        rules.allowEnvironmentDeconstruct = true;
        rules.allowEditWorldProcessors = true;
        rules.disableUnitCap = true;
        rules.canGameOver = false;
        rules.borderDarkness = false;
        rules.hideSpawns = false;
        rules.enemyCoreBuildRadius = 0f;
        rules.dropZoneRadius = 60f;
        rules.waves = true;
        rules.waveTimer = false;
        rules.waveSpacing = 60f * 60f;
        rules.spawns = waves.get();

        var team = rules.teams.get(rules.defaultTeam);
        team.cheat = true;
        team.fillItems = true;
        return rules;
    }

    /** Generates the map and starts the game. */
    public static void load(){
        logic.reset();

        state.rules = rules();
        state.map = new Map(StringMap.of("name", Core.bundle.get("testmap")));
        world.loadGenerator(width, height, TestMap::generate);

        Events.fire(new RulesLoadEvent(state.rules));
        logic.play();
        Events.fire(Trigger.newGame);
    }

    static void generate(Tiles tiles){
        for(int x = 0; x < width; x++){
            for(int y = 0; y < height; y++){
                float noise = Simplex.noise2d(1, 3, 0.5, 1 / 40.0, x, y);
                boolean erekir = x + (noise - 0.5f) * 40f > 175;
                Block floor =
                    erekir ? (noise > 0.5f ? Blocks.beryllicStone : Blocks.carbonStone) :
                    noise > 0.58f ? Blocks.dirt : noise > 0.4f ? Blocks.stone : Blocks.darksand;

                //large lake for naval units
                float lake = Mathf.len((x - 115) / 75f, (y - 30) / 21f) + (noise - 0.5f) * 0.3f;
                if(lake < 0.8f){
                    floor = Blocks.deepwater;
                }else if(lake < 0.94f){
                    floor = Blocks.water;
                }else if(lake < 1.02f){
                    floor = Blocks.sandWater;
                }else if(lake < 1.1f){
                    floor = Blocks.sand;
                }

                if(Math.max(Math.abs(x - coreX), Math.abs(y - coreY)) <= 6) floor = Blocks.metalFloor;

                tiles.set(x, y, new Tile(x, y, floor, Blocks.air, Blocks.air));
            }
        }

        Block[] ores = {Blocks.oreCopper, Blocks.oreLead, Blocks.oreScrap, Blocks.oreCoal, Blocks.oreTitanium, Blocks.oreThorium,
            Blocks.oreBeryllium, Blocks.oreTungsten, Blocks.oreCrystalThorium};
        for(int i = 0; i < ores.length; i++){
            Block ore = ores[i];
            patch(tiles, 20 + i * 14, 124, 5.5f, tile -> tile.setOverlay(ore));
        }

        //liquids, sand and floors that some blocks work better on
        Block[] floors = {Blocks.tar, Blocks.slag, Blocks.cryofluid, Blocks.arkyciteFloor, Blocks.sand, Blocks.sporeMoss, Blocks.hotrock, Blocks.salt};
        for(int i = 0; i < floors.length; i++){
            Block floor = floors[i];
            patch(tiles, 14 + (i % 2) * 16, 66 + (i / 2) * 14, 5f, tile -> tile.setFloor(floor.asFloor()));
        }

        Block[] vents = {Blocks.stoneVent, Blocks.basaltVent, Blocks.rhyoliteVent, Blocks.carbonVent};
        for(int i = 0; i < vents.length; i++){
            for(int dx = -1; dx <= 1; dx++){
                for(int dy = -1; dy <= 1; dy++){
                    tiles.getn(46 + dx, 68 + i * 9 + dy).setFloor(vents[i].asFloor());
                }
            }
        }

        //walls with ores for drills that mine sideways
        Block[] wallOres = {Blocks.wallOreBeryllium, Blocks.wallOreGraphite, Blocks.wallOreTungsten, Blocks.wallOreThorium, Blocks.air};
        for(int i = 0; i < wallOres.length; i++){
            for(int x = 0; x < 20; x++){
                for(int y = 0; y < 6; y++){
                    Tile tile = tiles.getn(20 + i * 26 + x, 144 + y);
                    tile.setBlock(wallOres[i] == Blocks.air ? Blocks.sandWall : Blocks.beryllicStoneWall);
                    tile.setOverlay(wallOres[i]);
                }
            }
        }

        tiles.getn(spawnX, spawnY).setOverlay(Blocks.spawn);
        tiles.getn(navalX, navalY).setOverlay(Blocks.spawn);
        tiles.getn(coreX, coreY).setBlock(Blocks.coreNucleus, state.rules.defaultTeam);
    }

    private static void patch(Tiles tiles, int cx, int cy, float radius, Cons<Tile> cons){
        int range = Mathf.ceil(radius) + 2;
        for(int x = cx - range; x <= cx + range; x++){
            for(int y = cy - range; y <= cy + range; y++){
                if(tiles.in(x, y) && Mathf.dst(x, y, cx, cy) < radius + (Simplex.noise2d(2, 2, 0.5, 1 / 6.0, x, y) - 0.5f) * 3f){
                    cons.get(tiles.getn(x, y));
                }
            }
        }
    }

    /** Summons a wave right away. The next waves will be of the same kind. */
    public static void summonWave(WaveKind kind, int wave){
        Seq<SpawnGroup> groups = groups(kind, wave);

        Tile ground = spawner.getSpawns().find(t -> !t.floor().isLiquid), naval = spawner.getSpawns().find(t -> t.floor().isLiquid);
        state.rules.spawns = groups.map(group -> {
            SpawnGroup copy = group.copy();
            Tile tile = copy.type.naval ? naval : ground;
            copy.spawn = tile == null ? -1 : tile.pos();
            return copy;
        });

        //some waves are empty, use the next one that is not
        int target = wave;
        while(target < wave + 50 && !hasUnits(target)) target++;

        state.wave = target;
        logic.runWave();
    }

    private static boolean hasUnits(int wave){
        return state.rules.spawns.contains(g -> g.getSpawned(wave - 1) > 0);
    }

    static Seq<SpawnGroup> groups(WaveKind kind, int wave){
        return switch(kind){
            case standard -> waves.get();
            case random -> Waves.generate(0.6f, new Rand(), false);
            case air -> Waves.generate(0.6f, new Rand(), false, true);
            case naval -> Waves.generate(0.6f, new Rand(), false, false, true).select(g -> g.type.naval);
            case erekir -> {
                UnitType[][] species = {
                    {UnitTypes.stell, UnitTypes.locus, UnitTypes.precept, UnitTypes.vanquish, UnitTypes.conquer},
                    {UnitTypes.merui, UnitTypes.cleroi, UnitTypes.anthicus, UnitTypes.tecta, UnitTypes.collaris},
                    {UnitTypes.elude, UnitTypes.avert, UnitTypes.obviate, UnitTypes.quell, UnitTypes.disrupt}
                };
                Seq<SpawnGroup> out = new Seq<>();
                for(int s = 0; s < species.length; s++){
                    for(int tier = 0; tier < species[s].length; tier++){
                        SpawnGroup group = new SpawnGroup(species[s][tier]);
                        group.begin = tier * 10 + s * 2;
                        group.unitScaling = 3f + tier * 2f;
                        group.max = 12 - tier * 2;
                        group.shieldScaling = 10f;
                        out.add(group);
                    }
                }
                yield out;
            }
            case boss -> {
                UnitType[] types =
                    wave < 20 ? new UnitType[]{UnitTypes.fortress, UnitTypes.quasar, UnitTypes.spiroct, UnitTypes.zenith, UnitTypes.precept} :
                    wave < 40 ? new UnitType[]{UnitTypes.scepter, UnitTypes.vela, UnitTypes.arkyid, UnitTypes.antumbra, UnitTypes.quad, UnitTypes.vanquish} :
                    new UnitType[]{UnitTypes.reign, UnitTypes.corvus, UnitTypes.toxopid, UnitTypes.eclipse, UnitTypes.conquer, UnitTypes.collaris};
                SpawnGroup group = new SpawnGroup(types[Mathf.random(types.length - 1)]);
                group.effect = StatusEffects.boss;
                group.unitScaling = 30f;
                group.shieldScaling = 10f;
                yield Seq.with(group);
            }
        };
    }

    /**
     * Summons units around a position, or the closest one that they can move on.
     * @return whether there was a suitable position.
     */
    public static boolean summonUnits(UnitType type, Team team, int amount, float x, float y){
        Tile center = world.tileWorld(Mathf.clamp(x, 0, world.unitWidth() - 1), Mathf.clamp(y, 0, world.unitHeight() - 1));
        if(!canStand(type, center)){
            center = null;
            for(Tile tile : world.tiles){
                if(canStand(type, tile) && (center == null || tile.dst2(x, y) < center.dst2(x, y))) center = tile;
            }
        }
        if(center == null) return false;

        float spread = Mathf.sqrt(amount - 1) * Math.max(type.hitSize, tilesize) * 0.7f;
        for(int i = 0; i < amount; i++){
            float ux = center.worldx(), uy = center.worldy();
            for(int attempt = 0; attempt < 20; attempt++){
                Tmp.v1.rnd(Mathf.random(spread)).add(center);
                if(canStand(type, world.tileWorld(Tmp.v1.x, Tmp.v1.y))){
                    ux = Tmp.v1.x;
                    uy = Tmp.v1.y;
                    break;
                }
            }

            Position target = team == state.rules.defaultTeam || state.rules.defaultTeam.core() == null ? null : state.rules.defaultTeam.core();
            type.spawn(team, ux, uy, target == null ? 90f : Angles.angle(ux, uy, target.getX(), target.getY()), spawner::spawnEffect);
        }
        return true;
    }

    private static boolean canStand(UnitType type, Tile tile){
        if(tile == null) return false;
        if(type.flying) return true;
        return !tile.solid() && (type.naval ? tile.floor().isLiquid : !tile.floor().isDeep());
    }

    /** Removes all units of the enemy team, without any explosions. */
    public static void clearEnemies(){
        Seq<Unit> units = new Seq<>();
        Groups.unit.each(u -> u.team == state.rules.waveTeam, units::add);
        units.each(Call::unitDespawn);
    }
}

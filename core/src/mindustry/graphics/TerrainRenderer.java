package mindustry.graphics;

import arc.*;
import arc.graphics.*;
import arc.graphics.Pixmap.*;
import arc.graphics.Texture.*;
import arc.graphics.g2d.*;
import arc.graphics.gl.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.world.*;
import mindustry.world.blocks.environment.*;

import static mindustry.Vars.*;

/**
 * Draws natural floors and walls into the meshes of the floor renderer.
 * <br>
 * Every tile is a part of a large texture. Where different floors meet, tiles get split up, and each corner stores how much of the area around
 * it is covered by a floor. The shader turns this into an uneven border that does not follow the grid.
 */
public class TerrainRenderer{
    /** Size of the floor and wall textures in tiles, and the size of the border around them in pixels. Same as in TerrainSprites. */
    public static final int floorTiles = 8, wallTiles = 4, border = 8;
    /** Kinds of borders, see terrain.frag. */
    static final int plain = 0, ground = 1, liquid = 2, waterShore = 3, slagShore = 4, shore = 5, wall = 6, sunkenGround = 7, sunkenLiquid = 8, patch = 9, ledge = 10;

    /** Trees are drawn in groups, from small to large. */
    static final int crownTiers = 4;
    /** How far trees can extend beyond their tile, in world units. */
    static final float crownReach = 20f;

    private static final int noiseSize = 256;
    private static boolean active;
    /** If true, walls are already part of the current mesh, and must not be drawn again. */
    static boolean caching;

    private final FloorRenderer floors;
    private final TerrainDecor decor;
    private final Shader shader;
    private Texture noise;

    //state of the current tile
    private final Seq<Block> found = new Seq<>();
    private final Block[] around = new Block[9];
    private final float[] weights = new float[9];

    TerrainRenderer(FloorRenderer floors){
        this.floors = floors;
        decor = new TerrainDecor(floors);
        shader = new Shader(Shaders.getShaderFi("terrain/terrain.vert"), Shaders.getShaderFi("terrain/terrain.frag"));
    }

    /** @return whether floors are currently drawn with uneven borders. Changes when the world gets reloaded. */
    public static boolean active(){
        return active;
    }

    /** @return whether walls get drawn separately from their blocks at the moment. */
    public static boolean caching(){
        return caching;
    }

    static void updateActive(){
        active = Core.settings.getBool("terrain", true) && Core.atlas.has("stone-terrain");
    }

    /** @return parts of a large texture, or null if there is none. */
    public static @Nullable TextureRegion[][] load(String name, int tiles){
        if(headless || !Core.atlas.has(name + "-terrain")) return null;

        TextureRegion region = Core.atlas.find(name + "-terrain");
        float full = tiles * 32 + border * 2, su = (region.u2 - region.u) / full, sv = (region.v2 - region.v) / full;
        TextureRegion[][] result = new TextureRegion[tiles][tiles];
        for(int x = 0; x < tiles; x++){
            for(int y = 0; y < tiles; y++){
                var part = result[x][y] = new TextureRegion(region.texture);
                part.set(region.u + (border + x * 32) * su, region.v + (border + (tiles - 1 - y) * 32) * sv, region.u + (border + (x + 1) * 32) * su, region.v + (border + (tiles - y) * 32) * sv);
                part.scale = region.scale;
            }
        }
        return result;
    }

    /** @return sprites of plants that grow on a wall, or null if there are none. */
    public static @Nullable TextureRegion[] loadCrowns(String name){
        String sprite = "decor-" + name + "-crown";
        if(headless || !Core.atlas.has(sprite + "1")) return null;

        var found = new Seq<TextureRegion>(TextureRegion.class);
        for(int i = 1; Core.atlas.has(sprite + i); i++) found.add(Core.atlas.find(sprite + i));
        return found.toArray();
    }

    /** Has to be called before anything is cached. */
    void reload(){
        updateActive();
        if(active) decor.load();
    }

    Shader bind(Mat projection, float width, float height, float pad){
        if(noise == null) noise = createNoise();

        shader.bind();
        shader.setUniformMatrix4("u_projectionViewMatrix", projection);
        shader.setUniformf("u_worldsize", width, height);
        shader.setUniformf("u_pad", pad);
        shader.setUniformf("u_time", Time.time % 100000f);
        if(shader.hasUniform("u_sun")) shader.setUniformf("u_sun", Sun.lightX, Sun.lightY);
        int pushes = renderer.flyby.pushCount();
        shader.setUniformi("u_pushcount", pushes);
        if(pushes > 0) shader.setUniform4fv("u_push", renderer.flyby.pushes(), 0, pushes * 4);
        shader.setUniformi("u_texture", 0);
        shader.setUniformi("u_noise", 1);
        noise.bind(1);
        return shader;
    }

    void dispose(){
        shader.dispose();
        if(noise != null) noise.dispose();
        noise = null;
    }

    /** Smooth noise that repeats, with a different pattern in every channel. */
    private static Texture createNoise(){
        Pixmap map = new Pixmap(noiseSize, noiseSize);
        for(int x = 0; x < noiseSize; x++){
            for(int y = 0; y < noiseSize; y++){
                map.set(x, y, Color.rgba8888(fractal(x, y, 1), fractal(x, y, 2), fractal(x, y, 3), 1f));
            }
        }
        Texture texture = new Texture(map);
        texture.setFilter(TextureFilter.linear);
        texture.setWrap(TextureWrap.repeat);
        map.dispose();
        return texture;
    }

    private static float fractal(int x, int y, int seed){
        float sum = 0f, amplitude = 0.55f;
        for(int cells = 4; cells <= 64; cells *= 2){
            float px = x / (float)noiseSize * cells, py = y / (float)noiseSize * cells;
            int ix = (int)px, iy = (int)py;
            float dx = px - ix, dy = py - iy, fx = dx, fy = dy;
            fx = fx * fx * (3f - 2f * fx);
            fy = fy * fy * (3f - 2f * fy);
            int nx = (ix + 1) % cells, ny = (iy + 1) % cells;
            sum += amplitude * Mathf.lerp(
                Mathf.lerp(slope(ix, iy, seed + cells, dx, dy), slope(nx, iy, seed + cells, dx - 1f, dy), fx),
                Mathf.lerp(slope(ix, ny, seed + cells, dx, dy - 1f), slope(nx, ny, seed + cells, dx - 1f, dy - 1f), fx), fy);
            amplitude *= 0.5f;
        }
        return Mathf.clamp(sum * 1.25f + 0.5f);
    }

    private static float slope(int x, int y, int seed, float dx, float dy){
        float angle = hash(x, y, seed) * Mathf.PI2;
        return (float)Math.cos(angle) * dx + (float)Math.sin(angle) * dy;
    }

    /** @return a random number from 0 to 1 that is always the same for a position. */
    static float hash(int x, int y, int seed){
        int n = x * 374761393 + y * 668265263 + seed * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        n = (n ^ (n >>> 15)) * 1103515245;
        return ((n ^ (n >>> 16)) & 0xffff) / 65536f;
    }

    /** Looks up the floors around a tile. Everything that does not blend with others stays null. */
    private void gather(Tile tile, CacheLayer layer){
        found.clear();
        for(int i = 0; i < 9; i++){
            Tile other = world.tile(tile.x + i % 3 - 1, tile.y + i / 3 - 1);
            Floor floor = other == null ? null : other.floor().terrainFloor();
            if(floor != null && !floor.organic()) floor = null;
            around[i] = floor;
            if(floor != null && floor.cacheLayer == layer && !found.contains(floor)) found.add(floor);
        }
        if(found.size > 1) found.sort(b -> b.id);
    }

    /**
     * Draws the part of a tile that belongs to a layer.
     * <br>
     * Liquids are below the ground. They continue below the tiles next to them, as the border of the ground can be on either side of the grid.
     * */
    void drawFloor(Tile tile, CacheLayer layer){
        gather(tile, layer);

        Floor own = tile.floor();
        boolean artificial = around[4] == null;

        if(artificial && own.cacheLayer == layer){
            Draw.color();
            own.drawMain(tile);
        }

        if(found.size == 0 || (artificial && !own.drawEdgeIn)) return;

        CacheLayer center = artificial ? own.cacheLayer : ((Floor)around[4]).cacheLayer;

        if(center.id > layer.id){
            //fill everything below the ground
            if(artificial) return;
            for(int k = 0; k < found.size; k++){
                Floor floor = (Floor)found.get(k);
                if(k == 0){
                    full(tile, floor.terrainRegion(tile.x, tile.y), liquid);
                    continue;
                }
                float sum = 0f;
                for(int v = 0; v < 9; v++){
                    if(v == 4) continue;
                    sum += weights[v] = weight(v, floor, layer, true);
                }
                weights[4] = sum / 8f;
                split(tile, floor.terrainRegion(tile.x, tile.y), liquid);
            }
            return;
        }

        CacheLayer lowest = layer;
        for(var other : around){
            if(other != null && other.cacheLayer.id < lowest.id) lowest = other.cacheLayer;
        }

        int start = 0;
        if(center == layer && !artificial && lowest == layer){
            Floor base = (Floor)found.first();
            full(tile, base.terrainRegion(tile.x, tile.y), base.isLiquid ? liquid : ground);
            start = 1;
        }

        for(int k = start; k < found.size; k++){
            Floor floor = (Floor)found.get(k);
            for(int v = 0; v < 9; v++) weights[v] = weight(v, floor, layer, false);

            int type = floor.isLiquid && lowest == layer ? liquid : ground;
            //only the first floor touches the liquid, others are on top of it
            if(k == 0 && lowest != layer) type = lowest == CacheLayer.water ? waterShore : lowest == CacheLayer.slag ? slagShore : shore;
            split(tile, floor.terrainRegion(tile.x, tile.y), type);
        }

        if(center == layer && !artificial && lowest == layer) drawPatch(tile, (Floor)around[4]);
    }

    /** Large areas of the same floor would look empty, so some parts use a second texture. They never touch other floors. */
    private void drawPatch(Tile tile, Floor floor){
        TextureRegion region = floor.terrainPatch(tile.x, tile.y);
        if(region == null) return;

        for(int v = 0; v < 9; v++){
            int vx = v % 3, vy = v / 3;
            boolean inside = true;
            for(int y = Math.min(vy, 1); y <= Math.max(vy, 1); y++){
                for(int x = Math.min(vx, 1); x <= Math.max(vx, 1); x++) inside &= around[y * 3 + x] == floor;
            }
            float x = tile.x + (vx - 1) / 2f, y = tile.y + (vy - 1) / 2f;
            //shifted by more noise, otherwise shapes would follow the grid
            float sx = x * 0.82f + y * 0.57f + (TerrainDecor.noise(x / 6f, y / 6f, 33) - 0.5f) * 11f, sy = y * 0.82f - x * 0.57f + (TerrainDecor.noise(x / 6f, y / 6f, 34) - 0.5f) * 11f;
            float noise = TerrainDecor.noise(sx / 12f, sy / 12f, floor.id * 7 + 31) * 0.78f + TerrainDecor.noise(sx / 4f, sy / 4f, floor.id * 7 + 32) * 0.22f;
            weights[v] = inside && noise > 0.45f ? Mathf.clamp(0.5f + (noise - 0.60f) * 4f - mixed(tile.x + (vx - 1), tile.y + (vy - 1), floor) * 3.5f) : 0f;
        }
        split(tile, region, patch);
    }

    /** @return the floor that lies below the surface of a liquid, if it blends with others. */
    private static @Nullable Floor sunken(@Nullable Tile tile){
        return tile != null && tile.floor().isLiquid && tile.overlay() != Blocks.air && !(tile.overlay() instanceof OverlayFloor) && tile.overlay().organic() ? tile.overlay() : null;
    }

    /** Draws everything that is below the surface of a liquid. Has to be called after {@link #drawFloor}. */
    void drawSunken(Tile tile, CacheLayer layer){
        found.clear();
        for(int i = 0; i < 9; i++){
            Floor other = sunken(world.tile(tile.x + i % 3 - 1, tile.y + i / 3 - 1));
            around[i] = other;
            if(other != null && !found.contains(other)) found.add(other);
        }

        Floor floor = tile.floor();
        if(found.size > 0 && floor.isLiquid && floor.organic() && floor.cacheLayer == layer){
            if(found.size > 1) found.sort(b -> b.id);

            for(int k = 0; k < found.size; k++){
                Floor below = (Floor)found.get(k);
                for(int v = 0; v < 9; v++){
                    int vx = v % 3, vy = v / 3, total = 0, count = 0;
                    for(int y = Math.min(vy, 1); y <= Math.max(vy, 1); y++){
                        for(int x = Math.min(vx, 1); x <= Math.max(vx, 1); x++){
                            Tile other = world.tile(tile.x + x - 1, tile.y + y - 1);
                            //it continues up to the shore
                            if(other == null || !other.floor().isLiquid) continue;
                            total++;
                            if(around[y * 3 + x] != null && around[y * 3 + x].id >= below.id) count++;
                        }
                    }
                    weights[v] = total == 0 ? 0f : count / (float)total;
                }
                split(tile, below.terrainRegion(tile.x, tile.y), below.isLiquid ? sunkenLiquid : sunkenGround);
            }
        }

        //ores and other things that do not blend
        if(floor.isLiquid && floor.cacheLayer == layer && tile.overlay() != Blocks.air && sunken(tile) == null){
            floor.drawOverlay(tile);
            full(tile, floor.terrainRegion(tile.x, tile.y), liquid, Color.toFloatBits(1f, 1f, 1f, 1f - floor.overlayAlpha));
        }
    }

    /** @return how much of the area around a corner is covered by a floor or something above it. Every corner is shared by one, two or four tiles. */
    private float weight(int corner, Floor floor, CacheLayer layer, boolean same){
        int vx = corner % 3, vy = corner / 3, total = 0, count = 0;
        for(int y = Math.min(vy, 1); y <= Math.max(vy, 1); y++){
            for(int x = Math.min(vx, 1); x <= Math.max(vx, 1); x++){
                Block other = around[y * 3 + x];
                if(other == null || (same && other.cacheLayer != layer)) continue;
                total++;
                if(other.cacheLayer.id > layer.id || (other.cacheLayer == layer && other.id >= floor.id)) count++;
            }
        }
        return total == 0 ? 0f : count / (float)total;
    }

    /** @return the wall at a tile, if it has a large texture. */
    private static @Nullable StaticWall wallAt(@Nullable Tile tile){
        return tile != null && tile.block() instanceof StaticWall w && w.terrain != null ? w : null;
    }

    /** Draws walls. This also has to be called for the tiles next to them, as they reach beyond their borders. */
    void drawWall(Tile tile){
        found.clear();
        for(int i = 0; i < 9; i++){
            StaticWall other = wallAt(world.tile(tile.x + i % 3 - 1, tile.y + i / 3 - 1));
            around[i] = other;
            if(other != null && !found.contains(other)) found.add(other);
        }
        if(found.size == 0 || (around[4] == null && tile.block().fillsTile && tile.block().isStatic())) return;
        if(found.size > 1) found.sort(b -> b.id);

        for(int k = 0; k < found.size; k++){
            var block = (StaticWall)found.get(k);
            for(int v = 0; v < 9; v++){
                int vx = v % 3, vy = v / 3, total = 0, count = 0;
                for(int y = Math.min(vy, 1); y <= Math.max(vy, 1); y++){
                    for(int x = Math.min(vx, 1); x <= Math.max(vx, 1); x++){
                        Block other = around[y * 3 + x];
                        total++;
                        if(other != null && other.id >= block.id) count++;
                    }
                }
                weights[v] = count / (float)total;
            }
            split(tile, block.terrain[tile.x % wallTiles][tile.y % wallTiles], wall);
        }

        //a second level further inside
        StaticWall own = (StaticWall)around[4];
        if(own == null || own.crowns != null) return;
        for(int v = 0; v < 9; v++){
            int vx = v % 3, vy = v / 3, total = 0, count = 0;
            for(int y = Math.min(vy, 1); y <= Math.max(vy, 1); y++){
                for(int x = Math.min(vx, 1); x <= Math.max(vx, 1); x++){
                    total++;
                    if(raised(tile.x + x - 1, tile.y + y - 1, own)) count++;
                }
            }
            weights[v] = count / (float)total;
        }
        split(tile, own.terrain[(tile.x + 2) % wallTiles][(tile.y + 1) % wallTiles], ledge);
    }

    /** @return how much of the area around a tile consists of other floors. */
    private static float mixed(int x, int y, Floor floor){
        int count = 0;
        for(int dx = -2; dx <= 2; dx++){
            for(int dy = -2; dy <= 2; dy++){
                Tile other = world.tile(x + dx, y + dy);
                if(other != null && other.floor().terrainFloor() != floor) count++;
            }
        }
        return count / 25f;
    }

    /** @return whether a wall is part of the second level. */
    private static boolean raised(int x, int y, StaticWall wall){
        for(int i = 0; i < 9; i++){
            if(wallAt(world.tile(x + i % 3 - 1, y + i / 3 - 1)) != wall) return false;
        }
        return TerrainDecor.noise(x / 6f, y / 6f, wall.id + 77) > 0.34f;
    }

    /** Draws everything that lies on top of walls or hangs down from them. */
    void drawWallTop(Tile tile){
        if(wallAt(tile) != null && !tile.overlay().wallOre) decor.drawTop(tile);
    }

    private static boolean crowned(@Nullable Tile tile){
        return tile != null && tile.block() instanceof StaticWall wall && wall.crowns != null;
    }

    /** Draws the plant on top of a wall. Plants overlap each other, so this does not look like a grid. */
    void drawCrown(Tile tile, int tier){
        if(!crowned(tile) || tile.overlay().wallOre) return;

        float size = hash(tile.x, tile.y, 901);
        if((int)(size * crownTiers) != tier) return;

        //stay away from everything that is not a part of the forest
        int edges = 0;
        float ox = 0f, oy = 0f;
        for(var d : Geometry.d4){
            if(crowned(tile.nearby(d.x, d.y))) continue;
            edges++;
            ox -= d.x * 0.9f;
            oy -= d.y * 0.9f;
        }
        //clearings
        if(edges == 0 && size < 0.09f) return;

        float jitter = edges == 0 ? 5.6f : 3.2f, scale = edges == 0 ? 0.88f + size * 0.42f : 0.68f + size * 0.34f;
        var regions = ((StaticWall)tile.block()).crowns;
        var region = regions[(int)(hash(tile.x, tile.y, 902) * regions.length)];
        float x = tile.worldx() + ox + (hash(tile.x, tile.y, 903) - 0.5f) * jitter, y = tile.worldy() + oy + (hash(tile.x, tile.y, 904) - 0.5f) * jitter;
        float w = region.width * region.scl() * scale / 2f, h = region.height * region.scl() * scale / 2f, data = data(1f, plain, 0.2f);
        floors.vertex(x - w, y - h, Color.whiteFloatBits, data, region.u, region.v2);
        floors.vertex(x - w, y + h, Color.whiteFloatBits, data, region.u, region.v);
        floors.vertex(x + w, y + h, Color.whiteFloatBits, data, region.u2, region.v);
        floors.vertex(x + w, y - h, Color.whiteFloatBits, data, region.u2, region.v2);
    }

    /** Draws a tile as four parts, based on the weights of its corners. */
    private void split(Tile tile, TextureRegion region, int type){
        boolean any = false, all = true;
        for(float w : weights){
            any |= w > 0f;
            all &= w >= 1f;
        }
        if(!any) return;
        if(all){
            full(tile, region, type);
            return;
        }

        for(int q = 0; q < 4; q++){
            //starts at the center, so that all parts are split into triangles in a symmetrical way
            int cx = q % 2 * 2, cy = q / 2 * 2;
            if(weights[4] + weights[3 + cx] + weights[cy * 3 + cx] + weights[cy * 3 + 1] <= 0f) continue;
            vertex(tile, region, 1, 1, type);
            vertex(tile, region, 1, cy, type);
            vertex(tile, region, cx, cy, type);
            vertex(tile, region, cx, 1, type);
        }
    }

    private void vertex(Tile tile, TextureRegion region, int x, int y, int type){
        //has to be exact, just like full tiles: anything that reaches into the next tile would be visible as a line on top of it
        float r = tilesize / 2f;
        floors.vertex(tile.worldx() + (x - 1) * r, tile.worldy() + (y - 1) * r, Color.whiteFloatBits, data(weights[y * 3 + x], type, 0f),
            Mathf.lerp(region.u, region.u2, x / 2f), Mathf.lerp(region.v2, region.v, y / 2f));
    }

    private void full(Tile tile, TextureRegion region, int type){
        full(tile, region, type, Color.whiteFloatBits);
    }

    private void full(Tile tile, TextureRegion region, int type, float color){
        float x = tile.worldx(), y = tile.worldy(), r = tilesize / 2f, data = data(1f, type, 0f);
        floors.vertex(x - r, y - r, color, data, region.u, region.v2);
        floors.vertex(x - r, y + r, color, data, region.u, region.v);
        floors.vertex(x + r, y + r, color, data, region.u2, region.v);
        floors.vertex(x + r, y - r, color, data, region.u2, region.v2);
    }

    static float data(float weight, int type, float sway){
        return Color.toFloatBits(weight, type / 32f, sway, 1f);
    }

    /** Draws everything that lies on top of the floor. */
    void drawDetails(Tile tile){
        tile.floor().drawTerrainTop(tile);

        if(tile.overlay() != Blocks.air && !tile.floor().isLiquid){
            if(tile.overlay() != Blocks.pebbles) tile.floor().drawOverlay(tile);
        }

        decor.draw(tile);
    }
}

package mindustry.tools;

import arc.files.*;
import arc.graphics.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.graphics.*;

import java.util.*;
import java.util.concurrent.*;

/**
 * Generates large seamless ground textures, which replace the few single-tile variants of each natural floor and wall.
 * <br>
 * The colors are taken from the original sprites, so every biome keeps its look on the minimap and in the editor. Everything is made out of a
 * height map that is lit from the top right, just like all other sprites in the game.
 */
public class TerrainSprites{
    /** Resolution of the generated textures; sprites for the standard atlas are half of that. */
    static final int tile = 64;
    /** Size of a floor and wall texture in tiles. These have to be the same as in TerrainRenderer. */
    static final int floorTiles = 8, wallTiles = 4;
    /** Every texture continues beyond its borders by this many pixels, as filtering would show seams otherwise. */
    static final int border = 16;
    static final float lx = Sun.lightX, ly = -Sun.lightY;

    static Fi source, normal, high;
    static final ConcurrentSkipListSet<String> names = new ConcurrentSkipListSet<>();

    interface Task{
        void run() throws Exception;
    }

    /** Arguments: raw sprite folder, target folder, high resolution target folder, list of upscaled sprites to append to. */
    public static void main(String[] args) throws Exception{
        source = Fi.get(args[0]).child("blocks");
        normal = Fi.get(args[1]).child("blocks/environment");
        high = Fi.get(args[2]).child("blocks/environment");
        String only = args.length > 4 ? args[4] : null;
        long time = Time.millis();

        var tasks = new Seq<Task>();
        floors(tasks);
        walls(tasks);
        TerrainDetails.add(tasks);

        var executor = Executors.newFixedThreadPool(OS.cores);
        var futures = new ArrayList<Future<?>>();
        for(var task : tasks) futures.add(executor.submit(() -> {
            task.run();
            return null;
        }));
        for(var f : futures) f.get();
        executor.shutdown();

        Fi list = Fi.get(args[3]);
        var all = new TreeSet<>(Arrays.asList(list.exists() ? list.readString().split("\n") : new String[0]));
        all.addAll(names);
        all.remove("");
        list.writeString(String.join("\n", all));
        Log.info("Generated @ terrain sprites in @s.", names.size(), (Time.millis() - time) / 1000f);
    }

    static void floors(Seq<Task> tasks){
        floor(tasks, "stone", t -> { t.ground(1f); t.plates(9, 0.055f, 0f, 1f, -0.12f); t.stones(46, 4f, 10f, 1, 1f); });
        floor(tasks, "crater-stone", t -> { t.ground(1f); t.craters(20, 14f, 40f); t.stones(36, 4f, 9f, 1, 1f); });
        floor(tasks, "char", t -> { t.ground(1f); t.plates(12, 0.07f, 0f, 1f, 0f); t.stones(36, 4f, 9f, 1, 1f); });
        floor(tasks, "basalt", t -> { t.ground(1f); t.columns(12, 0.08f, 0f, 0.05f); t.stones(40, 4f, 9f, 1, 1f); });
        floor(tasks, "hotrock", t -> { t.ground(1f); t.columns(12, 0.09f, 0f, 0.5f); t.glow(0.05f, 0.1f, 1, 2); });
        floor(tasks, "magmarock", t -> { t.ground(1f); t.columns(10, 0.12f, 0f, 1f); t.glow(-0.1f, 0.17f, 1, 2); });
        floor(tasks, "sand-floor", t -> { t.ground(0.8f); t.ripples(10f, 1f, 0.36f); t.stones(14, 4f, 7f, 1, 1f); });
        floor(tasks, "darksand", t -> { t.ground(0.9f); t.ripples(11f, 1f, 0.45f); t.stones(24, 4f, 8f, 1, 1f); });
        floor(tasks, "dirt", t -> { t.ground(1f); t.clumps(15, 1f); t.stones(30, 4f, 9f, 1, 1f); });
        floor(tasks, "mud", t -> { t.ground(1f); t.clumps(11, 0.7f); t.shine(0.2f); });
        floor(tasks, "dacite", t -> { t.ground(1f); t.plates(7, 0.045f, 0f, 0.8f, -0.12f); t.stones(54, 3.5f, 9f, 1, 1f); });
        floor(tasks, "rhyolite", t -> { t.ground(0.6f); t.terraces(4, 6f, 1f, 0.45f); t.stones(26, 4f, 8f, 1, 1f); });
        floor(tasks, "rhyolite-crater", t -> { t.ground(0.6f); t.terraces(4, 5f, 1f, 0.35f); t.craters(18, 14f, 38f); });
        floor(tasks, "rough-rhyolite", t -> { t.ground(0.8f); t.plates(13, 0.07f, 0f, 1f, 0.35f); t.stones(30, 4f, 8f, 1, 1f); });
        floor(tasks, "regolith", t -> { t.ground(0.6f); t.terraces(4, 5f, 1f, 0.3f); t.stones(30, 4f, 9f, 1, 1f); });
        floor(tasks, "yellow-stone", t -> { t.ground(1f); t.plates(8, 0.05f, 0f, 0.9f, -0.05f); t.stones(44, 4f, 11f, 1, 1f); });
        floor(tasks, "yellow-stone-plates", t -> { t.ground(0.7f); t.plates(7, 0.06f, 0f, 1f, 1f); });
        floor(tasks, "carbon-stone", t -> { t.ground(1f); t.plates(10, 0.055f, 0f, 1f, 0.05f); t.stones(36, 4f, 9f, 1, 1f); });
        floor(tasks, "ferric-stone", t -> { t.ground(1f); t.plates(9, 0.055f, 0f, 1f, -0.02f); t.stones(40, 4f, 9f, 1, 1f); });
        floor(tasks, "ferric-craters", t -> { t.ground(1f); t.craters(22, 13f, 36f); t.stones(26, 4f, 8f, 1, 1f); });
        floor(tasks, "beryllic-stone", t -> { t.ground(1f); t.plates(10, 0.055f, 0f, 1f, 0f); t.stones(40, 4f, 10f, 1, 1f); });
        floor(tasks, "crystalline-stone", t -> { t.ground(1f); t.plates(9, 0.05f, 0f, 0.9f, 0f); t.crystals(20, 9f, 17f, 1); });
        floor(tasks, "crystal-floor", t -> { t.ground(0.7f); t.plates(8, 0.055f, 0f, 0.8f, 0.6f); t.crystals(26, 9f, 19f, 1); });
        floor(tasks, "red-stone", t -> { t.ground(1f); t.diamonds(9, 0.05f, 0f, -0.1f); t.stones(34, 4f, 9f, 1, 1f); });
        floor(tasks, "dense-red-stone", t -> { t.ground(0.7f); t.diamonds(8, 0.065f, 0f, 1f); });
        floor(tasks, "red-ice", t -> { t.ground(0.4f); t.ice(0.75f); });
        floor(tasks, "ice", t -> { t.ground(0.4f); t.ice(0.85f); });
        floor(tasks, "arkyic-stone", t -> { t.ground(0.6f); t.terraces(4, 5f, 1f, 0.35f); t.clumps(14, 0.6f); });
        floor(tasks, "redmat", t -> { t.ground(1f); t.fibers(330, 34f, 1); });
        floor(tasks, "bluemat", t -> { t.ground(1f); t.fibers(330, 34f, 1); });
        floor(tasks, "grass", t -> { t.ground(1f); t.blades(420, 12f, 1); });
        floor(tasks, "salt", t -> { t.ground(0.6f); t.crust(9, 0.1f); });
        floor(tasks, "snow", t -> { t.ground(0.4f); t.drifts(1f); });
        floor(tasks, "ice-snow", t -> { t.ground(0.3f); t.ice(0.6f); t.snowCover(0.02f); });
        floor(tasks, "shale", t -> { t.ground(0.8f); t.slabs(8, 0.055f, 0f); t.stones(24, 4f, 8f, 1, 1f); });
        floor(tasks, "moss", t -> { t.ground(1f); t.clumps(13, 0.9f); t.bumps(130, 4f, 10f, 1); });
        floor(tasks, "spore-moss", t -> { t.ground(1f); t.clumps(13, 0.9f); t.bumps(130, 4f, 10f, 1); t.bumps(30, 6f, 13f, 2); });

        for(String name : new String[]{"deep-water", "shallow-water", "tainted-water", "deep-tainted-water"}){
            floor(tasks, name, t -> { t.ground(0.7f); t.waves(0.75f); });
        }

        //a second kind of each ground, for patches inside large areas; colors stay close to the first one
        alt(tasks, "sand-floor", 0.93f, t -> { t.ground(0.8f); t.plates(10, 0.045f, 0f, 0.7f, 0.12f); t.stones(46, 3.5f, 9f, 1, 1f); });
        alt(tasks, "darksand", 1.14f, t -> { t.ground(1f); t.clumps(9, 0.6f); t.stones(120, 3f, 9f, 1, 1f); });
        alt(tasks, "stone", 0.94f, t -> { t.ground(1f); t.clumps(12, 0.6f); t.stones(150, 4f, 12f, 1, 1f); });
        alt(tasks, "dirt", 1.08f, t -> { t.ground(1f); t.plates(10, 0.055f, 0f, 1f, 0.35f); t.stones(26, 3.5f, 8f, 1, 1f); });
        alt(tasks, "mud", 1.12f, t -> { t.ground(1f); t.plates(9, 0.05f, 0f, 0.8f, 0.4f); });
        alt(tasks, "grass", 0.88f, t -> { t.ground(1f); t.clumps(11, 0.7f); t.blades(900, 15f, 1); });
        alt(tasks, "snow", 0.95f, t -> { t.ground(0.6f); t.crust(7, 0.055f); t.stones(16, 3f, 7f, 1, 0.7f); });
        alt(tasks, "ice", 1.03f, t -> { t.ground(0.4f); t.ice(0.4f); t.snowCover(0.12f); });
        alt(tasks, "ice-snow", 0.96f, t -> { t.ground(0.5f); t.drifts(1f); t.stones(20, 3f, 8f, 1, 0.8f); });
        alt(tasks, "salt", 0.95f, t -> { t.ground(0.8f); t.plates(6, 0.045f, 0f, 0.45f, 0.2f); });
        alt(tasks, "shale", 1.10f, t -> { t.ground(0.9f); t.slabs(5, 0.05f, 0f); t.stones(60, 3f, 9f, 1, 1f); });
        alt(tasks, "basalt", 1.12f, t -> { t.ground(1f); t.clumps(10, 0.8f); t.stones(120, 3f, 9f, 1, 1f); });
        alt(tasks, "char", 1.14f, t -> { t.ground(1f); t.clumps(8, 0.9f); t.stones(50, 3f, 8f, 1, 1f); });
        alt(tasks, "dacite", 0.93f, t -> { t.ground(1f); t.stones(170, 3.5f, 11f, 1, 1f); });
        alt(tasks, "moss", 1.12f, t -> { t.ground(1f); t.clumps(8, 1f); t.bumps(320, 3f, 8f, 1); });
        alt(tasks, "spore-moss", 1.14f, t -> { t.ground(1f); t.clumps(9, 0.8f); t.fibers(300, 24f, 1); });
        alt(tasks, "rhyolite", 0.93f, t -> { t.ground(0.8f); t.plates(9, 0.05f, 0f, 0.8f, 0.1f); t.stones(70, 3.5f, 9f, 1, 1f); });
        alt(tasks, "regolith", 0.94f, t -> { t.ground(0.8f); t.craters(16, 10f, 26f); t.stones(60, 3f, 8f, 1, 1f); });
        alt(tasks, "yellow-stone", 0.93f, t -> { t.ground(0.8f); t.terraces(5, 5f, 1f, 0.3f); t.stones(70, 3f, 9f, 1, 1f); });
        alt(tasks, "carbon-stone", 1.12f, t -> { t.ground(1f); t.stones(140, 3.5f, 10f, 1, 1f); });
        alt(tasks, "beryllic-stone", 0.93f, t -> { t.ground(1f); t.clumps(10, 0.8f); t.stones(90, 3.5f, 10f, 1, 1f); });
        alt(tasks, "arkyic-stone", 1.08f, t -> { t.ground(1f); t.clumps(9, 0.8f); t.bumps(200, 3f, 8f, 1); });
        alt(tasks, "red-stone", 0.92f, t -> { t.ground(1f); t.stones(140, 3.5f, 10f, 1, 1f); });

        shallow(tasks, "sand-water", "sand-floor", "shallow-water");
        shallow(tasks, "darksand-water", "darksand", "shallow-water");
        shallow(tasks, "darksand-tainted-water", "darksand", "tainted-water");
    }

    static void walls(Seq<Task> tasks){
        for(String name : new String[]{"stone", "dirt", "dacite", "ice", "snow", "dune", "regolith", "yellow-stone", "rhyolite", "carbon", "ferric-stone",
        "beryllic-stone", "arkyic", "crystalline-stone", "red-ice", "red-stone", "sand", "salt", "shale", "spore", "graphitic"}){
            String full = name + "-wall";
            tasks.add(() -> {
                var t = new Terrain(wallTiles, full, palette("environment", full));
                boolean soft = name.equals("sand") || name.equals("dune") || name.equals("regolith") || name.equals("snow") || name.equals("dirt");
                t.cliffs(soft ? 4 : 5, soft ? 0.6f : 1f);
                if(name.equals("spore")) t.bumps(16, 6f, 12f, 3);
                if(name.equals("graphitic")) t.crystals(14, 8f, 18f, 3);
                if(name.equals("crystalline-stone")) t.crystals(9, 8f, 18f, 0);
                t.save(full + "-terrain");
            });
        }

        //leaves and needles that are visible between plants
        undergrowth(tasks, "shrubs", new float[][]{{0.17f, 0.34f, 0.19f}, {0.20f, 0.39f, 0.21f}, {0.24f, 0.44f, 0.24f}, {0.30f, 0.51f, 0.28f}});
        undergrowth(tasks, "pine", new float[][]{{0.10f, 0.20f, 0.15f}, {0.12f, 0.23f, 0.16f}, {0.14f, 0.27f, 0.18f}, {0.17f, 0.31f, 0.20f}});
        undergrowth(tasks, "snow-pine", new float[][]{{0.20f, 0.29f, 0.33f}, {0.23f, 0.33f, 0.37f}, {0.27f, 0.38f, 0.42f}, {0.44f, 0.54f, 0.61f}});
        undergrowth(tasks, "spore-pine", new float[][]{{0.17f, 0.09f, 0.22f}, {0.20f, 0.11f, 0.25f}, {0.24f, 0.13f, 0.29f}, {0.29f, 0.16f, 0.34f}});
    }

    static void undergrowth(Seq<Task> tasks, String name, float[][] colors){
        tasks.add(() -> {
            var t = new Terrain(wallTiles, name, colors);
            t.leaves(420, 13f);
            t.save(name + "-terrain");
        });
    }

    static void floor(Seq<Task> tasks, String name, arc.func.Cons<Terrain> builder){
        tasks.add(() -> {
            var t = new Terrain(floorTiles, name, palette("environment", name));
            builder.get(t);
            t.save(name + "-terrain");
            if(name.equals("sand-floor") || name.equals("darksand")) bases.put(name, t);
        });
    }

    static void alt(Seq<Task> tasks, String name, float tone, arc.func.Cons<Terrain> builder){
        tasks.add(() -> {
            float[][] colors = palette("environment", name).clone();
            for(int i = 0; i < colors.length; i++) colors[i] = TerrainDetails.tone(colors[i], tone);
            var t = new Terrain(floorTiles, name + "-alt", colors);
            builder.get(t);
            t.save(name + "-alt-terrain");
        });
    }

    static final ConcurrentHashMap<String, Terrain> bases = new ConcurrentHashMap<>();

    /** Ground that is visible through shallow water. */
    static void shallow(Seq<Task> tasks, String name, String base, String liquid){
        tasks.add(() -> {
            var t = new Terrain(floorTiles, base, palette("environment", base));
            t.ground(0.9f);
            t.ripples(8f, 1f, 0.34f);
            t.stones(26, 4f, 9f, 1, 1f);
            t.light();
            float[] c = palette("environment", liquid)[0];
            for(int i = 0; i < t.size * t.size; i++){
                for(int k = 0; k < 3; k++) t.color[k][i] = Mathf.lerp(t.color[k][i], c[k], 0.38f);
            }
            t.save(name + "-terrain");
        });
    }

    /** @return colors of a sprite and its variants, beginning with the most common one. Always has at least 4 entries. */
    static float[][] palette(String folder, String name){
        var counts = new IntIntMap();
        for(int i = 0; i <= 5; i++){
            Fi file = source.child(folder).child(name + (i == 0 ? "" : i) + ".png");
            if(!file.exists()) continue;
            Pixmap map = new Pixmap(file);
            map.each((x, y) -> {
                int c = map.getRaw(x, y);
                if((c & 0xff) == 0xff) counts.increment(c, 0, 1);
            });
            map.dispose();
        }
        if(counts.size == 0) throw new RuntimeException("No colors found for " + name);

        var list = new Seq<int[]>();
        for(var e : counts) list.add(new int[]{e.key, e.value});
        list.sort(a -> -a[1]);
        float[][] out = new float[Math.max(list.size, 4)][];
        for(int i = 0; i < out.length; i++){
            int c = list.get(Math.min(i, list.size - 1))[0];
            out[i] = new float[]{(c >>> 24) / 255f, ((c >>> 16) & 0xff) / 255f, ((c >>> 8) & 0xff) / 255f};
        }
        return out;
    }

    static float luminance(float[] c){
        return c[0] * 0.299f + c[1] * 0.587f + c[2] * 0.114f;
    }

    /** Writes a sprite in both resolutions. The size has to be even. */
    static void write(String name, Pixmap map, boolean both){
        high.mkdirs();
        high.child(name + ".png").writePng(map);
        names.add("2 " + name);
        if(both){
            Pixmap small = new Pixmap(map.width / 2, map.height / 2);
            small.each((x, y) -> {
                float r = 0f, g = 0f, b = 0f, a = 0f;
                for(int i = 0; i < 4; i++){
                    int c = map.getRaw(x * 2 + i % 2, y * 2 + i / 2), ca = c & 0xff;
                    r += (c >>> 24) * ca;
                    g += ((c >>> 16) & 0xff) * ca;
                    b += ((c >>> 8) & 0xff) * ca;
                    a += ca;
                }
                if(a > 0f) small.setRaw(x, y, Color.packRgba((int)(r / a), (int)(g / a), (int)(b / a), (int)(a / 4f)));
            });
            normal.mkdirs();
            normal.child(name + ".png").writePng(small);
            small.dispose();
        }
    }

    /** A square area that repeats in both directions. */
    static class Terrain{
        final int tiles, size, seed;
        final float[][] palette;
        final float[][] color;
        final float[] height;
        /** Amount of light that a pixel emits by itself; it is not shaded there. */
        final float[] emit;
        /** Distance to the closest crack; used to fill them. */
        final float[] gap;
        final Rand rand;
        boolean lit;

        Terrain(int tiles, String name, float[][] palette){
            this.tiles = tiles;
            this.palette = palette;
            size = tiles * tile;
            seed = name.hashCode() & 0xffff;
            rand = new Rand(name.hashCode());
            color = new float[3][size * size];
            height = new float[size * size];
            emit = new float[size * size];
            gap = new float[size * size];
            Arrays.fill(gap, 1f);
            for(int k = 0; k < 3; k++) Arrays.fill(color[k], palette[0][k]);
        }

        interface Each{
            void get(int i, float u, float v);
        }

        /** Coordinates are in tiles. */
        void each(Each e){
            for(int y = 0; y < size; y++){
                for(int x = 0; x < size; x++) e.get(y * size + x, (x + 0.5f) / tile, (y + 0.5f) / tile);
            }
        }

        void blend(int i, float[] c, float amount){
            for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], c[k], amount);
        }

        void shade(int i, float multiply){
            for(int k = 0; k < 3; k++) color[k][i] *= multiply;
        }

        /** Smooth noise from -1 to 1 that repeats at the borders. Frequency is in cells per texture. */
        float noise(float u, float v, int cells, int id){
            float x = u / tiles * cells, y = v / tiles * cells;
            int ix = Mathf.floor(x), iy = Mathf.floor(y);
            float fx = x - ix, fy = y - iy;
            float sx = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f), sy = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f);
            return Mathf.clamp(1.5f * Mathf.lerp(
                Mathf.lerp(grad(ix, iy, cells, id, fx, fy), grad(ix + 1, iy, cells, id, fx - 1f, fy), sx),
                Mathf.lerp(grad(ix, iy + 1, cells, id, fx, fy - 1f), grad(ix + 1, iy + 1, cells, id, fx - 1f, fy - 1f), sx), sy), -1f, 1f);
        }

        float grad(int x, int y, int cells, int id, float dx, float dy){
            float angle = hash(Mathf.mod(x, cells), Mathf.mod(y, cells), id) * Mathf.PI2;
            return (float)Math.cos(angle) * dx + (float)Math.sin(angle) * dy;
        }

        float hash(int x, int y, int id){
            int n = x * 374761393 + y * 668265263 + (id + seed * 31) * 1274126177;
            n = (n ^ (n >>> 13)) * 1274126177;
            n = (n ^ (n >>> 15)) * 1103515245;
            return ((n ^ (n >>> 16)) & 0xffff) / 65536f;
        }

        float fbm(float u, float v, int cells, int octaves, int id){
            float sum = 0f, amp = 1f, total = 0f;
            for(int i = 0; i < octaves; i++){
                sum += noise(u, v, cells << i, id + i * 17) * amp;
                total += amp;
                amp *= 0.5f;
            }
            return sum / total;
        }

        /** Results of the last cell() call: distance to the border, identifier, offset from the center. */
        float cellEdge, cellHash, cellX, cellY;

        /** Finds the closest point of an uneven grid. */
        void cell(float u, float v, int cells, float jitter, int id, boolean diamond){
            float x = u / tiles * cells, y = v / tiles * cells;
            int ix = Mathf.floor(x), iy = Mathf.floor(y);
            float best = 99f, bx = 0f, by = 0f;
            int hx = 0, hy = 0;
            for(int oy = -2; oy <= 2; oy++){
                for(int ox = -2; ox <= 2; ox++){
                    int cx = Mathf.mod(ix + ox, cells), cy = Mathf.mod(iy + oy, cells);
                    float px = ix + ox + 0.5f + (hash(cx, cy, id) - 0.5f) * jitter + ((cy & 1) == 0 && jitter < 0.5f ? 0.25f : jitter < 0.5f ? -0.25f : 0f) - x;
                    float py = iy + oy + 0.5f + (hash(cx, cy, id + 1) - 0.5f) * jitter - y;
                    float d = diamond ? Math.abs(px) + Math.abs(py) : px * px + py * py;
                    if(d < best){
                        best = d;
                        bx = px;
                        by = py;
                        hx = cx;
                        hy = cy;
                    }
                }
            }
            float edge = 99f;
            for(int oy = -2; oy <= 2; oy++){
                for(int ox = -2; ox <= 2; ox++){
                    int cx = Mathf.mod(ix + ox, cells), cy = Mathf.mod(iy + oy, cells);
                    float px = ix + ox + 0.5f + (hash(cx, cy, id) - 0.5f) * jitter + ((cy & 1) == 0 && jitter < 0.5f ? 0.25f : jitter < 0.5f ? -0.25f : 0f) - x;
                    float py = iy + oy + 0.5f + (hash(cx, cy, id + 1) - 0.5f) * jitter - y;
                    float dx = px - bx, dy = py - by, len = dx * dx + dy * dy;
                    if(len < 0.0001f) continue;
                    if(diamond){
                        edge = Math.min(edge, (Math.abs(px) + Math.abs(py) - best) * 0.5f);
                    }else{
                        edge = Math.min(edge, ((px + bx) * 0.5f * dx + (py + by) * 0.5f * dy) / (float)Math.sqrt(len));
                    }
                }
            }
            cellEdge = edge;
            cellHash = hash(hx, hy, id + 2);
            cellX = -bx;
            cellY = -by;
        }

        static float step(float from, float to, float x){
            float f = Mathf.clamp((x - from) / (to - from));
            return f * f * (3f - 2f * f);
        }

        //region materials

        /** Uneven base color. */
        /** Flat base color with a few large areas of a slightly different tone. */
        void ground(float amount){
            each((i, u, v) -> {
                float large = fbm(u, v, 4, 2, 100), other = fbm(u, v, 5, 2, 200);
                blend(i, palette[1], edge(large - 0.12f) * 0.17f * amount);
                shade(i, 1f - edge(other - 0.18f) * 0.055f * amount);
            });
        }

        /** Sharp but smooth border at 0; for noise with few details. */
        static float edge(float x){
            return step(-0.012f, 0.012f, x);
        }

        /** Broken up stone; only visible in some areas if the coverage is low. */
        void plates(int cells, float width, float tilt, float depth, float coverage){
            each((i, u, v) -> {
                float wx = noise(u, v, 14, 300) * 0.09f, wy = noise(u, v, 14, 340) * 0.09f;
                cell(u + wx, v + wy, cells, 0.8f, 400, false);
                plate(i, width, depth, group(u + wx, v + wy, cells, coverage));
            });
        }

        /** @return whether the last cell is part of a group. Always the same for an entire cell. */
        float group(float u, float v, int cells, float coverage){
            float scale = tiles / (float)cells;
            return fbm(u - cellX * scale, v - cellY * scale, 4, 2, 380) + coverage * 0.8f > 0f ? 1f : 0f;
        }

        /** One flat piece with a dark gap around it. There are only three different tones. */
        void plate(int i, float open, float depth, float mask){
            float gapWidth = Math.max(open, 0.05f);
            float crack = (1f - step(gapWidth * 0.8f, gapWidth * 1.15f, cellEdge)) * mask;
            height[i] += step(gapWidth, gapWidth * 1.9f, cellEdge) * 5f * mask;
            blend(i, palette[1], mask * (1f - crack) * (int)(cellHash * 2.99f) * 0.15f);
            shade(i, 1f - crack * 0.24f * Math.min(depth, 1.1f));
            gap[i] = Math.min(gap[i], cellEdge + (1f - mask));
        }

        /** Columns of cooled lava. */
        void columns(int cells, float width, float tilt, float coverage){
            each((i, u, v) -> {
                float wx = noise(u, v, 16, 300) * 0.04f, wy = noise(u, v, 16, 340) * 0.04f;
                cell(u + wx, v + wy, cells, 0.42f, 400, false);
                plate(i, width, 1.1f, group(u + wx, v + wy, cells, coverage));
            });
        }

        void diamonds(int cells, float width, float tilt, float coverage){
            each((i, u, v) -> {
                float wx = noise(u, v, 14, 300) * 0.03f, wy = noise(u, v, 14, 340) * 0.03f;
                cell(u + wx, v + wy, cells, 0.7f, 400, true);
                plate(i, width, 1.1f, group(u + wx, v + wy, cells, coverage));
            });
        }

        /** Long flat pieces of rock on top of each other. */
        void slabs(int cells, float width, float tilt){
            each((i, u, v) -> {
                //sheared by whole tiles, so that it still repeats
                float a = u + v, b = v * 3f - u;
                float wx = noise(u, v, 12, 300) * 0.1f, wy = noise(u, v, 12, 340) * 0.14f;
                cell(a + wx, b + wy, cells, 0.85f, 400, false);
                plate(i, width, 1f, 1f);
            });
        }

        /** Thin lines that run through everything. */
        void cracks(int cells, float width, float depth){
            each((i, u, v) -> {
                float n = Math.abs(fbm(u, v, cells, 2, 500)) - width * step(-0.1f, 0.4f, noise(u, v, 5, 560)) * 0.6f;
                shade(i, 1f - (1f - step(-0.006f, 0.006f, n)) * 0.2f * Math.min(1f, depth));
            });
        }

        /** Fills cracks with something that glows. */
        void glow(float coverage, float width, int outer, int inner){
            //the hottest color is the brightest one
            float[] hot = palette[0], warm = palette[0];
            for(var c : palette) if(c[0] > hot[0] || (c[0] == hot[0] && c[1] > hot[1])) hot = c;
            for(var c : palette) if(c != hot && c[0] - c[2] > warm[0] - warm[2]) warm = c;
            float[] h = hot, w = warm;
            each((i, u, v) -> {
                float open = width * 1.15f * step(-0.1f, 0.3f, fbm(u, v, 4, 2, 600) - coverage);
                if(open <= 0.02f) return;
                float heat = 1f - step(open * 0.85f, open * 1.05f, gap[i]), core = 1f - step(open * 0.35f, open * 0.5f, gap[i]);
                blend(i, w, heat * 0.85f);
                blend(i, h, core * 0.8f);
                emit[i] = Math.max(emit[i], heat);
            });
        }

        /** Wind-blown ridges. */
        void ripples(float count, float amount, float accent){
            each((i, u, v) -> {
                float warp = fbm(u, v, 4, 2, 700) * 1.5f;
                //the direction has to stay a whole number of waves per texture
                float phase = (u * Math.round(count * 0.6f) + v * Math.round(count * 1.6f)) / tiles + warp;
                float wave = (float)Math.sin(phase * Mathf.PI2);
                //the lines are interrupted, and get thinner towards their ends; the noise can only be sheared by whole tiles, or it would not repeat
                float limit = 0.66f - 0.75f * noise(u + v, v, 10, 740);
                blend(i, palette[1], step(-0.09f, 0.09f, wave - limit) * step(0.05f, 0.2f, 1f - limit) * Math.min(accent * 1.5f, 0.62f));
            });
        }

        /** Short calm lines on the surface of a liquid. */
        void waves(float accent){
            each((i, u, v) -> {
                float warp = noise(u, v, 4, 760) * 0.9f;
                float wave = (float)Math.sin(((u * 2f + v * 9f) / tiles + warp) * Mathf.PI2);
                float limit = 0.90f - 0.85f * noise(u + v, v, 8, 780);
                blend(i, palette[1], step(-0.05f, 0.05f, wave - limit) * accent);
            });
        }

        /** Soft lumps of soil. */
        void clumps(int cells, float amount){
            each((i, u, v) -> {
                cell(u, v, cells, 0.9f, 820, false);
                if(cellHash < 0.45f) return;
                float angle = cellHash * 97f, a = cellX * Mathf.cos(angle) + cellY * Mathf.sin(angle), b = cellY * Mathf.cos(angle) - cellX * Mathf.sin(angle);
                float r = 0.16f + (cellHash - 0.45f) * 0.32f, d = Mathf.len(a, b * 1.7f) - r;
                blend(i, palette[1], (1f - step(-0.02f, 0.03f, d)) * 0.42f * amount);
            });
        }

        /** Layers of rock with visible steps between them. */
        void terraces(int cells, float layers, float depth, float accent){
            each((i, u, v) -> {
                float n = (fbm(u, v, cells, 2, 900) * 0.5f + 0.5f) * layers;
                int layer = Mathf.floor(n);
                float f = n - layer, rise = step(0f, 0.05f, f);
                blend(i, palette[1], (layer % 2 == 0 ? accent * 0.7f : 0.05f));
                //dark line below each step
                shade(i, 1f - (1f - step(0.05f, 0.075f, f)) * rise * 0.13f);
            });
        }

        void drifts(float amount){
            each((i, u, v) -> {
                float warp = fbm(u, v, 4, 2, 1000);
                float n = fbm(u + warp * 0.3f, v + warp * 0.6f, 5, 2, 1010);
                shade(i, 1f - (edge(-n - 0.1f) + edge(-n - 0.3f)) * 0.035f * amount);
                float wave = (float)Math.sin((u * 4f + v * 14f + warp * 5f) / tiles * Mathf.PI2), limit = 0.82f - 0.8f * noise(u + v, v, 9, 1040);
                blend(i, palette[1], step(-0.08f, 0.08f, wave - limit) * 0.7f * amount);
            });
        }

        void ice(float amount){
            float[] light = luminance(palette[1]) > luminance(palette[0]) ? palette[1] : palette[0];
            each((i, u, v) -> {
                shade(i, 1f - edge(fbm(u, v, 4, 2, 1130) - 0.12f) * 0.06f * amount);
                //diagonal reflections in groups of straight lines
                float across = (u + v) / tiles, along = (u - v);
                float s = (float)Math.sin(across * 9f * Mathf.PI2) * 0.55f + (float)Math.sin(across * 23f * Mathf.PI2) * 0.45f;
                float limit = 0.62f - 0.8f * noise(u, v, 6, 1100);
                blend(i, light, step(-0.07f, 0.07f, s - limit) * 0.5f * amount);
                //few clean cracks
                cell(u + noise(u, v, 12, 1140) * 0.12f, v + noise(u, v, 12, 1150) * 0.12f, 4, 0.9f, 1160, false);
                float open = 0.022f * step(-0.15f, 0.25f, noise(u, v, 5, 1170));
                blend(i, new float[]{1f, 1f, 1f}, (1f - step(open * 0.7f, open + 0.006f, cellEdge)) * step(0f, 0.008f, open) * 0.45f * amount);
            });
        }

        void snowCover(float coverage){
            float[] white = palette[0];
            for(var c : palette) if(luminance(c) > luminance(white)) white = c;
            float[] w = white;
            each((i, u, v) -> {
                float n = fbm(u, v, 5, 2, 1200) + coverage;
                blend(i, w, edge(n) * 0.94f);
                shade(i, 1f - (edge(n + 0.05f) - edge(n)) * 0.09f);
                emit[i] *= 1f - edge(n);
            });
        }

        /** Polygons with raised borders, like on dried up lakes. */
        void crust(int cells, float width){
            each((i, u, v) -> {
                cell(u + noise(u, v, 14, 300) * 0.07f, v + noise(u, v, 14, 340) * 0.07f, cells, 0.75f, 400, false);
                float line = 1f - step(width * 0.45f, width * 0.65f, cellEdge);
                shade(i, 0.93f);
                blend(i, palette[1], line * 0.5f + (1f - line) * (int)(cellHash * 2.99f) * 0.07f);
            });
        }

        void craters(int count, float from, float to){
            for(int n = 0; n < count; n++){
                float size = from + (to - from) * Mathf.pow(rand.nextFloat(), 2.2f), cx = rand.random(this.size), cy = rand.random(this.size);
                int id = 1400 + n;
                stamp(cx, cy, size * 1.7f, (i, dx, dy) -> {
                    float angle = Mathf.atan2(dx, dy) / Mathf.PI2;
                    float wobble = 1f + 0.07f * (float)Math.sin(angle * Mathf.PI2 * 3f + id) + 0.03f * (float)Math.sin(angle * Mathf.PI2 * 7f + id * 3f);
                    float d = Mathf.len(dx, dy) / size / wobble;
                    if(d > 1.6f) return;
                    //a flat hole, its lower left wall is lit
                    float soft = 1.4f / size, hole = 1f - step(0.78f - soft, 0.78f + soft, d), rim = (1f - step(1f - soft, 1f + soft, d)) * (1f - hole);
                    float inner = hole * step(0.62f - soft, 0.62f + soft, Mathf.len(dx - lx * size * 0.16f, dy - ly * size * 0.16f) / size / wobble);
                    blend(i, palette[1], rim * 0.42f);
                    shade(i, 1f - hole * 0.2f + inner * 0.1f);
                });
            }
        }

        void shine(float amount){
            each((i, u, v) -> {
                float n = fbm(u, v, 6, 2, 1500);
                blend(i, palette[1], edge(n - 0.22f) * 0.2f);
                shade(i, 1f + edge(n - 0.36f) * amount * 0.4f);
            });
        }

        interface Stamp{
            void get(int i, float dx, float dy);
        }

        /** Runs for every pixel around a point, also on the other side of the texture. */
        void stamp(float cx, float cy, float radius, Stamp s){
            int r = Mathf.ceil(radius) + 1, ix = Mathf.floor(cx), iy = Mathf.floor(cy);
            for(int y = -r; y <= r; y++){
                for(int x = -r; x <= r; x++){
                    s.get(Mathf.mod(iy + y, size) * size + Mathf.mod(ix + x, size), ix + x + 0.5f - cx, iy + y + 0.5f - cy);
                }
            }
        }

        /** Single stones with flat sides. */
        void stones(int count, float from, float to, int tone, float contrast){
            for(int n = 0; n < count; n++){
                float cx = rand.random(size), cy = rand.random(size);
                //in groups, a regular distribution looks artificial
                if(noise(cx / tile, cy / tile, 5, 1600) < rand.range(0.5f)) continue;
                float r = from + (to - from) * Mathf.pow(rand.nextFloat(), 2f);
                float[] c = mix(palette[0], palette[Math.min(tone, palette.length - 1)], 0.45f + rand.nextFloat() * 0.45f);
                facets(cx, cy, r, c, contrast);
            }
        }

        void facets(float cx, float cy, float r, float[] c, float contrast){
            light();
            //round shapes with a lighter top
            float squash = rand.random(0.65f, 0.95f), angle = rand.random(360f), ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle);
            stamp(cx, cy, r * 1.6f, (i, dx, dy) -> {
                float d = Mathf.len(dx * ax + dy * ay, (dy * ax - dx * ay) / squash) - r;
                float cover = Mathf.clamp(0.5f - d);
                if(cover <= 0f) return;
                float ox = dx - lx * r * 0.34f, oy = dy - ly * r * 0.34f;
                float top = Mathf.clamp(0.5f - (Mathf.len(ox * ax + oy * ay, (oy * ax - ox * ay) / squash) - r * 0.8f));
                float shade = Mathf.lerp(0.88f, 1.06f, top);
                for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], Mathf.clamp(c[k] * shade), cover);
            });
        }

        void crystals(int count, float from, float to, int tone){
            light();
            for(int n = 0; n < count; n++){
                float cx = rand.random(size), cy = rand.random(size);
                if(noise(cx / tile, cy / tile, 5, 1700) < rand.range(0.4f)) continue;
                int pieces = rand.random(2, 4);
                float base = rand.random(360f);
                for(int p = 0; p < pieces; p++){
                    float len = rand.random(from, to), angle = base + p * 360f / pieces + rand.range(25f), wide = len * rand.random(0.24f, 0.34f);
                    float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle);
                    float px = cx + ax * len * 0.75f, py = cy + ay * len * 0.75f;
                    float[] c = palette[Math.min(tone, palette.length - 1)];
                    stamp(px - 3f, py + 3.5f, len * 1.2f, (i, dx, dy) -> shade(i, 1f - 0.16f * Mathf.clamp(0.5f - crystal(dx, dy, ax, ay, len, wide))));
                    stamp(px, py, len * 1.2f, (i, dx, dy) -> {
                        float cover = Mathf.clamp(0.5f - crystal(dx, dy, ax, ay, len, wide));
                        if(cover <= 0f) return;
                        float side = Math.signum(dx * -ay + dy * ax), lightSide = side * (-ay * lx + ax * ly);
                        float s = 1f + Math.signum(lightSide) * 0.11f;
                        for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], Mathf.clamp(c[k] * s * 1.08f), cover);
                    });
                }
            }
        }

        static float crystal(float dx, float dy, float ax, float ay, float len, float wide){
            float along = dx * ax + dy * ay, across = Math.abs(dx * -ay + dy * ax);
            float taper = along > 0f ? wide * (1f - along / len) : wide * (1f + along / len * 0.45f);
            return Math.max(across - taper, Math.abs(along) - len);
        }

        void bumps(int count, float from, float to, int tone){
            light();
            float[] c = palette[Math.min(tone, palette.length - 1)];
            for(int n = 0; n < count; n++){
                float cx = rand.random(size), cy = rand.random(size);
                if(noise(cx / tile, cy / tile, 6, 1800 + tone) < rand.range(0.55f)) continue;
                float r = from + (to - from) * Mathf.pow(rand.nextFloat(), 2f);
                facets(cx, cy, r, mix(palette[0], c, 0.55f), 1f);
            }
        }

        void speckles(int count, int tone){
            light();
            float[] c = palette[Math.min(tone, palette.length - 1)];
            for(int n = 0; n < count; n++){
                float r = rand.random(0.7f, 1.7f), bright = rand.random(1f, 1.18f);
                stamp(rand.random(size), rand.random(size), r + 1f, (i, dx, dy) -> {
                    float cover = Mathf.clamp(r + 0.5f - Mathf.len(dx, dy)) * 0.75f;
                    for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], Mathf.clamp(c[k] * bright), cover);
                });
            }
        }

        /** Grass. */
        void blades(int count, float length, int tone){
            light();
            for(int n = 0; n < count; n++){
                float x = rand.random(size), y = rand.random(size);
                //most of the ground stays empty
                if(fbm(x / tile, y / tile, 5, 2, 1900) < rand.range(0.4f)) continue;
                float[] c = rand.chance(0.3f) ? new float[]{palette[0][0] * 0.88f, palette[0][1] * 0.88f, palette[0][2] * 0.88f} : mix(palette[0], palette[tone], 0.75f);
                float len = length * rand.random(0.8f, 1.2f);
                for(int k = -1; k <= 1; k++) stroke(x + k * 3f, y, len * (k == 0 ? 1f : 0.7f), k * 0.5f, 3.6f, c, 1f, 1f);
            }
        }

        /** A curved line that gets thinner. */
        void stroke(float x, float y, float len, float lean, float wide, float[] c, float bright, float opacity){
            int steps = Mathf.ceil(len);
            for(int s = 0; s < steps; s++){
                float f = s / (float)steps, px = x + lean * len * f * f, py = y - len * f, w = wide * (1f - f * 0.85f) * 0.5f;
                stamp(px, py, w + 1f, (i, dx, dy) -> {
                    float cover = Mathf.clamp(w + 0.5f - Mathf.len(dx, dy)) * opacity;
                    for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], Mathf.clamp(c[k] * bright), cover);
                });
            }
        }

        void fibers(int count, float length, int tone){
            light();
            for(int n = 0; n < count; n++){
                float x = rand.random(size), y = rand.random(size), wide = rand.random(4f, 6.5f), bright = rand.chance(0.35f) ? 0.88f : 1f, len = length * rand.random(0.5f, 1.4f);
                float patch = fbm(x / tile, y / tile, 5, 3, 2000);
                float[] c = mix(palette[0], palette[tone], patch > 0f ? 0.6f : 0.3f);
                float angle = rand.random(360f), turn = rand.range(5f);
                for(int s = 0; s < len; s++){
                    float f = s / len, w = wide * (1f - Math.abs(f - 0.5f) * 1.4f) * 0.5f + 0.2f;
                    x += Mathf.cosDeg(angle);
                    y += Mathf.sinDeg(angle);
                    angle += turn;
                    stamp(x, y, w + 1f, (i, dx, dy) -> {
                        float cover = Mathf.clamp(w + 0.5f - Mathf.len(dx, dy)) * 0.8f;
                        for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], Mathf.clamp(c[k] * bright), cover);
                    });
                }
            }
        }

        void leaves(int count, float length){
            float[][] sorted = palette.clone();
            Arrays.sort(sorted, (a, b) -> Float.compare(luminance(a), luminance(b)));
            for(int i = 0; i < size * size; i++) for(int k = 0; k < 3; k++) color[k][i] = sorted[0][k] * 0.8f;
            light();
            for(int n = 0; n < count; n++){
                float level = n / (float)count, x = rand.random(size), y = rand.random(size), len = length * rand.random(0.8f, 1.5f), angle = rand.random(360f);
                float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle), wide = len * 0.42f;
                float lump = fbm(x / tile, y / tile, 5, 2, 2100);
                float[] c = mix(sorted[0], sorted[sorted.length - 1], (int)(Mathf.clamp(level * 0.9f + lump * 0.4f) * 3.99f) / 3f);
                float bright = 0.94f;
                stamp(x - 2f, y + 2.5f, len * 1.2f, (i, dx, dy) -> shade(i, 1f - 0.14f * Mathf.clamp(0.5f - leaf(dx, dy, ax, ay, len, wide))));
                stamp(x, y, len * 1.2f, (i, dx, dy) -> {
                    float cover = Mathf.clamp(0.5f - leaf(dx, dy, ax, ay, len, wide));
                    if(cover <= 0f) return;
                    float across = dx * -ay + dy * ax, side = Math.signum(across) * (-ay * lx + ax * ly);
                    float s = bright * (1f + side * 0.05f);
                    for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(color[k][i], Mathf.clamp(c[k] * s), cover);
                });
            }
        }

        static float leaf(float dx, float dy, float ax, float ay, float len, float wide){
            float along = (dx * ax + dy * ay) / len, across = Math.abs(dx * -ay + dy * ax);
            return Math.abs(along) >= 1f ? 9f : across - wide * (1f - along * along);
        }

        /** Rock faces of walls. Slopes that face the light use the bright color of a sprite, others the dark one. */
        void cliffs(int cells, float sharp){
            float[][] sorted = new float[][]{palette[0], palette[1], palette[2]};
            Arrays.sort(sorted, (a, b) -> Float.compare(luminance(a), luminance(b)));
            each((i, u, v) -> {
                cell(u + noise(u, v, 7, 300) * 0.1f, v + noise(u, v, 7, 340) * 0.1f, cells, 0.8f, 400, false);
                //a flat top, and beveled sides that are either lit or dark
                float len = Math.max(Mathf.len(cellX, cellY), 0.0001f), side = (cellX * lx + cellY * ly) / len;
                float top = step(0.13f, 0.15f, cellEdge), crack = 1f - step(0.018f, 0.032f, cellEdge);
                float level = (int)(cellHash * 2.99f) - 1f;
                float[] flat = mix(sorted[1], level > 0f ? sorted[2] : sorted[0], Math.abs(level) * 0.28f);
                float lit = step(-0.05f, 0.05f, side);
                float[] bevel = mix(mix(flat, sorted[0], 0.6f * sharp), mix(flat, sorted[2], 0.6f * sharp), lit);
                for(int k = 0; k < 3; k++) color[k][i] = Mathf.lerp(bevel[k], flat[k], top) * (1f - crack * 0.26f);
            });
            lit = true;
        }

        //endregion

        static float[] mix(float[] a, float[] b, float f){
            return new float[]{Mathf.lerp(a[0], b[0], f), Mathf.lerp(a[1], b[1], f), Mathf.lerp(a[2], b[2], f)};
        }

        float[][] slopes(){
            float[] out = new float[size * size], ao = new float[size * size];
            for(int y = 0; y < size; y++){
                for(int x = 0; x < size; x++){
                    int l = Mathf.mod(x - 1, size), r = (x + 1) % size, u = Mathf.mod(y - 1, size), d = (y + 1) % size;
                    float dx = (height[y * size + r] - height[y * size + l]) * 0.5f, dy = (height[d * size + x] - height[u * size + x]) * 0.5f;
                    out[y * size + x] = -(dx * lx + dy * ly);
                    int o = 5;
                    float around = height[y * size + (x + o) % size] + height[y * size + Mathf.mod(x - o, size)] + height[(y + o) % size * size + x] + height[Mathf.mod(y - o, size) * size + x];
                    ao[y * size + x] = height[y * size + x] - around / 4f;
                }
            }
            return new float[][]{out, ao};
        }

        /** Turns the height map into light and shadow. Anything that is added later has to bring its own shading. */
        void light(){
            if(lit) return;
            lit = true;
            float[][] slope = slopes();
            for(int i = 0; i < size * size; i++){
                //only fully lit, normal and dark, without anything between
                float s = slope[0][i];
                float m = 1f + step(0.16f, 0.26f, s) * 0.10f - step(0.16f, 0.26f, -s) * 0.10f;
                shade(i, Mathf.lerp(m, 1f, emit[i]));
            }
        }

        void save(String name){
            light();
            int full = size + border * 2;
            Pixmap map = new Pixmap(full, full);
            map.each((x, y) -> {
                int i = Mathf.mod(y - border, size) * size + Mathf.mod(x - border, size);
                map.setRaw(x, y, Color.rgba8888(Mathf.clamp(color[0][i]), Mathf.clamp(color[1][i]), Mathf.clamp(color[2][i]), 1f));
            });
            write(name, map, true);
            map.dispose();
        }
    }

    /** A convex shape with an uneven outline and beveled sides. */
    static class Shape{
        final float[] nx, ny, dist;
        final float radius, bevel;

        Shape(Rand rand, float radius){
            int sides = rand.random(6, 9);
            this.radius = radius;
            bevel = radius * rand.random(0.38f, 0.6f);
            nx = new float[sides];
            ny = new float[sides];
            dist = new float[sides];
            float offset = rand.random(360f), squash = rand.random(0.72f, 1f), turn = rand.random(180f);
            for(int i = 0; i < sides; i++){
                float angle = offset + i * 360f / sides + rand.range(150f / sides);
                nx[i] = Mathf.cosDeg(angle);
                ny[i] = Mathf.sinDeg(angle);
                dist[i] = radius * rand.random(0.78f, 1f) * Mathf.lerp(1f, squash, Math.abs(Mathf.cosDeg(angle - turn)));
            }
        }

        /** @return distance to the outline, negative inside. */
        float distance(float x, float y){
            float d = -999f;
            for(int i = 0; i < nx.length; i++) d = Math.max(d, x * nx[i] + y * ny[i] - dist[i]);
            return d;
        }

        float light(float x, float y, float d){
            if(d < -bevel) return 0.12f;
            float best = -999f;
            int side = 0;
            for(int i = 0; i < nx.length; i++){
                float o = x * nx[i] + y * ny[i] - dist[i];
                if(o > best){
                    best = o;
                    side = i;
                }
            }
            return (nx[side] * lx + ny[side] * ly) * 0.42f + 0.02f;
        }
    }
}

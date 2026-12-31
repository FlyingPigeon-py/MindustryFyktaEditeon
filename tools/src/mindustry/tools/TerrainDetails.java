package mindustry.tools;

import arc.files.*;
import arc.graphics.*;
import arc.math.*;
import arc.struct.*;

import java.util.*;

import static mindustry.tools.TerrainSprites.*;

/** Generates everything that lies on the ground: ores, stones, plants and remains. */
public class TerrainDetails{
    /** Ores are larger than a tile, so that veins do not follow the grid. */
    static final int oreSize = 96;

    static final float[] white = {1f, 1f, 1f}, black = {0f, 0f, 0f};

    static void add(Seq<Task> tasks){
        ore(tasks, "ore-copper", 7, 10f, 14f, 1f, false);
        ore(tasks, "ore-lead", 6, 10f, 15f, 0.9f, false);
        ore(tasks, "ore-scrap", 0, 0f, 0f, 1f, false);
        ore(tasks, "ore-coal", 7, 10f, 16f, 0.66f, false);
        ore(tasks, "ore-titanium", 7, 10f, 15f, 0.62f, true);
        ore(tasks, "ore-thorium", 6, 11f, 15f, 0.85f, true);
        ore(tasks, "ore-beryllium", 6, 10f, 15f, 0.9f, true);
        ore(tasks, "ore-tungsten", 6, 11f, 16f, 0.95f, false);
        ore(tasks, "ore-crystal-thorium", 6, 11f, 17f, 0.5f, true);
        ore(tasks, "ore-wall-thorium", 6, 10f, 14f, 0.6f, true);
        ore(tasks, "ore-wall-beryllium", 6, 9f, 13f, 0.8f, true);
        ore(tasks, "ore-wall-graphite", 6, 9f, 14f, 0.6f, false);
        ore(tasks, "ore-wall-tungsten", 6, 9f, 13f, 0.85f, false);

        //gray sprites get the color of the ground
        many(tasks, "decor-pebbles", 5, 64, (c, i) -> {
            int count = c.rand.random(3, 7);
            for(int n = 0; n < count; n++){
                float r = c.rand.random(3f, i < 2 ? 9f : 6f);
                c.rock(c.near(24f), c.near(24f), r, c.rand.random(0.75f, 1f), new float[]{0.78f, 0.78f, 0.78f}, 0.7f, false);
            }
        });
        many(tasks, "decor-crack", 4, 96, (c, i) -> {
            for(int b = 0, count = c.rand.random(2, 3); b < count; b++){
                float x = c.size / 2f, y = c.size / 2f, angle = c.rand.random(360f) + b * 130f;
                for(int s = 0; s < 34; s++){
                    float wide = 1.1f * (1f - s / 34f) + 0.2f;
                    c.disc(x - 0.9f, y + 1.1f, wide, white, 0.16f);
                    c.disc(x, y, wide, black, 0.3f);
                    if(s % 6 == 0) angle += c.rand.range(38f);
                    x += Mathf.cosDeg(angle) * 1.2f;
                    y += Mathf.sinDeg(angle) * 1.2f;
                }
            }
        });
        many(tasks, "decor-crystal", 4, 64, (c, i) -> {
            for(int n = 0, count = c.rand.random(2, 5); n < count; n++){
                float angle = c.rand.random(360f), len = n == 0 ? 0f : c.rand.random(8f, 14f), r = c.rand.random(5f, 8.5f);
                float x = c.size / 2f + Mathf.cosDeg(angle) * len, y = c.size / 2f + Mathf.sinDeg(angle) * len;
                c.shadow(x, y, r * 0.6f, r * 1.7f, 0.9f);
                c.gem(x, y, r, angle, n == 0 ? 0.12f : 0.6f, new float[]{0.92f, 0.94f, 0.96f});
            }
        });

        float[][] grass = palette("environment", "grass"), moss = palette("environment", "moss"), spore = palette("environment", "spore-moss");
        many(tasks, "decor-grass", 6, 64, (c, i) -> c.tuft(c.rand.random(5, 8), 12f, 22f, tone(grass[0], 0.84f), tone(grass[1], i % 2 == 0 ? 1.08f : 0.98f)));
        many(tasks, "decor-dry-grass", 5, 64, (c, i) -> c.tuft(c.rand.random(4, 7), 11f, 22f, new float[]{0.55f, 0.44f, 0.28f}, new float[]{0.80f, 0.68f, 0.43f}));
        many(tasks, "decor-spore-grass", 5, 64, (c, i) -> c.tuft(c.rand.random(4, 7), 11f, 21f, tone(spore[0], 0.6f), new float[]{0.66f, 0.42f, 0.78f}));
        many(tasks, "decor-reed", 4, 80, (c, i) -> {
            c.tuft(c.rand.random(6, 8), 20f, 34f, new float[]{0.24f, 0.33f, 0.16f}, new float[]{0.58f, 0.68f, 0.32f});
            float offset = c.rand.random(360f);
            for(int n = 0; n < 2 + i % 2; n++){
                //the heads are closer to the viewer than the leaves
                float angle = offset + n * 130f + c.rand.range(25f), len = c.rand.random(7f, 16f), x = c.size / 2f + Mathf.cosDeg(angle) * len, y = c.size / 2f + Mathf.sinDeg(angle) * len;
                c.shadow(x, y, 6f, 6f, 1.2f);
                c.oval(x, y, 4.8f, 3.4f, angle, new float[]{0.42f, 0.25f, 0.13f});
                c.disc(x + Mathf.cosDeg(angle) * 1.4f, y + Mathf.sinDeg(angle) * 1.4f, 1.3f, new float[]{0.66f, 0.46f, 0.27f}, 1f);
            }
        });

        float[][] petals = {{0.96f, 0.94f, 0.88f}, {0.98f, 0.80f, 0.30f}, {0.72f, 0.56f, 0.95f}, {0.95f, 0.48f, 0.50f}, {0.45f, 0.65f, 0.98f}, {0.96f, 0.94f, 0.88f}};
        many(tasks, "decor-flower", petals.length, 64, (c, i) -> {
            c.tuft(6, 8f, 14f, tone(grass[0], 0.7f), grass[1]);
            for(int n = 0, count = c.rand.random(2, 5); n < count; n++) c.flower(c.near(19f), c.near(19f), c.rand.random(4f, 6f), petals[i]);
        });
        many(tasks, "decor-leaves", 4, 72, (c, i) -> c.leaves(c.rand.random(5, 7), 14f, 24f, tone(grass[0], 0.84f), tone(grass[1], 1.06f)));
        many(tasks, "decor-spore-leaves", 4, 72, (c, i) -> c.leaves(c.rand.random(5, 6), 13f, 24f, tone(spore[0], 0.7f), new float[]{0.60f, 0.36f, 0.70f}));
        many(tasks, "decor-moss-lump", 4, 64, (c, i) -> {
            for(int n = 0; n < 9; n++) c.fluff(c.near(18f), c.near(18f), c.rand.random(4f, 9f), tone(moss[0], c.rand.random(0.9f, 1.25f)));
        });
        many(tasks, "decor-mushroom", 4, 64, (c, i) -> {
            for(int n = 0, count = c.rand.random(2, 5); n < count; n++) c.mushroom(c.near(18f), c.near(18f), c.rand.random(4.5f, 9f), i % 2 == 0 ? new float[]{0.62f, 0.30f, 0.72f} : new float[]{0.80f, 0.44f, 0.60f});
        });
        many(tasks, "decor-shell", 4, 48, (c, i) -> {
            if(i == 3){
                c.star(24f, 24f, 11f, new float[]{0.88f, 0.48f, 0.32f});
            }else{
                for(int n = 0; n <= i; n++) c.shell(c.near(12f), c.near(12f), c.rand.random(5f, 8f), c.rand.random(360f), n % 2 == 0 ? new float[]{0.96f, 0.86f, 0.78f} : new float[]{0.90f, 0.70f, 0.66f});
            }
        });
        many(tasks, "decor-lily", 4, 64, (c, i) -> {
            for(int n = 0, count = c.rand.random(1, 3); n < count; n++) c.lily(c.near(18f), c.near(18f), c.rand.random(8f, 13f), c.rand.random(360f), new float[]{0.36f, 0.56f, 0.26f});
            if(i == 0) c.flower(c.near(8f), c.near(8f), 7f, new float[]{0.98f, 0.80f, 0.90f});
        });
        many(tasks, "decor-twig", 4, 80, (c, i) -> {
            float angle = c.rand.random(360f);
            c.branch(c.size / 2f - Mathf.cosDeg(angle) * 18f, c.size / 2f - Mathf.sinDeg(angle) * 18f, angle, 34f, 2.6f, 3, new float[]{0.50f, 0.40f, 0.30f});
        });
        many(tasks, "decor-bone", 3, 96, (c, i) -> c.bones(i));

        //larger things; gray ones get their color in the game
        float[][] wood = {{0.52f, 0.44f, 0.37f}, {0.60f, 0.53f, 0.46f}};
        many(tasks, "scenery-dead-tree", 4, 256, (c, i) -> c.deadTree(i % 2 == 0 ? 92f : 74f, 5 + i % 2, wood[i % 2]));
        many(tasks, "scenery-stump", 2, 80, (c, i) -> c.stump(17f + i * 4f, wood[0]));
        many(tasks, "scenery-log", 3, 192, (c, i) -> c.log(58f + i * 9f, 10f + i * 1.5f, wood[i % 2]));
        many(tasks, "scenery-rocks", 4, 160, (c, i) -> {
            float[] gray = {0.78f, 0.78f, 0.78f};
            for(int n = 0, count = 6 + i; n < count; n++) c.rock(c.near(52f), c.near(46f), c.rand.random(4f, 10f), c.rand.random(0.75f, 1f), gray, 0.8f, false);
            for(int n = 0, count = 2 + i % 2; n < count; n++) c.rock(c.near(24f), c.near(20f), c.rand.random(16f, 23f), 0.9f, gray, 0.85f, false);
        });
        many(tasks, "scenery-ribs", 1, 256, (c, i) -> c.skeleton());
        glowing(tasks, "scenery-crystals", 4, 144, (c, i) -> {
            float cx = c.size / 2f, cy = c.size / 2f;
            c.glow = 0f;
            for(int n = 0; n < 6; n++) c.rock(c.near(36f), c.near(36f), c.rand.random(4f, 9f), 0.8f, new float[]{0.42f, 0.42f, 0.46f}, 0.8f, false);
            c.glow = 1f;
            float[] bright = {0.98f, 0.98f, 0.98f};
            float offset = c.rand.random(360f);
            int count = 5 + i % 3;
            for(int n = 0; n < count; n++){
                float angle = offset + (n + c.rand.range(0.28f)) * 360f / count, len = c.rand.random(17f, 27f);
                c.gem(cx + Mathf.cosDeg(angle) * len, cy + Mathf.sinDeg(angle) * len, c.rand.random(8f, 13f), angle, c.rand.random(0.55f, 0.8f), bright);
            }
            c.gem(cx, cy, c.rand.random(17f, 20f), offset, 0.16f, bright);
        });
        glowing(tasks, "scenery-shrooms", 4, 128, (c, i) -> {
            var spots = new Seq<float[]>();
            for(int n = 0, count = 4 + i % 3; n < count; n++) spots.add(new float[]{c.near(34f), c.near(30f), c.rand.random(8f, 18f)});
            spots.sort(a -> a[2]);
            for(float[] a : spots) c.glowShroom(a[0], a[1], a[2]);
        });
        glowing(tasks, "scenery-lantern", 3, 112, (c, i) -> {
            c.glow = 0f;
            c.leaves(6 + i, 22f, 36f, tone(grass[0], 0.62f), tone(grass[1], 0.86f));
            for(int n = 0, count = 3 + i; n < count; n++){
                float angle = c.rand.random(360f), len = c.rand.random(8f, 30f), x = c.size / 2f + Mathf.cosDeg(angle) * len, y = c.size / 2f + Mathf.sinDeg(angle) * len, r = c.rand.random(5f, 7.5f);
                c.glow = 0f;
                c.shadow(x, y, 4f, r * 1.6f, 0.7f);
                c.glow = 1f;
                c.disc(x, y, r, new float[]{0.95f, 0.70f, 0.30f}, 1f);
                c.disc(x + lx * r * 0.2f, y + ly * r * 0.2f, r * 0.6f, new float[]{1f, 0.93f, 0.66f}, 1f);
            }
        });
        //grows over the edge of cliffs; the wall is at the top
        many(tasks, "decor-creeper", 5, 128, (c, i) -> c.creeper(20 + i * 3, 26f + i % 3 * 7f, 13f + i % 2 * 5f));

        critter(tasks, "critter-wing", 24, c -> {
            c.oval(9f, 7.5f, 9f, 7f, 28f, new float[]{0.32f, 0.3f, 0.3f});
            c.oval(7f, 16f, 7f, 5.5f, -32f, new float[]{0.32f, 0.3f, 0.3f});
            c.oval(9f, 7.5f, 7f, 5f, 28f, white);
            c.oval(7f, 16f, 5f, 3.7f, -32f, new float[]{0.86f, 0.86f, 0.86f});
            c.disc(13f, 5.5f, 1.4f, new float[]{0.35f, 0.33f, 0.33f}, 1f);
        });
        critter(tasks, "critter-beetle", 24, c -> {
            c.oval(12f, 5f, 3.4f, 2.8f, 0f, new float[]{0.7f, 0.7f, 0.7f});
            c.oval(12f, 13.5f, 5.6f, 7.6f, 0f, white);
            for(int y = 8; y < 21; y++) c.disc(12f, y, 0.4f, black, 0.6f);
            c.disc(14f, 10f, 1.6f, new float[]{1f, 1f, 1f}, 0.5f);
        });
        critter(tasks, "critter-crab", 32, c -> {
            for(int side = -1; side <= 1; side += 2){
                c.blade(16f + side * 7f, 13f, side > 0 ? -35f : -145f, 8f, 1.8f, side * -45f, white, white);
                c.oval(16f + side * 11f, 5.5f, 2.8f, 3.6f, side * 20f, white);
                c.disc(16f + side * 2.5f, 9.5f, 1.2f, black, 1f);
            }
            c.oval(16f, 16f, 8.5f, 6.2f, 0f, white);
            c.oval(17f, 14.5f, 5f, 3f, 0f, new float[]{1f, 1f, 1f});
        });
        critter(tasks, "critter-fish", 40, c -> {
            c.oval(20f, 15f, 4.6f, 12f, 0f, white);
            c.blade(20f, 25f, 62f, 11f, 2.6f, 0f, white, white);
            c.blade(20f, 25f, 118f, 11f, 2.6f, 0f, white, white);
            c.blade(20f, 14f, 35f, 8f, 1.8f, 0f, white, white);
            c.blade(20f, 14f, 145f, 8f, 1.8f, 0f, white, white);
        });
        critter(tasks, "critter-bird", 36, c -> {
            float[] body = {0.93f, 0.94f, 0.96f};
            for(int i = -2; i <= 2; i++) c.blade(18f, 21f, 90f + i * 11f, 13f, 1.7f, 0f, body, new float[]{0.5f, 0.52f, 0.58f});
            c.oval(18f, 16f, 3.7f, 9f, 0f, body);
            c.oval(18f, 6f, 2.8f, 3.2f, 0f, white);
            c.blade(18f, 4f, -90f, 4f, 1.1f, 0f, new float[]{0.96f, 0.65f, 0.2f}, new float[]{0.96f, 0.65f, 0.2f});
        });
        critter(tasks, "critter-bird-wing", 40, c -> {
            float[] body = {0.90f, 0.91f, 0.94f}, tip = {0.28f, 0.29f, 0.34f};
            for(int i = 0; i < 11; i++){
                float t = i / 10f;
                c.blade(1f + t * 21f, 15f - t * 4f + t * t * 3f, 82f - t * 74f, 11f + t * 6f, 2.4f, 0f, body, t > 0.55f ? tip : tone(body, 0.86f));
            }
            for(int i = 0; i < 24; i++) c.disc(i, 15f - i * 0.17f, 2.2f, white, 1f);
        });

        //the standard atlas keeps the original sprites of blocks
        float[][] pine = {{0.20f, 0.36f, 0.22f}, {0.47f, 0.70f, 0.38f}}, snowy = {{0.42f, 0.52f, 0.62f}, {0.98f, 0.99f, 1f}}, purple = {{0.30f, 0.14f, 0.34f}, {0.72f, 0.38f, 0.68f}};
        tree(tasks, "pine", pine);
        tree(tasks, "snow-pine", snowy);
        tree(tasks, "spore-pine", purple);

        //whole trees that overlap each other; colors go from the lowest branches to the top
        crowns(tasks, "pine", new float[][]{{0.17f, 0.32f, 0.21f}, {0.24f, 0.42f, 0.25f}, {0.33f, 0.53f, 0.30f}, {0.44f, 0.64f, 0.36f}});
        crowns(tasks, "snow-pine", new float[][]{{0.33f, 0.46f, 0.49f}, {0.70f, 0.79f, 0.86f}, {0.86f, 0.92f, 0.97f}, {0.98f, 0.99f, 1f}});
        crowns(tasks, "spore-pine", new float[][]{{0.27f, 0.14f, 0.32f}, {0.38f, 0.20f, 0.42f}, {0.51f, 0.28f, 0.52f}, {0.66f, 0.38f, 0.63f}});
        many(tasks, "decor-shrubs-crown", 5, 128, (c, i) -> c.bush(38f + i % 3 * 6f, tone(grass[0], 0.62f), tone(grass[1], 1.0f)));

        for(String type : new String[]{"boulder", "sand-boulder", "snow-boulder", "shale-boulder", "dacite-boulder", "basalt-boulder", "carbon-boulder", "ferric-boulder", "beryllic-boulder", "yellow-stone-boulder", "rhyolite-boulder", "red-stone-boulder", "red-ice-boulder", "crystalline-boulder"}){
            for(int i = 1; i <= 4; i++){
                String name = type + i;
                Fi original = find(source, name);
                if(original == null) continue;
                tasks.add(() -> {
                    Pixmap old = new Pixmap(original);
                    int size = old.width * 2;
                    old.dispose();
                    float[][] colors = paletteOf(original);
                    Canvas c = new Canvas(size, name);
                    c.rock(size * 0.53f, size * 0.47f, size * 0.42f, 0.9f, tone(colors[0], 0.93f), 0.85f, type.contains("ice"));
                    replace(original, c);
                });
            }
        }
    }

    interface Build{
        void get(Canvas c, int index);
    }

    static void many(Seq<Task> tasks, String name, int count, int size, Build build){
        for(int i = 0; i < count; i++){
            int index = i;
            tasks.add(() -> {
                Canvas c = new Canvas(size, name + index);
                build.get(c, index);
                Pixmap map = c.pixmap();
                write(name + (index + 1), map, true);
                map.dispose();
            });
        }
    }

    /** Creates a second sprite that only contains the parts that glow. */
    static void glowing(Seq<Task> tasks, String name, int count, int size, Build build){
        for(int i = 0; i < count; i++){
            int index = i;
            tasks.add(() -> {
                Canvas c = new Canvas(size, name + index);
                c.light = new float[4][size * size];
                build.get(c, index);
                Pixmap map = c.pixmap();
                write(name + (index + 1), map, true);
                map.dispose();
                map = c.pixmap(c.light);
                write(name + "-glow" + (index + 1), map, true);
                map.dispose();
            });
        }
    }

    static void critter(Seq<Task> tasks, String name, int size, arc.func.Cons<Canvas> build){
        tasks.add(() -> {
            Canvas c = new Canvas(size, name);
            build.get(c);
            Pixmap map = c.pixmap();
            write(name, map, true);
            map.dispose();
        });
    }

    static void tree(Seq<Task> tasks, String name, float[][] colors){
        Fi original = find(source, name);
        if(original == null) throw new RuntimeException("Sprite not found: " + name);
        tasks.add(() -> {
            Pixmap old = new Pixmap(original);
            Canvas c = new Canvas(old.width * 2, name);
            old.dispose();
            c.pine(colors[0], colors[1]);
            replace(original, c);
        });
    }

    static void crowns(Seq<Task> tasks, String name, float[][] tones){
        many(tasks, "decor-" + name + "-crown", 6, 160, (c, i) -> c.crown(50f + i % 3 * 9f, 9 + i % 3, tones));
    }

    /** Overwrites a high resolution sprite that already exists. */
    static void replace(Fi original, Canvas c){
        Fi target = high.parent().child(original.path().substring(source.path().length() + 1));
        target.parent().mkdirs();
        Pixmap map = c.pixmap();
        target.writePng(map);
        map.dispose();
        names.add("2 " + original.nameWithoutExtension());
    }

    static Fi find(Fi folder, String name){
        for(Fi file : folder.list()){
            if(file.isDirectory()){
                Fi found = find(file, name);
                if(found != null) return found;
            }else if(file.name().equals(name + ".png")){
                return file;
            }
        }
        return null;
    }

    static float[][] paletteOf(Fi file){
        String path = file.parent().path();
        return palette(path.equals(source.path()) ? "" : path.substring(source.path().length() + 1), file.nameWithoutExtension());
    }

    static float[] tone(float[] c, float amount){
        return new float[]{Mathf.clamp(c[0] * amount), Mathf.clamp(c[1] * amount), Mathf.clamp(c[2] * amount)};
    }

    static float[] mix(float[] a, float[] b, float t){
        return new float[]{Mathf.lerp(a[0], b[0], t), Mathf.lerp(a[1], b[1], t), Mathf.lerp(a[2], b[2], t)};
    }

    /** Sprites 1-3 are for the edges of a vein, 4-7 for tiles between, and 8-11 for the center. */
    static void ore(Seq<Task> tasks, String name, int count, float from, float to, float thin, boolean gem){
        for(int i = 0; i < 11; i++){
            int index = i;
            tasks.add(() -> {
                float[][] colors = palette("environment", name);
                Canvas c = new Canvas(oreSize, name + index);
                float rich = index < 3 ? 0.4f : index < 7 ? 0.72f : 1f, center = oreSize / 2f, reach = 23f + rich * 10f;

                float[] average = new float[3];
                for(float[] color : colors) for(int k = 0; k < 3; k++) average[k] += color[k] / colors.length;

                //a flat, slightly darker patch connects the pieces to a vein
                float[] dust = tone(average, 0.55f);
                float seed = c.rand.random(100f);
                c.each((x, y) -> {
                    float d = Mathf.len(x - center, y - center) / (center * 0.92f);
                    c.put(x, y, dust, Mathf.clamp((1f - d + (c.noise(x / 17f + seed, y / 17f) - 0.5f) * 0.6f - 0.12f) * 14f) * 0.13f * rich);
                });

                int amount = Math.round((count == 0 ? 6 : count) * rich);
                var points = new Seq<float[]>();
                for(int n = 0; n < amount; n++){
                    //keep the distance to other pieces
                    float[] best = null;
                    float bestDistance = -1f;
                    for(int t = 0; t < 14; t++){
                        float angle = c.rand.random(360f), len = reach * Mathf.sqrt(c.rand.nextFloat());
                        float px = center + Mathf.cosDeg(angle) * len, py = center + Mathf.sinDeg(angle) * len, distance = 999f;
                        for(float[] o : points) distance = Math.min(distance, Mathf.dst(px, py, o[0], o[1]));
                        if(distance > bestDistance){
                            bestDistance = distance;
                            best = new float[]{px, py};
                        }
                    }
                    points.add(best);
                }
                points.sort(p -> p[1]);

                for(float[] p : points){
                    float[] color = colors[c.rand.random(0, Math.min(colors.length, 3) - 1)];
                    color = mix(color, average, 0.45f);
                    if(count == 0){
                        c.scrap(p[0], p[1], colors);
                        continue;
                    }
                    float r = c.rand.random(from, to) * (0.78f + rich * 0.22f);
                    c.rock(p[0], p[1], r, thin * c.rand.random(0.9f, 1.05f), color, gem ? 1.25f : 1.05f, gem);
                    if(c.rand.chance(0.25f)) c.rock(p[0] + c.rand.range(r * 1.7f), p[1] + c.rand.range(r * 1.7f), r * c.rand.random(0.25f, 0.4f), 0.9f, color, 1f, false);
                }

                Pixmap map = c.pixmap();
                write(name + "-vein" + (index + 1), map, true);
                map.dispose();
            });
        }
    }

    /** A transparent image; coordinates are in pixels, with y pointing down. */
    static class Canvas{
        final int size;
        final Rand rand;
        /** Colors are multiplied with alpha. */
        final float[][] data;
        /** If set, parts that glow are also drawn here. */
        float[][] light;
        /** How much everything that is drawn next glows. */
        float glow;

        Canvas(int size, String name){
            this.size = size;
            rand = new Rand(name.hashCode() * 7919L);
            data = new float[4][size * size];
        }

        interface Point{
            void get(float x, float y);
        }

        void each(Point p){
            for(int y = 0; y < size; y++) for(int x = 0; x < size; x++) p.get(x + 0.5f, y + 0.5f);
        }

        void around(float cx, float cy, float r, Point p){
            int x1 = Math.max(0, Mathf.floor(cx - r)), x2 = Math.min(size - 1, Mathf.ceil(cx + r));
            int y1 = Math.max(0, Mathf.floor(cy - r)), y2 = Math.min(size - 1, Mathf.ceil(cy + r));
            for(int y = y1; y <= y2; y++) for(int x = x1; x <= x2; x++) p.get(x + 0.5f, y + 0.5f);
        }

        float near(float range){
            return size / 2f + rand.range(range);
        }

        void put(float x, float y, float[] c, float alpha){
            put(x, y, c, 1f, alpha);
        }

        void put(float x, float y, float[] c, float bright, float alpha){
            if(alpha <= 0f) return;
            alpha = Math.min(alpha, 1f);
            int i = (int)y * size + (int)x;
            for(int k = 0; k < 3; k++) data[k][i] = data[k][i] * (1f - alpha) + Mathf.clamp(c[k] * bright) * alpha;
            data[3][i] = data[3][i] * (1f - alpha) + alpha;
            if(light != null){
                for(int k = 0; k < 3; k++) light[k][i] = light[k][i] * (1f - alpha) + Mathf.clamp(c[k] * bright) * alpha * glow;
                light[3][i] = light[3][i] * (1f - alpha) + alpha * glow;
            }
        }

        float noise(float x, float y){
            int ix = Mathf.floor(x), iy = Mathf.floor(y);
            float fx = x - ix, fy = y - iy;
            fx = fx * fx * (3f - 2f * fx);
            fy = fy * fy * (3f - 2f * fy);
            return Mathf.lerp(Mathf.lerp(hash(ix, iy), hash(ix + 1, iy), fx), Mathf.lerp(hash(ix, iy + 1), hash(ix + 1, iy + 1), fx), fy);
        }

        float hash(int x, int y){
            int n = x * 374761393 + y * 668265263 + 77;
            n = (n ^ (n >>> 13)) * 1274126177;
            return ((n ^ (n >>> 16)) & 0xffff) / 65536f;
        }

        void disc(float cx, float cy, float r, float[] c, float alpha){
            around(cx, cy, r + 1f, (x, y) -> put(x, y, c, Mathf.clamp(r + 0.5f - Mathf.len(x - cx, y - cy)) * alpha));
        }

        void shadow(float x0, float y0, float height, float r, float alpha){
            float cx = x0 - lx * height, cy = y0 - ly * height;
            around(cx, cy, r, (x, y) -> put(x, y, black, Mathf.clamp((r * 0.62f - Mathf.len(x - cx, (y - cy) * 1.3f)) / 3f + 0.5f) * alpha * 0.24f));
        }

        /** A stone with flat sides: the area below a set of random planes. */
        void rock(float cx, float cy, float r, float thin, float[] color, float contrast, boolean shiny){
            int outer = rand.random(5, 7), inner = r > 24f ? 4 : r > 6f ? 2 : 1, total = outer + inner;
            float[] nx = new float[total], ny = new float[total], h = new float[total], slope = new float[total];
            float offset = rand.random(360f), turn = rand.random(360f);
            for(int i = 0; i < total; i++){
                boolean out = i < outer;
                float angle = out ? offset + i * 360f / outer + rand.range(130f / outer) : rand.random(360f);
                nx[i] = Mathf.cosDeg(angle);
                ny[i] = Mathf.sinDeg(angle);
                float along = Math.abs(Mathf.cosDeg(angle - turn));
                slope[i] = out ? rand.random(1.1f, 2.6f) : rand.random(0.1f, 0.75f);
                h[i] = out ? r * rand.random(0.86f, 1f) * Mathf.lerp(thin, 1f, along) * slope[i] : r * rand.random(0.45f, 0.75f) * thin;
            }

            //cuts off long corners
            float limit = r * 1.06f;
            //very bright stones need room for their lit sides
            float max = Math.max(color[0], Math.max(color[1], color[2]));
            float[] base = max > 0.82f ? tone(color, 0.82f / max) : color;

            //contact shadow, away from the sun
            float height = r * 0.35f, sx = -lx * height, sy = -ly * height, soft = 1f;
            if(r <= 24f) around(cx + sx, cy + sy, r * 1.5f, (x, y) -> {
                float d = -999f;
                for(int i = 0; i < outer; i++) d = Math.max(d, (x - cx - sx) * nx[i] + (y - cy - sy) * ny[i] - h[i] / slope[i]);
                d = Math.max(d, Mathf.len(x - cx - sx, y - cy - sy) - limit);
                put(x, y, black, Mathf.clamp(0.5f - d / soft) * 0.26f);
            });

            around(cx, cy, r * 1.15f, (x, y) -> {
                float dx = x - cx, dy = y - cy, best = 9999f, second = 9999f, edge = -999f;
                int side = 0;
                for(int i = 0; i < total; i++){
                    float value = h[i] - (dx * nx[i] + dy * ny[i]) * slope[i];
                    if(i < outer) edge = Math.max(edge, -value / slope[i]);
                    if(value < best){
                        second = best;
                        best = value;
                        side = i;
                    }else if(value < second){
                        second = value;
                    }
                }
                float cover = Mathf.clamp(0.5f - Math.max(edge, Mathf.len(dx, dy) - limit));
                if(cover <= 0f) return;

                float normal = 1f / Mathf.sqrt(1f + slope[side] * slope[side]);
                float light = (nx[side] * lx + ny[side] * ly) * slope[side] * normal;
                //flat sides in a few tones
                float bright = light > 0.38f ? 1.24f : light > 0.08f ? 1.11f : light > -0.22f ? 0.98f : light > -0.55f ? 0.85f : 0.74f;
                bright = 1f + (bright - 1f) * contrast;
                //thin bright line between sides
                float ridge = Mathf.clamp(1.3f - (second - best) / Math.max(0.9f, r * 0.028f));
                bright += ridge * (light > -0.2f ? 0.10f : 0.04f);
                put(x, y, base, bright, cover);
                if(shiny && light > 0.38f) put(x, y, white, cover * 0.16f);
            });
        }

        /** A curved leaf that gets thinner towards its end. */
        void blade(float bx, float by, float angle, float len, float wide, float bend, float[] base, float[] tip){
            float x = bx, y = by;
            int steps = Mathf.ceil(len * 1.6f);
            for(int s = 0; s < steps; s++){
                float t = s / (float)steps, a = angle + bend * t * t;
                float ax = Mathf.cosDeg(a), ay = Mathf.sinDeg(a);
                x += ax * len / steps;
                y += ay * len / steps;
                float w = wide * (1f - t * 0.85f);
                disc(x, y, w, t < 0.4f ? mix(base, tip, 0.45f) : tip, 1f);
            }
        }

        /** Grass from above: blades that lean away from the center in all directions. */
        void tuft(int count, float from, float to, float[] base, float[] tip){
            float cx = size / 2f, cy = size / 2f, offset = rand.random(360f);
            count = count * 3 / 2;
            shadow(cx, cy, 3.2f, to * 0.95f, 0.5f);
            for(int layer = 0; layer < 2; layer++){
                for(int i = 0; i < count; i++){
                    float angle = offset + (i + layer * 0.5f + rand.range(0.3f)) * 360f / count, len = rand.random(from, to) * (layer == 0 ? 0.86f : 0.5f);
                    float light = (layer == 0 ? 0.88f : 1.02f) + (Mathf.cosDeg(angle) * lx + Mathf.sinDeg(angle) * ly) * 0.08f;
                    blade(cx + Mathf.cosDeg(angle) * 1.5f, cy + Mathf.sinDeg(angle) * 1.5f, angle, len, 2.7f, rand.range(46f), tone(base, light), tone(tip, light));
                }
            }
        }

        /** A plant seen from above, with wide leaves in all directions. */
        void leaves(int count, float from, float to, float[] dark, float[] light){
            float cx = size / 2f, cy = size / 2f, offset = rand.random(360f);
            shadow(cx, cy, 5.6f, to * 1.25f, 0.45f);
            for(int layer = 0; layer < 2; layer++){
                for(int i = 0; i < count; i++){
                    float angle = offset + (i + layer * 0.5f) * 360f / count + rand.range(12f), len = rand.random(from, to) * (layer == 0 ? 1f : 0.62f);
                    float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle), wide = len * 0.32f;
                    float[] color = mix(dark, light, 0.35f + layer * 0.45f);
                    around(cx + ax * len / 2f, cy + ay * len / 2f, len * 0.7f, (x, y) -> {
                        float along = ((x - cx) * ax + (y - cy) * ay) / len, across = (x - cx) * -ay + (y - cy) * ax;
                        if(along <= 0f || along >= 1f) return;
                        float limit = wide * Mathf.sin(Mathf.pow(along, 0.8f) * Mathf.PI);
                        float side = Math.signum(across) * (-ay * lx + ax * ly);
                        put(x, y, color, 1f + side * 0.07f, Mathf.clamp(limit - Math.abs(across) + 0.5f));
                    });
                }
            }
        }

        void flower(float cx, float cy, float r, float[] color){
            int count = rand.random(5, 6);
            float offset = rand.random(360f);
            shadow(cx, cy, 2.5f, r * 1.5f, 0.45f);
            for(int i = 0; i < count; i++){
                float ax = Mathf.cosDeg(offset + i * 360f / count), ay = Mathf.sinDeg(offset + i * 360f / count);
                disc(cx + ax * r * 0.6f, cy + ay * r * 0.6f, r * 0.42f, tone(color, 0.86f + (ax * lx + ay * ly) * 0.16f), 1f);
            }
            disc(cx, cy, r * 0.32f, new float[]{0.95f, 0.72f, 0.22f}, 1f);
        }

        /** A sphere with an uneven surface. */
        void fluff(float cx, float cy, float r, float[] color){
            shadow(cx, cy, r * 0.46f, r * 1.4f, 0.4f);
            around(cx, cy, r + 2f, (x, y) -> {
                float dx = x - cx, dy = y - cy, top = Mathf.clamp(r * 0.72f - Mathf.len(dx - lx * r * 0.24f, dy - ly * r * 0.24f) + 0.5f);
                put(x, y, color, Mathf.lerp(0.86f, 1.06f, top), Mathf.clamp(r - Mathf.len(dx, dy) + 0.5f));
            });
        }

        void mushroom(float cx, float cy, float r, float[] color){
            shadow(cx, cy, r * 0.71f, r * 1.5f, 0.55f);
            around(cx, cy, r + 1f, (x, y) -> {
                float dx = (x - cx) / r, dy = (y - cy) / r, d = Mathf.len(dx, dy);
                float cover = Mathf.clamp((1f - d) * r + 0.5f), lit = dx * lx + dy * ly;
                put(x, y, color, lit > 0.1f ? 1.1f : lit < -0.45f ? 0.82f : 0.96f, cover);
            });
            for(int i = 0; i < 5; i++){
                float angle = rand.random(360f), len = rand.random(0.15f, 0.7f) * r;
                disc(cx + Mathf.cosDeg(angle) * len, cy + Mathf.sinDeg(angle) * len, r * rand.random(0.09f, 0.17f), new float[]{0.98f, 0.88f, 0.98f}, 0.85f);
            }
        }

        void shell(float cx, float cy, float r, float angle, float[] color){
            shadow(cx, cy, 2.5f, r * 1.4f, 0.45f);
            around(cx, cy, r + 1f, (x, y) -> {
                float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle);
                float along = (x - cx) * ax + (y - cy) * ay + r * 0.7f, across = (x - cx) * -ay + (y - cy) * ax;
                float d = Mathf.len(along, across), a = Mathf.atan2(along, across);
                float cover = Mathf.clamp(r * 1.5f - d + 0.5f) * Mathf.clamp((0.95f - Math.abs(a)) * d + 0.5f);
                put(x, y, color, Mathf.sin(a * 9f) > 0f ? 1.02f : 0.9f, cover);
            });
        }

        void star(float cx, float cy, float r, float[] color){
            float offset = rand.random(360f);
            shadow(cx, cy, 3.2f, r * 1.2f, 0.35f);
            for(int i = 0; i < 5; i++) blade(cx, cy, offset + i * 72f, r * 1.2f, 3.3f, 14f, color, tone(color, 1.1f));
            for(int i = 0; i < 5; i++) for(int n = 1; n < 4; n++) disc(cx + Mathf.cosDeg(offset + i * 72f) * n * 2.7f, cy + Mathf.sinDeg(offset + i * 72f) * n * 2.7f, 0.6f, white, 0.6f);
        }

        void lily(float cx, float cy, float r, float cut, float[] color){
            shadow(cx, cy, 3.6f, r * 1.3f, 0.4f);
            around(cx, cy, r + 1f, (x, y) -> {
                float dx = x - cx, dy = y - cy, d = Mathf.len(dx, dy);
                float a = Math.abs(Mathf.mod(Mathf.atan2(dx, dy) * Mathf.radDeg - cut + 180f, 360f) - 180f);
                float cover = Mathf.clamp(r - d + 0.5f) * Mathf.clamp((a - 16f) * d * 0.02f);
                float vein = Math.abs(Mathf.mod(a, 32f) - 16f) * d * 0.0175f < 0.7f ? 0.14f : 0f;
                put(x, y, color, 0.98f + vein * 0.7f, cover);
            });
        }

        void oval(float cx, float cy, float w, float h, float angle, float[] color){
            float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle);
            around(cx, cy, Math.max(w, h) + 1f, (x, y) -> {
                float dx = x - cx, dy = y - cy, d = Mathf.len((dx * ax + dy * ay) / w, (dy * ax - dx * ay) / h);
                put(x, y, color, 0.94f + (dx * lx + dy * ly) / Math.max(w, h) * 0.14f, Mathf.clamp((1f - d) * Math.min(w, h) + 0.5f));
            });
        }

        void capsule(float cx, float cy, float w, float h, float[] color){
            around(cx, cy, w + h, (x, y) -> {
                float dy = Math.max(Math.abs(y - cy) - h, 0f), d = Mathf.len(x - cx, dy);
                put(x, y, color, 1f + (x - cx) / w * 0.35f, Mathf.clamp(w - d + 0.5f));
            });
        }

        void branch(float x, float y, float angle, float len, float wide, int depth, float[] color){
            int steps = (int)len;
            for(int s = 0; s < steps; s++){
                float w = wide * (1f - s / (float)steps * 0.6f);
                if(depth == 3) disc(x - 2.5f, y + 3f, w, black, 0.13f);
                disc(x, y, w, tone(color, 0.75f), 1f);
                disc(x + lx * w * 0.35f, y + ly * w * 0.35f, w * 0.55f, tone(color, 1.2f), 0.7f);
                if(depth > 0 && s > steps / 4 && rand.chance(0.1f)) branch(x, y, angle + (rand.chance(0.5f) ? 1 : -1) * rand.random(28f, 55f), len * rand.random(0.3f, 0.5f), w * 0.6f, depth - 1, color);
                angle += rand.range(5f);
                x += Mathf.cosDeg(angle);
                y += Mathf.sinDeg(angle);
            }
        }

        void bones(int kind){
            float[] color = {0.95f, 0.92f, 0.83f};
            float c = size / 2f;
            if(kind == 0){
                //ribs of something large, half buried
                blade(c - 30f, c + 3f, 0f, 60f, 3f, -8f, color, tone(color, 0.85f));
                for(int i = 0; i < 6; i++){
                    float x = c - 22f + i * 9f, len = 22f - Math.abs(i - 2) * 3f;
                    shadow(x, c - len * 0.4f, 5.8f, 7f, 0.25f);
                    blade(x, c + 1f, -72f, len, 1.9f, -50f, color, tone(color, 0.95f));
                    blade(x, c + 4f, 72f, len * 0.8f, 1.9f, 50f, tone(color, 0.9f), tone(color, 0.8f));
                }
            }else if(kind == 1){
                //skull
                shadow(c, c, 7.2f, 24f, 0.5f);
                around(c, c, 22f, (x, y) -> {
                    float dx = x - c, dy = y - c;
                    float w = dy < 2f ? 13f : 13f - (dy - 2f) * 0.45f;
                    float d = Mathf.len(dx / w, dy / (dy < 0f ? 13f : 17f));
                    put(x, y, color, dx * lx + dy * ly > -3f ? 1f : 0.88f, Mathf.clamp((1f - d) * 11f));
                });
                blade(c - 9f, c - 8f, -150f, 15f, 3f, 60f, color, tone(color, 0.8f));
                blade(c + 9f, c - 8f, -30f, 15f, 3f, -60f, color, tone(color, 0.8f));
                float[] hole = {0.24f, 0.19f, 0.15f};
                disc(c - 5.5f, c + 1f, 3.4f, hole, 1f);
                disc(c + 5.5f, c + 1f, 3.4f, hole, 1f);
                disc(c - 1.8f, c + 10f, 1.1f, hole, 0.9f);
                disc(c + 1.8f, c + 10f, 1.1f, hole, 0.9f);
            }else{
                for(int i = 0; i < 3; i++){
                    float x = near(20f), y = near(20f), angle = rand.random(360f), len = rand.random(16f, 24f);
                    float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle);
                    shadow(x + ax * len / 2f, y + ay * len / 2f, 3.6f, len * 0.6f, 0.3f);
                    for(int s = 0; s <= len; s++) disc(x + ax * s, y + ay * s, 1.9f, tone(color, 0.92f), 1f);
                    for(int e = 0; e < 2; e++) for(int k = -1; k <= 1; k += 2) disc(x + ax * len * e - ay * k * 2f, y + ay * len * e + ax * k * 2f, 2.7f, color, 1f);
                }
            }
        }

        /** Rusty plates, beams and bolts. */
        void scrap(float cx, float cy, float[][] colors){
            float angle = rand.random(360f), w = rand.random(6f, 13f), h = rand.chance(0.45f) ? rand.random(2.5f, 4f) : w * rand.random(0.5f, 0.9f);
            float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle), cut = rand.random(0.2f, 0.7f) * h, seed = rand.random(100f);
            float[] steel = {0.56f, 0.55f, 0.57f}, rust = mix(colors[0], new float[]{0.62f, 0.36f, 0.22f}, 0.6f);
            boolean ring = rand.chance(0.2f);
            for(int pass = 0; pass < 2; pass++){
                boolean body = pass == 1;
                float ox = body ? cx : cx - 2.5f, oy = body ? cy : cy + 3f;
                around(ox, oy, w + h + 2f, (x, y) -> {
                    float dx = x - ox, dy = y - oy, a = dx * ax + dy * ay, b = dx * -ay + dy * ax, d;
                    if(ring){
                        d = Math.abs(Mathf.len(dx, dy) - w * 0.65f) - w * 0.24f;
                    }else{
                        d = Math.max(Math.max(Math.abs(a) - w, Math.abs(b) - h), (a + b - w - h + cut * 2f) * 0.707f);
                    }
                    if(!body){
                        put(x, y, black, Mathf.clamp(0.5f - d / 2.5f) * 0.5f);
                        return;
                    }
                    float side = 0f;
                    if(d > -1.8f) side = ring ? (dx * lx + dy * ly) / w * Math.signum(Mathf.len(dx, dy) - w * 0.65f) : Math.abs(a) - w > Math.abs(b) - h ? Math.signum(a) * (ax * lx + ay * ly) : Math.signum(b) * (-ay * lx + ax * ly);
                    float n = noise(x / 6f + seed, y / 6f);
                    put(x, y, mix(steel, rust, Mathf.clamp((n - 0.5f) * 9f)), 0.98f + side * 0.2f, Mathf.clamp(0.5f - d));
                });
            }
            if(!ring && h > 4.5f) for(int k = -1; k <= 1; k += 2) disc(cx + ax * w * 0.6f * k, cy + ay * w * 0.6f * k, 1.2f, black, 0.55f);
        }

        /** A conifer from above: rings of branches that get smaller towards the top. */
        void pine(float[] dark, float[] light){
            float c = size / 2f, full = size * 0.475f;
            int rings = 4;
            around(c, c, full * 0.8f, (x, y) -> put(x, y, tone(dark, 0.55f), Mathf.clamp(full * 0.72f - Mathf.len(x - c, y - c))));
            for(int k = 0; k < rings; k++){
                float t = k / (float)(rings - 1), r = full * (1f - t * 0.86f), px = c + lx * t * 5f, py = c + ly * t * 5f;
                //each ring is above the last one
                if(k > 0) around(px - 2f, py + 3f, r * 1.05f, (x, y) -> put(x, y, black, Mathf.clamp(r * 0.9f - Mathf.len(x - px + 2f, y - py - 3f) + 0.5f) * 0.16f));
                int count = Math.max(5, Math.round(12 - t * 6f));
                float offset = rand.random(360f);
                float[] flat = mix(dark, light, 0.1f + t * 0.8f);
                for(int i = 0; i < count; i++){
                    float angle = offset + i * 360f / count, len = r * (i % 2 == 0 ? 1f : 0.88f);
                    float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle), wide = r * 2.9f / count;
                    float[] color = tone(flat, ax * lx + ay * ly > 0f ? 1.07f : 0.93f);
                    around(px + ax * len / 2f, py + ay * len / 2f, len * 0.75f + wide, (x, y) -> {
                        float along = ((x - px) * ax + (y - py) * ay) / len, across = Math.abs((x - px) * -ay + (y - py) * ax);
                        if(along < 0f || along > 1f) return;
                        put(x, y, color, Mathf.clamp(wide * Math.min(1f, (1f - along) * 2.1f) - across + 0.5f));
                    });
                }
            }
            disc(c + lx * 5f, c + ly * 5f, 2f, light, 1f);
        }

        /** A conifer with uneven branches, to be placed next to others. Every ring uses one of the tones. */
        void crown(float full, int branches, float[][] tones){
            float c = size / 2f;
            shadow(c, c, 10f, full * 1.5f, 1f);
            for(int k = 0; k < tones.length; k++){
                float t = k / (float)(tones.length - 1), r = full * (1f - Mathf.pow(t, 1.25f) * 0.74f), px = c + lx * t * 7f, py = c + ly * t * 7f;
                if(k > 0) around(px - 3f, py + 4f, r, (x, y) -> put(x, y, black, Mathf.clamp(r * 0.82f - Mathf.len(x - px + 3f, y - py - 4f) + 0.5f) * 0.15f));
                float[] base = tone(tones[k], 0.94f);
                around(px, py, r, (x, y) -> put(x, y, base, Mathf.clamp(r * 0.6f - Mathf.len(x - px, y - py) + 0.5f)));

                int count = Math.max(5, branches - k * 2);
                float offset = rand.random(360f), step = 360f / count;
                for(int i = 0; i < count; i++){
                    float angle = offset + i * step + rand.range(step * 0.22f), len = r * rand.random(0.8f, 1.02f);
                    float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle), wide = r * 2.7f / count * rand.random(0.88f, 1.1f);
                    float[] color = tone(base, ax * lx + ay * ly > 0f ? 1.05f : 0.93f);
                    around(px + ax * len / 2f, py + ay * len / 2f, len * 0.75f + wide, (x, y) -> {
                        float along = ((x - px) * ax + (y - py) * ay) / len, across = Math.abs((x - px) * -ay + (y - py) * ax);
                        if(along < 0f || along > 1f) return;
                        //short needles along the sides
                        float needles = 1f - 0.16f * ((along * 5f) % 1f);
                        put(x, y, color, Mathf.clamp(wide * Math.min(1f, (1f - along) * 1.9f) * needles - across + 0.5f));
                    });
                }
            }
        }

        /** A round bush made of leaves. */
        void bush(float full, float[] dark, float[] light){
            float c = size / 2f;
            shadow(c, c, 9.2f, full * 1.6f, 1.2f);
            for(int k = 0; k < 4; k++){
                float t = k / 3f, r = full * (1f - t * 0.78f), px = c + lx * t * 5f, py = c + ly * t * 5f;
                float[] flat = mix(dark, light, t);
                around(px, py, r, (x, y) -> put(x, y, tone(flat, 0.9f), Mathf.clamp(r * 0.7f - Mathf.len(x - px, y - py) + 0.5f)));
                int count = 12 - k * 2;
                float offset = rand.random(360f);
                for(int i = 0; i < count; i++){
                    float angle = offset + (i + rand.range(0.25f)) * 360f / count, dist = r * rand.random(0.66f, 0.8f), rad = r * 2.2f / count + 1.5f;
                    float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle);
                    oval(px + ax * dist, py + ay * dist, rad * 1.45f, rad, angle, tone(flat, ax * lx + ay * ly > 0f ? 1.05f : 0.94f));
                }
            }
        }

        /** A tree without leaves, seen from above. */
        void deadTree(float len, int count, float[] color){
            float c = size / 2f, offset = rand.random(360f);
            for(int i = 0; i < count; i++) limb(c, c, offset + (i + rand.range(0.22f)) * 360f / count, len * rand.random(0.72f, 1.08f), 8f, 3, tone(color, rand.random(0.86f, 1f)));
            disc(c, c, 10.5f, tone(color, 0.8f), 1f);
            disc(c + lx * 2.5f, c + ly * 2.5f, 7f, tone(color, 1.1f), 1f);
            //broken off at the top
            disc(c + lx * 2.5f, c + ly * 2.5f, 3.6f, tone(color, 0.68f), 1f);
        }

        /** A crooked branch in two flat tones, which splits up towards its end. */
        void limb(float x, float y, float angle, float len, float wide, int depth, float[] color){
            int steps = (int)len, split = (int)(steps * rand.random(0.38f, 0.55f)), side = rand.chance(0.5f) ? 1 : -1;
            float bend = rand.range(0.7f);
            var children = new Seq<float[]>();
            for(int s = 0; s < steps; s++){
                float w = Math.max(wide * (1f - s / (float)steps * 0.72f), 0.9f);
                disc(x, y, w, tone(color, 0.78f), 1f);
                disc(x + lx * w * 0.3f, y + ly * w * 0.3f, w * 0.62f, tone(color, 1.12f), 1f);
                if(depth > 0 && (s == split || s == (int)(steps * 0.74f))){
                    children.add(new float[]{x, y, angle + side * rand.random(32f, 52f), len * rand.random(0.36f, 0.52f), w * 0.72f});
                    side = -side;
                    angle += side * 9f;
                }
                if(s % 14 == 0) bend = rand.range(1.1f);
                angle += bend;
                x += Mathf.cosDeg(angle);
                y += Mathf.sinDeg(angle);
            }
            for(float[] b : children) limb(b[0], b[1], b[2], b[3], b[4], depth - 1, color);
        }

        void stump(float r, float[] color){
            float c = size / 2f, offset = rand.random(360f);
            for(int i = 0; i < 6; i++) blade(c, c, offset + i * 60f + rand.range(14f), r * rand.random(1.35f, 1.7f), r * 0.36f, rand.range(20f), tone(color, 0.72f), tone(color, 0.8f));
            disc(c, c, r, tone(color, 0.78f), 1f);
            float px = c + lx * 1.5f, py = c + ly * 1.5f;
            float[] cut = mix(color, new float[]{0.86f, 0.72f, 0.52f}, 0.6f);
            disc(px, py, r * 0.84f, cut, 1f);
            for(int i = 0; i < 3; i++){
                float ring = r * (0.62f - i * 0.2f);
                disc(px, py, ring, tone(cut, 0.84f), 1f);
                disc(px, py, ring - 1.6f, cut, 1f);
            }
        }

        /** A fallen trunk; lies along the x axis. */
        void log(float half, float r, float[] color){
            float c = size / 2f, seed = rand.random(100f);
            float[] moss = {0.42f, 0.52f, 0.30f};
            for(int i = 0; i < 3; i++) limb(c - half * rand.random(0.1f, 0.75f), c, (i % 2 == 0 ? -1 : 1) * rand.random(38f, 62f), rand.random(20f, 34f), 3.6f, 1, tone(color, 0.95f));
            around(c, c, half + r, (x, y) -> {
                float along = x - c, across = y - c + Mathf.sin(along / 21f + seed) * 1.6f, w = r * (1f - (along + half) / half * 0.12f);
                float d = Math.max(Math.abs(along) - half + noise(across / 3f + seed, 1f) * 5f, Math.abs(across) - w);
                float cover = Mathf.clamp(0.5f - d);
                if(cover <= 0f) return;
                float tone = across * ly > w * 0.25f ? 1.12f : across * ly < -w * 0.45f ? 0.76f : 0.95f;
                //bark
                if(noise(along / 13f + seed, across / 2.2f + 40f) > 0.72f) tone *= 0.84f;
                put(x, y, noise(along / 11f + seed * 2f, across / 9f) > 0.66f && across * ly > -w * 0.2f ? mix(color, moss, 0.75f) : color, tone, cover);
            });
            float[] cut = mix(color, new float[]{0.86f, 0.72f, 0.52f}, 0.6f);
            oval(c + half - 1f, c, r * 0.42f, r * 0.8f, 0f, cut);
            oval(c + half - 1f, c, r * 0.22f, r * 0.44f, 0f, tone(cut, 0.82f));
        }

        /** Remains of something very large. */
        void skeleton(){
            float[] color = {0.93f, 0.89f, 0.79f};
            float c = size / 2f;
            for(int i = 0; i < 9; i++){
                float x = c - 62f + i * 15f, len = 50f - Math.abs(i - 3) * 5f;
                blade(x, c, -76f, len, 4f, -62f, tone(color, 0.98f), color);
                blade(x, c, 76f, len * (i == 5 ? 0.45f : 0.94f), 4f, 62f, tone(color, 0.84f), tone(color, 0.88f));
            }
            for(int i = 0; i < 15; i++){
                float x = c - 78f + i * 11f, r = 6.2f - Math.abs(i - 5) * 0.32f;
                disc(x, c + Mathf.sin(i * 0.5f) * 3f, r, tone(color, 0.8f), 1f);
                disc(x + lx, c + ly + Mathf.sin(i * 0.5f) * 3f, r * 0.7f, tone(color, 1.04f), 1f);
            }
            //skull
            float sx = c - 98f;
            oval(sx, c, 21f, 15f, 0f, color);
            oval(sx - 16f, c, 11f, 8.5f, 0f, tone(color, 0.95f));
            float[] hole = {0.27f, 0.22f, 0.18f};
            for(int k = -1; k <= 1; k += 2){
                disc(sx + 2f, c + k * 7f, 4f, hole, 1f);
                blade(sx + 13f, c + k * 11f, k * 52f, 24f, 4f, k * 60f, tone(color, 0.9f), tone(color, 0.8f));
            }
        }

        /** A six-sided crystal from above. Its tip points towards the viewer, or to the side if it leans. */
        void gem(float cx, float cy, float r, float angle, float lean, float[] color){
            float ax = Mathf.cosDeg(angle), ay = Mathf.sinDeg(angle), turn = rand.random(60f), stretch = 1f + lean * 0.75f;
            float[] px = new float[6], py = new float[6];
            for(int i = 0; i < 6; i++){
                float a = turn + i * 60f + rand.range(9f), along = Mathf.cosDeg(a) * r * stretch, across = Mathf.sinDeg(a) * r;
                px[i] = cx + ax * along - ay * across;
                py[i] = cy + ay * along + ax * across;
            }
            float tx = cx + ax * r * lean, ty = cy + ay * r * lean;
            around(cx, cy, r * 2f, (x, y) -> {
                float edge = 999f;
                int side = 0;
                float along = 0f;
                for(int i = 0; i < 6; i++){
                    int n = (i + 1) % 6;
                    float ex = px[n] - px[i], ey = py[n] - py[i], len = Mathf.len(ex, ey), nx = ey / len, ny = -ex / len;
                    edge = Math.min(edge, (px[i] - x) * nx + (py[i] - y) * ny);
                    //every side is a triangle between the border and the tip
                    float part = ((x - tx) * nx + (y - ty) * ny) / ((px[i] - tx) * nx + (py[i] - ty) * ny);
                    if(part > along){
                        along = part;
                        side = i;
                    }
                }
                float cover = Mathf.clamp(edge + 0.5f);
                if(cover <= 0f) return;
                int n = (side + 1) % 6;
                float ex = px[n] - px[side], ey = py[n] - py[side], len = Mathf.len(ex, ey), light = (ey * lx - ex * ly) / len;
                //a small flat area at the tip
                float tone = along < 0.3f ? 1f : light > 0.45f ? 0.92f : light > -0.1f ? 0.79f : light > -0.6f ? 0.66f : 0.55f;
                put(x, y, color, tone, cover);
            });
        }

        void glowShroom(float cx, float cy, float r){
            glow = 0f;
            shadow(cx, cy, r * 0.6f, r * 1.6f, 1.5f);
            disc(cx, cy, r, new float[]{0.46f, 0.46f, 0.5f}, 1f);
            glow = 0.55f;
            disc(cx + lx * r * 0.1f, cy + ly * r * 0.1f, r * 0.86f, new float[]{0.72f, 0.72f, 0.74f}, 1f);
            glow = 1f;
            int count = r > 12f ? 6 : 4;
            float offset = rand.random(360f);
            for(int i = 0; i < count; i++){
                float angle = offset + i * 360f / count;
                disc(cx + Mathf.cosDeg(angle) * r * 0.58f, cy + Mathf.sinDeg(angle) * r * 0.58f, r * rand.random(0.11f, 0.17f), white, 1f);
            }
            disc(cx + lx * r * 0.1f, cy + ly * r * 0.1f, r * 0.27f, white, 1f);
        }

        /** A plant that creeps over an edge, seen from above. The edge is horizontal and goes through the center. */
        void creeper(int count, float wide, float reach){
            float c = size / 2f;
            var leaves = new Seq<float[]>();
            for(int i = 0; i < count; i++){
                float x = rand.range(1f), y = rand.random(-0.45f, 1f) * (1f - x * x * 0.7f);
                leaves.add(new float[]{c + x * wide, c + y * reach, rand.random(4.2f, 6.6f) * (1f - Math.abs(y) * 0.25f), rand.random(360f), rand.random(0.74f, 1f)});
            }
            for(float[] l : leaves) shadow(l[0], l[1], 4f, l[2] * 2f, 0.55f);
            //darker leaves are further down
            leaves.sort(l -> l[4]);
            for(float[] l : leaves){
                float[] color = {l[4], l[4], l[4]};
                oval(l[0], l[1], l[2], l[2] * 0.62f, l[3], color);
            }
        }

        Pixmap pixmap(){
            return pixmap(data);
        }

        Pixmap pixmap(float[][] data){
            Pixmap map = new Pixmap(size, size);
            for(int i = 0; i < size * size; i++){
                float a = data[3][i];
                if(a < 0.004f) continue;
                map.setRaw(i % size, i / size, Color.rgba8888(Mathf.clamp(data[0][i] / a), Mathf.clamp(data[1][i] / a), Mathf.clamp(data[2][i] / a), Mathf.clamp(a)));
            }
            return map;
        }
    }
}

package mindustry.tools;

import arc.files.*;
import arc.graphics.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;

import java.util.*;
import java.util.concurrent.*;

/**
 * Redraws the 32 pixels per tile sprites at a higher resolution.
 * <br>
 * Sprites are flat areas of color with stair-stepped borders. Instead of interpolating between pixels, which only blurs them, every point of
 * the result takes the color that is most common around it. This turns the steps into clean slopes and curves. Afterwards, areas get beveled
 * borders and some surface texture, so that they do not look like flat paint up close.
 */
public class HdSprites{
    /** Resolution increase of sprites. */
    public static final int scale = 2;
    /** Points sampled in each direction for every resulting pixel. */
    private static final int samples = 4;
    private static final int radius = 2, window = radius * 2 + 1;
    private static final float sigma = 0.82f;
    /** Bits of a color that have to match for two pixels to be in the same area. */
    private static final int maxPalette = 160;

    /** Arguments: source folder, target folder, name of the list of upscaled sprites. */
    public static void main(String[] args) throws Exception{
        Fi from = Fi.get(args[0]), to = Fi.get(args[1]);
        var names = new ConcurrentSkipListSet<String>();
        var executor = Executors.newFixedThreadPool(OS.cores);
        var errors = new ConcurrentLinkedQueue<Throwable>();
        long time = Time.millis();

        from.walk(file -> {
            String path = file.absolutePath().substring(from.absolutePath().length() + 1);
            Fi target = to.child(path);
            target.parent().mkdirs();

            if(!file.extEquals("png") || !supported(path)){
                file.copyTo(target);
                return;
            }

            executor.submit(() -> {
                try{
                    Pixmap source = new Pixmap(file);
                    Pixmap result = process(source, path);
                    target.writePng(result);
                    source.dispose();
                    result.dispose();
                    names.add(scale + " " + file.nameWithoutExtension());
                }catch(Throwable t){
                    errors.add(new RuntimeException(path, t));
                }
            });
        });

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.HOURS);
        if(!errors.isEmpty()) throw new RuntimeException("Failed to process " + errors.size() + " sprites", errors.peek());

        Fi.get(args[2]).writeString(String.join("\n", names));
        Log.info("Redrew @ sprites in @s.", names.size(), (Time.millis() - time) / 1000f);
    }

    /** Interface sprites are drawn at their exact size, and effects are smooth gradients that have nothing to gain. */
    static boolean supported(String path){
        path = path.replace('\\', '/');
        String name = path.substring(path.lastIndexOf('/') + 1);
        return !path.startsWith("ui/") && !path.startsWith("effects/") && !path.startsWith("shapes/") && !path.startsWith("statuses/") && !path.startsWith("teams/")
            && !name.endsWith(".9.png") && !name.endsWith("-ui.png") && !name.startsWith("icon-") && !path.contains("/ui/");
    }

    static Pixmap process(Pixmap source, String path){
        path = path.replace('\\', '/');
        boolean environment = path.contains("environment/") || path.contains("props/");
        boolean overlay = path.contains("-heat") || path.contains("-glow") || path.contains("-light") || path.contains("-liquid") || path.contains("-team") || path.contains("-shadow") || path.contains("-cell");

        int w = source.width, h = source.height, rw = w * scale, rh = h * scale;
        int[] pixels = new int[w * h];
        var palette = new IntSet();
        for(int i = 0; i < pixels.length; i++){
            int c = source.getRaw(i % w, i / w);
            if((c & 0xff) == 0) c = 0;
            pixels[i] = c;
            palette.add(c);
        }

        //sheets of independent tiles must not bleed into each other
        int cell = path.contains("autotile") || path.contains("-tiled") ? 32 : 0;

        float[][] color = new float[4][rw * rh];
        int[] area = new int[rw * rh];

        if(palette.size > maxPalette){
            smooth(pixels, w, h, color, area);
        }else{
            vote(pixels, w, h, cell, color, area);
        }

        if(!overlay) detail(color, area, rw, rh, environment, path.hashCode());

        Pixmap out = new Pixmap(rw, rh);
        for(int i = 0; i < rw * rh; i++){
            float a = color[3][i];
            if(a <= 0.002f) continue;
            out.setRaw(i % rw, i / rw, Color.rgba8888(Mathf.clamp(color[0][i] / a), Mathf.clamp(color[1][i] / a), Mathf.clamp(color[2][i] / a), Mathf.clamp(a)));
        }
        //transparent pixels keep the color of their surroundings, otherwise filtering gives sprites a dark fringe
        Pixmaps.bleed(out, 2);
        return out;
    }

    private static int at(int[] pixels, int w, int h, int cell, int cx, int cy, int x, int y){
        if(cell > 0){
            x = Mathf.clamp(x, cx / cell * cell, Math.min(cx / cell * cell + cell, w) - 1);
            y = Mathf.clamp(y, cy / cell * cell, Math.min(cy / cell * cell + cell, h) - 1);
        }else{
            x = Mathf.clamp(x, 0, w - 1);
            y = Mathf.clamp(y, 0, h - 1);
        }
        return y * w + x;
    }

    private static void vote(int[] pixels, int w, int h, int cell, float[][] color, int[] area){
        int rw = w * scale, steps = scale * samples;

        //weights only depend on the position inside a source pixel
        float[][] weights = new float[steps][window];
        for(int s = 0; s < steps; s++){
            float p = (s + 0.5f) / steps - 0.5f;
            for(int k = 0; k < window; k++){
                float d = (k - radius) - p;
                weights[s][k] = (float)Math.exp(-d * d / (2f * sigma * sigma));
            }
        }

        int[] colors = new int[window * window], near = new int[window * window];
        float[] sums = new float[window * window];

        //lines that are one pixel wide would lose against their surroundings, so they get more weight
        float[] boost = new float[w * h];
        for(int y = 0; y < h; y++){
            for(int x = 0; x < w; x++){
                int own = pixels[y * w + x], count = 0;
                float mine = 0f, best = 0f;
                for(int ky = 0; ky < window; ky++){
                    for(int kx = 0; kx < window; kx++){
                        int c = pixels[at(pixels, w, h, cell, x, y, x + kx - radius, y + ky - radius)];
                        float d2 = (kx - radius) * (kx - radius) + (ky - radius) * (ky - radius);
                        float weight = (float)Math.exp(-d2 / (2f * sigma * sigma));
                        if(c == own){
                            mine += weight;
                            continue;
                        }
                        int k = 0;
                        while(k < count && colors[k] != c) k++;
                        if(k == count){
                            colors[count] = c;
                            sums[count++] = 0f;
                        }
                        best = Math.max(best, sums[k] += weight);
                    }
                }
                boost[y * w + x] = Mathf.clamp(best / mine * 1.15f, 1f, 2.6f);
            }
        }

        for(int y = 0; y < h; y++){
            for(int x = 0; x < w; x++){
                boolean flat = true;
                int own = pixels[y * w + x];
                for(int ky = 0; ky < window; ky++){
                    for(int kx = 0; kx < window; kx++){
                        int n = near[ky * window + kx] = at(pixels, w, h, cell, x, y, x + kx - radius, y + ky - radius);
                        flat &= pixels[n] == own;
                    }
                }

                for(int oy = 0; oy < scale; oy++){
                    for(int ox = 0; ox < scale; ox++){
                        int index = (y * scale + oy) * rw + x * scale + ox;
                        float r = 0f, g = 0f, b = 0f, a = 0f, top = 0f;
                        int total = flat ? 1 : samples;
                        int main = own;

                        for(int sy = 0; sy < total; sy++){
                            for(int sx = 0; sx < total; sx++){
                                int c = own;
                                if(!flat){
                                    float[] wx = weights[ox * samples + sx], wy = weights[oy * samples + sy];
                                    int count = 0;
                                    float best = -1f;
                                    for(int k = 0; k < window * window; k++){
                                        int n = near[k], nc = pixels[n];
                                        float weight = wx[k % window] * wy[k / window] * boost[n];
                                        int j = 0;
                                        while(j < count && colors[j] != nc) j++;
                                        if(j == count){
                                            colors[count] = nc;
                                            sums[count++] = 0f;
                                        }
                                        sums[j] += weight;
                                    }
                                    for(int j = 0; j < count; j++){
                                        if(sums[j] > best){
                                            best = sums[j];
                                            c = colors[j];
                                        }
                                    }
                                }
                                float ca = (c & 0xff) / 255f;
                                r += (c >>> 24) / 255f * ca;
                                g += ((c >>> 16) & 0xff) / 255f * ca;
                                b += ((c >>> 8) & 0xff) / 255f * ca;
                                a += ca;
                                if(sx == total / 2 && sy == total / 2) main = c;
                            }
                        }
                        float div = total * total;
                        color[0][index] = r / div;
                        color[1][index] = g / div;
                        color[2][index] = b / div;
                        color[3][index] = a / div;
                        area[index] = main;
                    }
                }
            }
        }
    }

    /** Plain cubic interpolation, for sprites that contain gradients. */
    private static void smooth(int[] pixels, int w, int h, float[][] color, int[] area){
        int rw = w * scale, rh = h * scale;
        for(int y = 0; y < rh; y++){
            for(int x = 0; x < rw; x++){
                float px = (x + 0.5f) / scale - 0.5f, py = (y + 0.5f) / scale - 0.5f;
                int ix = Mathf.floor(px), iy = Mathf.floor(py);
                float r = 0f, g = 0f, b = 0f, a = 0f;
                for(int ky = -1; ky <= 2; ky++){
                    for(int kx = -1; kx <= 2; kx++){
                        int c = pixels[at(pixels, w, h, 0, 0, 0, ix + kx, iy + ky)];
                        float weight = cubic(px - ix - kx) * cubic(py - iy - ky), ca = (c & 0xff) / 255f * weight;
                        r += (c >>> 24) / 255f * ca;
                        g += ((c >>> 16) & 0xff) / 255f * ca;
                        b += ((c >>> 8) & 0xff) / 255f * ca;
                        a += ca;
                    }
                }
                int i = y * rw + x;
                color[0][i] = Math.max(r, 0f);
                color[1][i] = Math.max(g, 0f);
                color[2][i] = Math.max(b, 0f);
                color[3][i] = Mathf.clamp(a);
            }
        }
        //everything counts as one area, borders inside of a gradient mean nothing
        Arrays.fill(area, 1);
    }

    private static float cubic(float x){
        x = Math.abs(x);
        if(x < 1f) return 1.5f * x * x * x - 2.5f * x * x + 1f;
        if(x < 2f) return -0.5f * x * x * x + 2.5f * x * x - 4f * x + 2f;
        return 0f;
    }

    private static float lum(int c){
        return ((c >>> 24) * 0.299f + ((c >>> 16) & 0xff) * 0.587f + ((c >>> 8) & 0xff) * 0.114f) / 255f;
    }

    /** Adds bevels and surface texture. Sprites rotate in the game, so none of this can have a direction. */
    private static void detail(float[][] color, int[] area, int w, int h, boolean environment, int seed){
        int reach = 2 * scale;

        for(int y = 0; y < h; y++){
            for(int x = 0; x < w; x++){
                int i = y * w + x, own = area[i];
                if(color[3][i] <= 0.002f || (own & 0xff) == 0) continue;
                float light = lum(own), closest = reach + 1f, difference = 0f;

                for(int dy = -reach; dy <= reach; dy++){
                    for(int dx = -reach; dx <= reach; dx++){
                        int nx = x + dx, ny = y + dy;
                        if(nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                        int other = area[ny * w + nx];
                        if(other == own) continue;
                        float dst = Mathf.len(dx, dy);
                        if(dst < closest){
                            closest = dst;
                            //transparent surroundings count as a dark gap
                            difference = light - ((other & 0xff) == 0 ? 0f : lum(other));
                        }
                    }
                }

                float multiply = 1f;
                if(closest <= reach){
                    float f = 1f - (closest - 1f) / reach, amount = Mathf.clamp(Math.abs(difference) * 3f);
                    //raised areas catch light on their border, sunken ones are darkened by what surrounds them
                    multiply += difference > 0f ? 0.13f * f * f * amount : -0.17f * f * amount;
                }else{
                    multiply -= 0.015f;
                }

                float fine = Mathf.randomSeed(((long)seed << 32) ^ (y * 73856093L) ^ (x * 19349663L), -1f, 1f);
                float coarse;
                if(environment){
                    //these get placed next to each other in any order, so the pattern is the same everywhere and repeats every tile
                    coarse = noise(x / 4f, y / 4f, 1, 16) * 0.9f + noise(x / 8f, y / 8f, 2, 8) * 0.6f;
                }else{
                    coarse = noise(x / 5f, y / 5f, seed, 1 << 20) + noise(x / 11f, y / 11f, seed + 5, 1 << 20) * 0.8f;
                }
                multiply += environment ? fine * 0.022f + coarse * 0.045f : fine * 0.014f + coarse * 0.022f;

                for(int c = 0; c < 3; c++) color[c][i] *= multiply;
            }
        }
    }

    private static float noise(float x, float y, int seed, int period){
        int ix = Mathf.floor(x), iy = Mathf.floor(y);
        float fx = x - ix, fy = y - iy;
        int nx = (ix + 1) % period, ny = (iy + 1) % period;
        ix %= period;
        iy %= period;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        return Mathf.lerp(Mathf.lerp(hash(ix, iy, seed), hash(nx, iy, seed), fx), Mathf.lerp(hash(ix, ny, seed), hash(nx, ny, seed), fx), fy);
    }

    private static float hash(int x, int y, int seed){
        int n = x * 374761393 + y * 668265263 + seed * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xffff) / 32767.5f - 1f;
    }
}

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
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.environment.*;
import mindustry.world.meta.*;

import static mindustry.Vars.*;

/**
 * Small animals around the camera that avoid units and buildings.
 * <br>
 * They only exist on this client, and have no effect on the game: nothing can interact with them, and they are not saved or synced.
 */
public class Wildlife{
    private static final int maxCreatures = 70;
    /** Distance around the screen in which creatures stay alive. */
    private static final float margin = 60f;

    enum Kind{
        butterfly(0.35f, true), firefly(0.2f, true), beetle(0.16f, false), crab(0.22f, false), fish(0.35f, false), bird(1.9f, true), moth(0.25f, true);

        final float speed;
        final boolean flying;

        Kind(float speed, boolean flying){
            this.speed = speed;
            this.flying = flying;
        }
    }

    static class Creature{
        Kind kind;
        float x, y, rotation, turn, speed, size, time, seed, alpha, fear, wait;
        boolean leaving;
        Color color;
    }

    private static final Color[] butterflies = colors("ffb23e", "8ec9ff", "fff3d0", "ff7f6b", "c79bff", "ffe45c");
    private static final Color[] beetles = colors("4a4038", "5c4630", "3c4a44", "59353a");
    private static final Color[] crabs = colors("e0664a", "d98c4f", "c95a5a");
    private static final Color firefly = Color.valueOf("d8ff7a"), moth = Color.valueOf("d79bff");

    private final Seq<Creature> creatures = new Seq<>(Creature.class);
    private final Rand rand = new Rand();
    private final Rect view = new Rect();
    private final Color tmp = new Color();
    private float birdTimer;
    private TextureRegion wing, beetle, crab, fish, birdBody, birdWing;
    private boolean loaded, found;

    public Wildlife(){
        Events.on(WorldLoadEvent.class, e -> reset());
        Events.on(ResetEvent.class, e -> reset());
    }

    private static Color[] colors(String... values){
        Color[] out = new Color[values.length];
        for(int i = 0; i < values.length; i++) out[i] = Color.valueOf(values[i]);
        return out;
    }

    private void reset(){
        creatures.clear();
        birdTimer = 60f * 8f;
        loaded = false;
    }

    private void load(){
        loaded = true;
        found = Core.atlas.has("critter-beetle");
        wing = Core.atlas.find("critter-wing");
        beetle = Core.atlas.find("critter-beetle");
        crab = Core.atlas.find("critter-crab");
        fish = Core.atlas.find("critter-fish");
        birdBody = Core.atlas.find("critter-bird");
        birdWing = Core.atlas.find("critter-bird-wing");
    }

    public void draw(){
        if(!Core.settings.getBool("wildlife", true) || state.isEditor()){
            creatures.clear();
            return;
        }

        if(!loaded) load();
        if(!found) return;

        //too small to be visible otherwise
        float visible = Mathf.clamp((renderer.getDisplayScale() - 1.1f) / 0.6f);
        Core.camera.bounds(view).grow(margin * 2f);

        if(!state.isPaused()) update();
        if(visible <= 0f) return;

        for(int i = 0; i < creatures.size; i++){
            Creature c = creatures.items[i];
            float alpha = c.alpha * visible;
            if(alpha <= 0.01f || (state.rules.fog && !fogControl.isVisible(player.team(), c.x, c.y))) continue;
            draw(c, alpha);
        }
        Draw.reset();
    }

    private void update(){
        float delta = Math.min(Time.delta, 4f);

        //the number of animals depends on the visible area
        int limit = Math.min(maxCreatures, (int)(view.width * view.height / 5200f));
        for(int i = 0; i < 3 && creatures.size < limit; i++) spawn();

        birdTimer -= delta;
        if(birdTimer <= 0f){
            birdTimer = rand.random(60f * 18f, 60f * 45f);
            spawnBirds();
        }

        for(int i = creatures.size - 1; i >= 0; i--){
            Creature c = creatures.items[i];
            update(c, delta);
            if(!view.contains(c.x, c.y) || (c.leaving && c.alpha <= 0.01f)) creatures.remove(i);
        }
    }

    private Creature add(Kind kind, float x, float y, Color color){
        Creature c = new Creature();
        c.kind = kind;
        c.x = x;
        c.y = y;
        c.color = color;
        c.rotation = rand.random(360f);
        c.size = rand.random(0.8f, 1.15f);
        c.seed = rand.random(1000f);
        creatures.add(c);
        return c;
    }

    private void spawn(){
        float x = view.x + rand.random(view.width), y = view.y + rand.random(view.height);
        Tile tile = world.tileWorld(x, y);
        if(tile == null || !free(tile)) return;

        Floor floor = tile.floor();
        boolean night = state.rules.lighting && state.rules.ambientLight.a > 0.4f;

        if(floor.isDeep() || floor.isLiquid){
            if(floor.cacheLayer != CacheLayer.water || !rand.chance(0.12f)) return;
            //fish stay together
            float rotation = rand.random(360f);
            for(int i = 0, amount = rand.random(2, 6); i < amount; i++){
                float fx = x + rand.range(14f), fy = y + rand.range(14f);
                if(!swimmable(fx, fy)) continue;
                add(Kind.fish, fx, fy, Color.black).rotation = rotation + rand.range(15f);
            }
        }else if(floor == Blocks.grass){
            if(night){
                if(rand.chance(0.5f)) add(Kind.firefly, x, y, firefly);
            }else if(rand.chance(0.14f)){
                add(Kind.butterfly, x, y, butterflies[rand.random(butterflies.length - 1)]);
            }
        }else if(floor == Blocks.moss || floor == Blocks.sporeMoss){
            if(rand.chance(0.16f)) add(Kind.moth, x, y, moth);
        }else if(floor == Blocks.sand || floor == Blocks.darksand){
            if(shore(tile)){
                if(rand.chance(0.35f)) add(Kind.crab, x, y, crabs[rand.random(crabs.length - 1)]);
            }else if(rand.chance(0.025f)){
                add(Kind.beetle, x, y, beetles[rand.random(beetles.length - 1)]);
            }
        }else if(floor.organic() && !floor.isLiquid && floor.damageTaken <= 0f && !(floor == Blocks.snow || floor == Blocks.ice || floor == Blocks.iceSnow) && rand.chance(0.02f)){
            add(Kind.beetle, x, y, beetles[rand.random(beetles.length - 1)]);
        }
    }

    private void spawnBirds(){
        //only where something can live
        Tile tile = world.tileWorld(Core.camera.position.x, Core.camera.position.y);
        if(tile == null || state.rules.planet == Planets.erekir || (state.rules.env & Env.terrestrial) == 0) return;

        float angle = rand.random(360f), distance = Mathf.len(view.width, view.height) / 2f;
        float cx = view.x + view.width / 2f + rand.range(view.width * 0.25f), cy = view.y + view.height / 2f + rand.range(view.height * 0.25f);
        //start at the border of the area
        float sx = cx, sy = cy;
        for(float d = 0f; d < distance && view.contains(sx - Angles.trnsx(angle, 4f), sy - Angles.trnsy(angle, 4f)); d += 4f){
            sx -= Angles.trnsx(angle, 4f);
            sy -= Angles.trnsy(angle, 4f);
        }

        for(int i = 0, amount = rand.random(3, 7); i < amount; i++){
            float back = (i + 1) / 2 * 11f, side = (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 9f;
            float x = sx - Angles.trnsx(angle, back, side) + rand.range(2f), y = sy - Angles.trnsy(angle, back, side) + rand.range(2f);
            if(!view.contains(x, y)) continue;
            add(Kind.bird, x, y, Color.white).rotation = angle;
        }
    }

    private static boolean free(Tile tile){
        return tile.build == null && !tile.solid();
    }

    private static boolean swimmable(float x, float y){
        Tile tile = world.tileWorld(x, y);
        return tile != null && tile.floor().isLiquid && tile.floor().cacheLayer == CacheLayer.water && free(tile);
    }

    private static boolean walkable(float x, float y){
        Tile tile = world.tileWorld(x, y);
        return tile != null && !tile.floor().isLiquid && !tile.floor().solid && free(tile);
    }

    private static boolean shore(Tile tile){
        for(int i = 0; i < 8; i++){
            Tile other = tile.nearby(Geometry.d8[i]);
            if(other != null && other.floor().isLiquid) return true;
        }
        return false;
    }

    private void update(Creature c, float delta){
        c.time += delta;
        c.alpha = Mathf.approach(c.alpha, c.leaving ? 0f : 1f, 0.03f * delta);

        if(c.kind == Kind.bird){
            c.rotation += Mathf.sin(c.time + c.seed, 90f, 0.05f) * delta;
            c.x += Angles.trnsx(c.rotation, c.kind.speed) * delta;
            c.y += Angles.trnsy(c.rotation, c.kind.speed) * delta;
            return;
        }

        //look for danger from time to time
        c.wait -= delta;
        if(c.wait <= 0f){
            c.wait = 12f + rand.random(6f);
            float range = c.kind == Kind.fish ? 30f : 44f;
            Unit danger = null;
            float closest = range;
            for(Unit unit : Groups.unit.intersect(c.x - range, c.y - range, range * 2f, range * 2f)){
                float distance = unit.dst(c.x, c.y) - unit.hitSize / 2f;
                //slow units are not noticed
                if(distance < closest && (unit.vel.len2() > 0.02f || distance < 10f)){
                    closest = distance;
                    danger = unit;
                }
            }
            if(danger != null){
                c.fear = 1f;
                c.turn = 0f;
                c.rotation = Angles.moveToward(c.rotation, danger.angleTo(c.x, c.y) + rand.range(25f), 110f);
            }else if(rand.chance(0.35f)){
                c.turn = rand.range(c.kind == Kind.fish ? 1f : 3f);
                //animals on the ground stop to look around
                c.speed = !c.kind.flying && c.kind != Kind.fish && rand.chance(0.5f) ? 0f : rand.random(0.6f, 1.1f);
            }

            Tile tile = world.tileWorld(c.x, c.y);
            //something was built here
            if(!c.kind.flying && (tile == null || !free(tile))) c.leaving = true;
            if(c.kind == Kind.firefly && !(state.rules.lighting && state.rules.ambientLight.a > 0.4f)) c.leaving = true;
        }

        c.fear = Mathf.approach(c.fear, 0f, 0.012f * delta);
        c.rotation += c.turn * delta * (1f - c.fear);
        if(c.kind.flying) c.rotation += Mathf.sin(c.time + c.seed, 13f, 3.2f) * delta;

        float speed = c.kind.speed * Math.max(c.speed, c.fear) * (1f + c.fear * (c.kind.flying ? 2.2f : 3.4f));
        //crabs walk sideways
        float direction = c.kind == Kind.crab ? c.rotation + 90f * (c.seed > 500f ? 1f : -1f) : c.rotation;
        if(c.kind == Kind.crab && c.fear > 0f) direction = c.rotation;
        float nx = c.x + Angles.trnsx(direction, speed) * delta, ny = c.y + Angles.trnsy(direction, speed) * delta;
        float lookX = c.x + Angles.trnsx(direction, 6f), lookY = c.y + Angles.trnsy(direction, 6f);

        if(!c.kind.flying && !(c.kind == Kind.fish ? swimmable(lookX, lookY) : walkable(lookX, lookY))){
            c.rotation += (c.seed > 500f ? 5f : -5f) * delta;
            return;
        }
        c.x = nx;
        c.y = ny;
    }

    private void draw(Creature c, float alpha){
        float s = c.size;
        switch(c.kind){
            case butterfly, moth -> {
                float height = 5f + Mathf.sin(c.time + c.seed, 21f, 1.6f), flap = 0.25f + Math.abs(Mathf.sin(c.time + c.seed, 3.4f - c.fear, 1f)) * 0.85f;
                Draw.z(Layer.blockOver);
                Draw.color(0f, 0f, 0f, Pal.shadow.a * Sun.alpha(height) * alpha);
                wings(c, wing, c.x + Sun.x(height), c.y + Sun.y(height), s, flap);

                Draw.z(Layer.flyingUnitLow - 1f);
                Draw.color(c.color, alpha);
                wings(c, wing, c.x, c.y, s, flap);
                Draw.color(0.12f, 0.1f, 0.1f, alpha);
                Lines.stroke(0.6f * s);
                Lines.lineAngleCenter(c.x, c.y, c.rotation, 3f * s);
                if(c.kind == Kind.moth) glow(c, 8f, alpha * (0.35f + Mathf.sin(c.time + c.seed, 14f, 0.12f)));
            }
            case firefly -> {
                float pulse = Mathf.clamp(Mathf.sin(c.time + c.seed * 7f, 24f, 0.8f) + 0.45f);
                Draw.z(Layer.flyingUnitLow - 1f);
                glow(c, 6f, alpha * pulse);
                Draw.z(Layer.effect);
                Draw.color(c.color, alpha * pulse);
                Fill.circle(c.x, c.y, 0.7f * s);
            }
            case beetle, crab -> {
                boolean isCrab = c.kind == Kind.crab;
                boolean moving = c.speed > 0f || c.fear > 0f;
                Draw.z(Layer.block - 0.5f);
                float height = 0.8f * s;
                Draw.color(0f, 0f, 0f, Pal.shadow.a * Sun.alpha(height) * alpha);
                TextureRegion region = isCrab ? crab : beetle;
                Draw.rect(region, c.x + Sun.x(height), c.y + Sun.y(height), region.width * region.scl() * s, region.height * region.scl() * s, c.rotation - 90f);

                //legs
                Draw.color(tmp.set(c.color).mul(0.7f), alpha);
                Lines.stroke(0.38f * s);
                for(int side = -1; side <= 1; side += 2){
                    for(int i = -1; i <= 1; i++){
                        float swing = moving ? Mathf.sin(c.time * (1f + c.fear * 2f) + i * 4f + side * 3f, 2.6f, 14f) : 0f;
                        Lines.lineAngle(c.x + Angles.trnsx(c.rotation, i * 0.9f * s), c.y + Angles.trnsy(c.rotation, i * 0.9f * s), c.rotation + side * (90f - i * 28f) + swing, (isCrab ? 3.1f : 2.2f) * s, false);
                    }
                }
                Draw.color(c.color, alpha);
                Draw.rect(region, c.x, c.y, region.width * region.scl() * s, region.height * region.scl() * s, c.rotation - 90f);
            }
            case fish -> {
                Draw.z(Layer.floor + 0.5f);
                Draw.color(0.02f, 0.05f, 0.12f, 0.42f * alpha);
                float wiggle = Mathf.sin(c.time * (1f + c.fear * 1.5f) + c.seed, 5f, 9f);
                Draw.rect(fish, c.x, c.y, fish.width * fish.scl() * s * (1f + wiggle * 0.012f), fish.height * fish.scl() * s, c.rotation - 90f + wiggle);
            }
            case bird -> {
                //birds glide for a while after some strokes
                float glide = Mathf.clamp(Mathf.sin(c.time + c.seed, 45f, 2f) + 0.7f), flap = 1f - Math.abs(Mathf.sin(c.time + c.seed, 5f, 0.55f)) * glide;
                Draw.z(Layer.flyingUnitLow - 2f);
                float height = 31f;
                Draw.color(0f, 0f, 0f, Pal.shadow.a * Sun.alpha(height) * alpha);
                bird(c, c.x + Sun.x(height), c.y + Sun.y(height), s, flap);
                Draw.z(Layer.flyingUnit + 1f);
                Draw.color(c.color, alpha);
                bird(c, c.x, c.y, s, flap);
            }
        }
    }

    private void glow(Creature c, float radius, float alpha){
        Drawf.light(c.x, c.y, radius * 1.3f, c.color, alpha * 0.4f);
        Draw.blend(Blending.additive);
        Fill.light(c.x, c.y, 10, radius * 0.6f, tmp.set(c.color).a(alpha * 0.45f), Color.clear);
        Draw.blend();
    }

    private void wings(Creature c, TextureRegion region, float x, float y, float size, float flap){
        float w = region.width * region.scl() * size * flap, h = region.height * region.scl() * size;
        for(int side = -1; side <= 1; side += 2){
            float ox = Angles.trnsx(c.rotation - 90f, side * w / 2f), oy = Angles.trnsy(c.rotation - 90f, side * w / 2f);
            Draw.rect(region, x + ox, y + oy, w * side, h, c.rotation - 90f);
        }
    }

    private void bird(Creature c, float x, float y, float size, float flap){
        wings(c, birdWing, x, y, size, flap);
        Draw.rect(birdBody, x, y, birdBody.width * birdBody.scl() * size, birdBody.height * birdBody.scl() * size, c.rotation - 90f);
    }
}

package mindustry.ui;

import arc.*;
import arc.audio.*;
import arc.math.*;
import arc.util.*;

import static mindustry.Vars.*;

/**
 * Additional interface sounds. These are not a part of {@link mindustry.gen.Sounds}, because sounds there are numbered by their order;
 * a new file would change the numbers, and servers would play the wrong sounds.
 */
public class UISounds{
    /** The cursor was moved to another button. */
    public static Sound hover = new Sound();
    /** A menu that covers the entire screen was opened. */
    public static Sound open = new Sound();
    /** A submenu was moved in or out. */
    public static Sound slide = new Sound();

    private static long lastHover;

    public static void load(){
        try{
            hover = new Sound(Core.files.internal("uisounds/hover.ogg"));
            open = new Sound(Core.files.internal("uisounds/open.ogg"));
            slide = new Sound(Core.files.internal("uisounds/slide.ogg"));
        }catch(Throwable t){
            Log.err("Failed to load interface sounds.", t);
        }
    }

    public static void playHover(){
        //there is no cursor on mobile devices
        if(mobile || Time.timeSinceMillis(lastHover) < 35) return;
        lastHover = Time.millis();
        hover.play(1f, Mathf.random(0.95f, 1.06f), 0f, false, true, control.sound.uiBus);
    }

    public static void playOpen(){
        open.play(1f, Mathf.random(0.98f, 1.02f), 0f, false, true, control.sound.uiBus);
    }

    public static void playSlide(boolean out){
        slide.play(out ? 1f : 0.7f, out ? 1f : 0.82f, 0f, false, true, control.sound.uiBus);
    }
}

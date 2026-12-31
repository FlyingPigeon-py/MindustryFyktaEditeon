import mindustry.graphics.*;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

public class ResolutionScalerTests{
    static final float target = 1000f / 60f;

    /** Runs the scaler for some time. Frame time = fixed + pixels * scale^2, never below the target, like with VSync. */
    static int run(ResolutionScaler scaler, float seconds, float fixed, float pixels){
        int changes = 0;
        for(float time = 0; time < seconds * 1000f; ){
            float last = scaler.scale(), frame = Math.max(fixed + pixels * last * last, target);
            scaler.update(frame, target);
            time += frame;
            if(scaler.scale() != last) changes++;
        }
        return changes;
    }

    @Test
    void keepsFullResolutionWhenFast(){
        var scaler = new ResolutionScaler();
        assertEquals(0, run(scaler, 60f, 2f, 10f));
        assertEquals(1f, scaler.scale());
    }

    @Test
    void lowersResolutionWhenPixelsAreSlow(){
        var scaler = new ResolutionScaler();
        //shorter than the time after which a higher resolution is tried again
        run(scaler, 8f, 2f, 24f);
        assertEquals(0.75f, scaler.scale());
    }

    @Test
    void restoresResolutionAfterwards(){
        var scaler = new ResolutionScaler();
        run(scaler, 10f, 2f, 40f);
        assertEquals(0.65f, scaler.scale());
        run(scaler, 60f, 2f, 10f);
        assertEquals(1f, scaler.scale());
    }

    @Test
    void staysSharpWhenResolutionDoesNotHelp(){
        var scaler = new ResolutionScaler();
        int low = 0, total = 0;
        //5 minutes; attempts become rare over time
        for(int i = 0; i < 10000; i++){
            scaler.update(30f, target);
            total++;
            if(scaler.scale() < 1f) low++;
        }
        assertTrue(low < total / 10, "Low resolution for " + low + " of " + total + " frames");
    }

    @Test
    void doesNotFlicker(){
        var scaler = new ResolutionScaler();
        //fits at 75%, but not at 87%
        assertTrue(run(scaler, 300f, 2f, 24f) < 16);
        assertTrue(scaler.scale() < 1f);
    }

    @Test
    void ignoresSingleHitches(){
        var scaler = new ResolutionScaler();
        for(int i = 0; i < 2000; i++){
            scaler.update(i % 60 == 0 ? 200f : target, target);
        }
        assertEquals(1f, scaler.scale());
    }

    @Test
    void ignoresSlowFramesAfterLoading(){
        var scaler = new ResolutionScaler();
        for(int i = 0; i < 90; i++) scaler.update(60f, target);
        for(int i = 0; i < 600; i++) scaler.update(target, target);
        assertEquals(1f, scaler.scale());
    }
}

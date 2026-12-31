package mindustry.graphics;

/**
 * Lowers the resolution of the world when frames take too long, and raises it again when there is time to spare.
 * Changes are rare and go in fixed steps, as every one of them reallocates the buffers.
 */
public class ResolutionScaler{
    private static final float[] steps = {1f, 0.87f, 0.75f, 0.65f};
    /** Frames that are ignored after a change, and after loading or a pause. */
    private static final int settle = 12, warmup = 90;
    /** Milliseconds that are measured before a decision. */
    private static final float window = 600f;
    /** Seconds at a good frame rate before a higher resolution is tried. */
    private static final float minWait = 10f, maxWait = 90f;
    /** Seconds without changes after lower resolutions turned out to be useless. */
    private static final float minBlock = 8f, maxBlock = 120f;

    private int step, frames, skip = warmup, slowWindows;
    private float sum, goodTime, blockTime, wait = minWait, block = minBlock;
    /** Step and average frame time before the resolution started going down. */
    private int startStep;
    private float startTime;
    /** Whether the last change was an attempt to use a higher resolution. */
    private boolean raised;

    /** @return the current scale, from 0 to 1. */
    public float scale(){
        return steps[step];
    }

    public void reset(){
        step = 0;
        slowWindows = 0;
        goodTime = blockTime = startTime = 0f;
        wait = minWait;
        block = minBlock;
        raised = false;
        restart();
    }

    /** Drops the current measurement, for example after a pause. */
    public void restart(){
        frames = 0;
        sum = 0f;
        skip = warmup;
    }

    /**
     * @param time duration of the last frame in milliseconds
     * @param target duration of a frame at the desired frame rate
     */
    public void update(float time, float target){
        if(skip > 0){
            skip--;
            return;
        }

        //a single long frame is a hitch, not a reason to change the resolution
        sum += Math.min(time, target * 3f);
        frames++;
        if(sum < window) return;

        float average = sum / frames, seconds = sum / 1000f;
        frames = 0;
        sum = 0f;
        blockTime = Math.max(blockTime - seconds, 0f);

        boolean slow = average > target * 1.12f;

        if(raised){
            raised = false;
            if(slow){
                //too early; wait longer the next time
                wait = Math.min(wait * 2f, maxWait);
                change(step + 1);
                return;
            }
            wait = minWait;
        }

        if(slow){
            goodTime = 0f;

            //one step is not enough to tell the difference from noise
            if(startTime > 0f && step >= startStep + 2 && average > startTime * 0.92f){
                //something other than the resolution is slow, so there is no point in a blurry picture
                startTime = 0f;
                blockTime = block;
                block = Math.min(block * 2f, maxBlock);
                change(startStep);
                return;
            }

            if(++slowWindows >= 2 && blockTime <= 0f && step < steps.length - 1){
                if(startTime <= 0f){
                    startTime = average;
                    startStep = step;
                }
                change(step + 1);
            }
        }else{
            if(startTime > 0f){
                startTime = 0f;
                block = minBlock;
            }
            slowWindows = 0;
            //without a frame limit it is visible how much time is left, so there is less need to wait
            goodTime += average < target * 0.75f ? seconds * 3f : seconds;
            if(step > 0 && goodTime >= wait){
                raised = true;
                change(step - 1);
            }
        }
    }

    private void change(int next){
        step = next;
        slowWindows = 0;
        goodTime = 0f;
        restart();
        skip = settle;
    }
}

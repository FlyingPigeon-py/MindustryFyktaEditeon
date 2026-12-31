package mindustry.graphics;

public class Sun{
    public static final float lightX = 0.68f, lightY = 0.73f;
    public static final float boulderHeight = 2f;

    public static float x(float height){
        return -lightX * height;
    }

    public static float y(float height){
        return -lightY * height;
    }

    public static float alpha(float height){
        return 1f / (1f + Math.max(height, 0f) * 0.012f);
    }
}

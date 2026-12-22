package dev.fluxwave.play;

final class VideoSize {
    private VideoSize(){}
    // Keep H.264 dimensions on macroblock boundaries for older hardware encoders.
    static int[] fit(int width,int height,int limit){
        float scale=Math.min(1f,limit/(float)Math.max(width,height));
        return new int[]{aligned(width,scale),aligned(height,scale)};
    }
    private static int aligned(int pixels,float scale){
        return Math.max(16,Math.min(pixels/16,Math.round(pixels*scale/16f))*16);
    }
}

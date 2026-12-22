package dev.fluxwave.play;

/** Normalized RGB, column major, with a homogeneous last row. */
final class DisplayGrade {
    static float[] matrix(int grade){
        float saturation,r,g,b,offset;
        switch(grade){
            case 0: saturation=1.24f;r=1.15f;g=1.17f;b=1.19f;offset=-.022f;break;
            case 1: saturation=1.43f;r=g=b=1;offset=0;break;
            case 2: saturation=1;r=g=b=1.08f;offset=.045f;break;
            case 3: saturation=1.35f;r=g=b=1.08f;offset=.031f;break;
            default: throw new IllegalArgumentException();
        }
        float x=.2126f*(1-saturation),y=.7152f*(1-saturation),z=.0722f*(1-saturation);
        return new float[]{
            r*(x+saturation),g*x,b*x,0,
            r*y,g*(y+saturation),b*y,0,
            r*z,g*z,b*(z+saturation),0,
            offset,offset,offset,1
        };
    }
}

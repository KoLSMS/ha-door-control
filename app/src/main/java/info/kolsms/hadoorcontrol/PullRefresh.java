package info.kolsms.hadoorcontrol;

/** One deliberate vertical pull from the top; never triggers on move or cancellation. */
final class PullRefresh {
    private final float slop, threshold;
    private float x,y,distance;
    private boolean eligible,active;
    PullRefresh(float slop,float threshold){this.slop=slop;this.threshold=threshold;}
    void start(float x,float y,boolean eligible){cancel();this.x=x;this.y=y;this.eligible=eligible;}
    boolean move(float x,float y,boolean atTop){
        if(!eligible)return false;
        float dx=Math.abs(x-this.x),dy=y-this.y;
        if(!active){
            if(!atTop||dx>slop&&dx>=Math.abs(dy)||dy< -slop){cancel();return false;}
            if(dy<slop||dy<dx)return false;
            active=true;
        }
        distance=Math.max(0,dy);return true;
    }
    boolean active(){return active;}
    float fraction(){return Math.min(1,distance/threshold);}
    boolean release(float y){boolean trigger=active&&y-this.y>=threshold;cancel();return trigger;}
    void cancel(){eligible=false;active=false;distance=0;}
}

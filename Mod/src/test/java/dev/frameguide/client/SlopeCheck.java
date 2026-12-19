package dev.frameguide.client;

public final class SlopeCheck {
    private static double projectedRise(int dy, double span, int yaw) {
        var aim=GuideArrow.angles(dy,span,Math.toRadians(yaw));
        return Math.cos(aim.turn())*Math.cos(aim.depth());
    }

    public static void main(String[] args) {
        var near=GuideArrow.marker(0,.085,.70);
        if(near.y()<.4 || near.y()>=.5 || near.x()!=0)throw new AssertionError("Near crosshair");
        double lastY=1;
        for(int i=-200;i<=200;i++){
            double y=i*.01;
            var m=GuideArrow.marker(0,y,.7);
            if(m.y()>lastY+1e-9 || Math.hypot(m.x(),m.y()-.5)<.07 || m.y()<.2 || m.y()>.8)
                throw new AssertionError("Marker crossed reticle or reversed at "+y);
            if(Math.abs(y)>.09 && Math.signum(Math.cos(m.aim().turn()))!=Math.signum(y))
                throw new AssertionError("Wrong view-relative tilt");
            lastY=m.y();
        }
        if(GuideArrow.levels(65.5,66)!=-1 || GuideArrow.levels(-65.5,-65)!=-1)
            throw new AssertionError("Y block rounding");
        // At 4 horizontal blocks the HUD reports 4.3 blocks for a frame two rows up.
        double two=projectedRise(2,4,0);
        if(two<.18 || two>.29)throw new AssertionError("Excessive or missing tilt at +2: "+two);
        for(int sign:new int[]{-1,1}){
            double last=Math.abs(projectedRise(0,4,0));
            for(int step:new int[]{1,2,3,4,6,12}){
                double y=sign*projectedRise(sign*step,4,0);
                if(y<=last+.02)throw new AssertionError("Indistinguishable height at "+step);
                last=y;
            }
            if(sign*projectedRise(sign*2,12,0)>=two-.05)
                throw new AssertionError("Distant target pitched too high");
            if(sign*projectedRise(sign*2,0,0)<.999)
                throw new AssertionError("Vertical target must stay vertical");
        }
        if(projectedRise(0,4,0)<=0 || projectedRise(0,4,180)>=0)
            throw new AssertionError("Forward/back at same elevation");
        System.out.printf("Projected rise at 4 blocks, dy 0/1/2/6: %.3f %.3f %.3f %.3f%n",
                projectedRise(0,4,0),projectedRise(1,4,0),two,projectedRise(6,4,0));
        int checks=0;
        for(int dy:new int[]{-20,-6,-4,-2,-1,1,2,4,6,20})
            for(double span:new double[]{0,1,3.959,4,6.24,10,25,50,100,1000}){
                for(int yaw=0;yaw<360;yaw++){
                    var aim=GuideArrow.angles(dy,span,Math.toRadians(yaw));
                    double y=Math.cos(aim.turn())*Math.cos(aim.depth());
                    if(Math.signum(y)!=Math.signum(dy))throw new AssertionError("Wrong direction");
                    checks++;
                }
            }
        System.out.println(checks+" elevation checks passed");
    }
}

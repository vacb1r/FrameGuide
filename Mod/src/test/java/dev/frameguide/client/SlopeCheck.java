package dev.frameguide.client;

public final class SlopeCheck {
    public static void main(String[] args) {
        if(GuideArrow.levels(65.5,66)!=-1 || GuideArrow.levels(-65.5,-65)!=-1)
            throw new AssertionError("Y block rounding");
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

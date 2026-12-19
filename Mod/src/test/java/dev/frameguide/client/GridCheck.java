package dev.frameguide.client;

public final class GridCheck {
    static void expect(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        int checks=0;
        for(int c:new int[]{2,3})for(int r=1;r<=6;r++)
            for(int n:new int[]{0,1,2,3,4,7,8,10,11,12,13,14,15,16,24,25,101,1536}){
                var g=new ResultGrid(c,r,n);
                expect(g.selected()==(n==0?-1:0));
                for(int i=0;i<n;i++){
                    expect(g.selected()==i);
                    int y=i/c*32-g.offset();
                    expect(y>=0&&y+28<=g.height());
                    expect(g.at(i%c*120+2,y+4,120)==i);
                    g.move(1,0);
                    checks++;
                }
                g.wheel(-100000);
                expect(g.offset()==g.limit());
                g.drag(-100);
                expect(g.offset()==0);
                for(int i=0;i<50;i++){
                    g.wheel(-.37);
                    int j=g.selected();
                    expect(n==0?j==-1:j>=0&&j<n);
                    if(n>0){
                        int rowY=j/c*32-g.offset();
                        expect(rowY<g.height()&&rowY+28>0);
                    }
                    checks++;
                }
            }
        var g=new ResultGrid(3,4,14);
        g.select(11);g.move(0,1);expect(g.selected()==13&&g.offset()==32);
        g.move(0,-1);expect(g.selected()==10);
        g.move(-1,0);expect(g.selected()==9);
        g.move(1,0);expect(g.selected()==10);
        System.out.println(checks+" selection and scroll checks passed");
    }
}

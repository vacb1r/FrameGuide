package dev.frameguide.client;

/** A continuous scroll position in GUI pixels, shared by drawing and hit testing. */
final class ResultGrid {
    static final int ROW=32;
    private final int cols,rows,count;
    private int index;
    private double scroll;
    ResultGrid(int cols,int rows,int count){
        this.cols=cols;this.rows=rows;this.count=count;
        index=count==0?-1:0;
    }
    int selected(){return index;}
    int offset(){return (int)Math.round(scroll);}
    int firstIndex(){return offset()/ROW*cols;}
    int limit(){return Math.max(0,((count+cols-1)/cols-rows)*ROW);}
    int height(){return rows*ROW-4;}
    int thumbSize(){return Math.max(12,height()*height()/(height()+limit()));}
    int thumbTop(){return limit()==0?0:(int)Math.round(scroll*(height()-thumbSize())/limit());}
    void drag(double top){
        if(limit()>0)scrollTo(top*limit()/(height()-thumbSize()));
    }
    void wheel(double amount){
        if(Double.isFinite(amount))scrollTo(scroll-amount*ROW);
    }
    private void scrollTo(double value){
        scroll=Math.clamp(value,0,limit());
        if(index<0)return;
        // Keep Enter attached to a visible card after scrolling by mouse.
        int first=(offset()+ROW-1)/ROW;
        int last=(offset()+rows*ROW)/ROW-1;
        if(last<first)first=last=(int)Math.round(scroll/ROW);
        int row=Math.clamp(index/cols,first,last);
        index=Math.min(count-1,row*cols+index%cols);
    }
    void select(int next){
        if(count==0)return;
        index=Math.clamp(next,0,count-1);
        int y=index/cols*ROW;
        scroll=Math.clamp(scroll,Math.max(0,y-(rows-1)*ROW),y);
    }
    void move(int dx,int dy){
        if(index<0)return;
        if(dy!=0){
            int row=index/cols+dy;
            if(row<0||row*cols>=count)return;
            select(row*cols+index%cols);
        }else select(index+dx);
    }
    int at(double x,double y,int cell){
        if(x<0||x>=cols*cell||y<0||y>=height())return -1;
        double absolute=y+offset();
        if(x%cell>=cell-4||absolute%ROW>=ROW-4)return -1;
        int i=(int)(absolute/ROW)*cols+(int)(x/cell);
        return i<count?i:-1;
    }
}

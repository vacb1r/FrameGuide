package dev.frameguide.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import static dev.frameguide.client.FrameClient.*;
import static dev.frameguide.client.ResultGrid.ROW;
import static org.lwjgl.glfw.GLFW.*;

final class Finder extends Screen {
    private Map<String,Hit> hits;
    String pending;
    boolean openingKey;
    private final boolean server;
    private List<Entry> results=List.of();
    private String query;
    private EditBox input;
    private int left,top,cols,rows,w,h,cw;
    private ResultGrid grid;
    private boolean dragging,mouseActive,manual,queued;
    private double grab;
    private long readyAt;
    private int loadTicks;
    private static final int WHITE=0xfff4f8fc, MUTED=0xffaabac8, GOLD=0xffffce62, TEAL=0xff64ead4;
    private final ItemStack frame=new ItemStack(Items.GLOW_ITEM_FRAME);
    private final ItemStack scope=new ItemStack(Items.SPYGLASS);
    Finder(String q,Map<String,Hit> hits,boolean server){
        super(Component.literal(msg("Çerçevede ara","Frame finder")));
        this.hits=hits; this.server=server;query=q;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        cols=width>=364?3:2;
        cw=Math.min(125,(width-44)/cols);
        rows=Math.clamp((height-104)/ROW,1,6);
        w=cols*cw+24;h=rows*ROW+94;
        left=(width-w)/2;top=(height-h)/2;
        input=new EditBox(font,left+33,top+34,w-76,11,Component.literal(msg("Eşya adı","Item name")));
        input.setBordered(false);input.setMaxLength(64);input.setTextColor(WHITE);
        input.setHint(Component.literal(msg("Eşya veya blok adı yaz…","Type an item or block name…")));
        input.setCanLoseFocus(false);
        input.setResponder(this::filter);
        input.setValue(query);
        addRenderableWidget(input);
        focusInput();
        filter(query);
    }
    private void focusInput(){
        if(getFocused()!=input)setFocused(input);
        if(!input.isFocused())input.setFocused(true);
    }
    @Override protected void setInitialFocus(){focusInput();}
    @Override public boolean charTyped(CharacterEvent event){
        if(openingKey){openingKey=false;return true;}
        focusInput();
        return input.charTyped(event);
    }
    @Override public boolean keyReleased(KeyEvent event){
        if(searchKey.matches(event))openingKey=false;
        return super.keyReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event){
        openingKey=false;
        if(searchKey.matches(event)&&event.hasShiftDown()){
            stop(minecraft);
            return true;
        }
        focusInput();
        if(!event.hasShiftDown()&&!event.hasControlDown()&&!event.hasAltDown()){
            switch(event.key()){
                case GLFW_KEY_UP -> move(0,-1);
                case GLFW_KEY_DOWN -> move(0,1);
                case GLFW_KEY_LEFT -> move(-1,0);
                case GLFW_KEY_RIGHT -> move(1,0);
                case GLFW_KEY_ENTER,GLFW_KEY_KP_ENTER -> activate();
                default -> {return super.keyPressed(event);}
            }
            return true;
        }
        return super.keyPressed(event);
    }
    private void move(int dx,int dy){
        queued=false;
        mouseActive=false;
        grid.move(dx,dy);
        manual=grid.selected()>=0;
    }
    private void activate(){
        if(pending!=null){queued=true;return;}
        if(grid.selected()<0)return;
        Entry item=results.get(grid.selected());
        Hit hit=hits.get(item.id());
        if(hit==null)return;
        // Paper ignores a second command inside its 80 ms throttle window.
        if(server && System.nanoTime()<readyAt){queued=true;return;}
        queued=false;
        onClose();
        if(server)minecraft.player.connection.sendCommand("frameguide go "+item.id());
        else route=new Route(item.id(),hit.local(),minecraft.level,false);
    }
    @Override public void tick(){
        super.tick();
        if(pending!=null && ++loadTicks>=120){
            pending=null;queued=false;
            receive(Map.of());
            return;
        }
        if(queued && pending==null && minecraft.gui.screen()==this && System.nanoTime()>=readyAt){
            queued=false;activate();
        }
    }
    void receive(Map<String,Hit> data){
        Entry chosen=manual&&grid.selected()>=0?results.get(grid.selected()):null;
        boolean confirm=queued;
        pending=null;
        hits=data;
        readyAt=System.nanoTime()+100_000_000L;
        filter(input.getValue());
        if(chosen!=null){
            int i=results.indexOf(chosen);
            if(i>=0){grid.select(i);manual=true;}
            else confirm=false;
        }
        queued=confirm;
        focusInput();
    }
    private void filter(String value){
        query=value;
        manual=mouseActive=dragging=queued=false;
        String q=fold(value);
        // Exact names win. Among partial results, prefer navigable matches.
        Comparator<Entry> order=Comparator.comparingInt((Entry e)->e.score(q)==0?0:1)
                .thenComparing(e->!hits.containsKey(e.id()))
                .thenComparingInt(e->e.score(q))
                .thenComparing(Entry::name).thenComparing(Entry::id);
        results=items.values().stream().filter(e->q.isEmpty()?hits.containsKey(e.id()):e.score(q)<3)
                .sorted(order).toList();
        grid=new ResultGrid(cols,rows,results.size());
    }
    private static boolean inside(double x,double y,int a,int b,int w,int h){
        return x>=a&&y>=b&&x<a+w&&y<b+h;
    }
    private void right(GuiGraphicsExtractor g,String s,int x,int y,int color){
        g.text(font,s,x-font.width(s),y,color,false);
    }
    private void button(GuiGraphicsExtractor g,String s,int x,int y,int width,boolean hot,boolean enabled){
        g.fill(x,y,x+width,y+16,hot&&enabled?0xff386a71:0xff253343);
        g.text(font,s,x+(width-font.width(s))/2,y+4,enabled?WHITE:0xff617487,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        int x=left,y=top,base=y+h-22;
        g.fill(x+3,y+4,x+w+3,y+h+4,0x7f000000);
        g.fill(x,y,x+w,y+h,0xfa111c29);
        g.outline(x,y,w,h,0xff52677c);
        g.fill(x+1,y+1,x+w-1,y+2,TEAL);
        g.item(frame,x+9,y+6);
        g.text(font,title,x+30,y+10,GOLD,false);
        right(g,server?msg("Tüm depo","All storage"):msg("Yakındaki çerçeveler","Nearby frames"),x+w-29,y+10,MUTED);
        button(g,"×",x+w-23,y+6,16,inside(mx,my,x+w-23,y+6,16,16),true);
        g.fill(x+9,y+27,x+w-9,y+49,0xff09121d);
        g.outline(x+9,y+27,w-18,22,TEAL);
        g.item(scope,x+12,y+30);
        if(!query.isEmpty())right(g,msg("Sil","Clear"),x+w-15,y+34,TEAL);
        g.text(font,query.isBlank()?msg("Çerçevedeki eşyalar","Framed items"):msg("Eşleşen eşyalar","Matching items"),x+10,y+55,MUTED,false);
        right(g,results.size()+msg(" sonuç",results.size()==1?" result":" results"),x+w-10,y+55,MUTED);
        int listX=x+10,listY=y+68;
        int hover=mouseActive&&!dragging?grid.at(mx-listX,my-listY,cw):-1;
        String tip=null;
        g.enableScissor(listX,listY,listX+cols*cw-4,listY+grid.height());
        for(int j=grid.firstIndex();j<results.size();j++){
            int a=listX+j%cols*cw,b=listY+j/cols*ROW-grid.offset();
            if(b>=listY+grid.height())break;
            var e=results.get(j);var hit=hits.get(e.id());
            boolean selected=j==grid.selected();
            boolean hot=j==hover;
            g.fill(a,b,a+cw-4,b+ROW-4,selected?0xff194848:hot?0xff2c4254:0xff202f40);
            g.fill(a+1,b+1,a+26,b+ROW-5,selected?0xff103537:0xff162332);
            if(selected){
                g.outline(a,b,cw-4,ROW-4,TEAL);
                g.fill(a,b,a+2,b+ROW-4,TEAL);
            }else if(hot)g.outline(a,b,cw-4,ROW-4,MUTED);
            g.item(e.icon(),a+5,b+6);
            String name=shorten(e.name(),cw-38);
            g.text(font,name,a+30,b+5,selected?WHITE:hit==null?MUTED:WHITE,false);
            String info=pending!=null?msg("Aranıyor…","Searching…"):hit==null?msg("Çerçeve yok","No frame"):distance(hit.distance())+"  ×"+hit.count();
            g.text(font,shorten(info,cw-36),a+30,b+16,hit==null?MUTED:TEAL,false);
            if(hot && pending==null)tip=e.name()+"  •  "+(hit==null?msg("Çerçevede yok","Not framed"):
                    hit.count()+msg(" çerçeve",hit.count()==1?" frame":" frames")+"  •  "+distance(hit.distance()));
        }
        g.disableScissor();
        if(grid.limit()>0){
            int rail=x+w-13,thumb=listY+grid.thumbTop();
            g.fill(rail,listY,rail+4,listY+grid.height(),0xff09121d);
            boolean hot=inside(mx,my,rail-3,listY,10,grid.height());
            g.fill(rail,thumb,rail+4,thumb+grid.thumbSize(),hot||dragging?WHITE:TEAL);
        }
        if(results.isEmpty())g.centeredText(font,pending!=null?msg("Çerçeveler yükleniyor…","Loading frames…"):msg("Eşleşme yok","No matches"),x+w/2,y+63+rows*ROW/2,MUTED);
        boolean canGo=grid.selected()>=0&&hits.containsKey(results.get(grid.selected()).id());
        if(route!=null)button(g,msg("Durdur","Stop")+"  (Shift + "+searchKey.getTranslatedKeyMessage().getString()+")",x+10,base,126,inside(mx,my,x+10,base,126,16),true);
        else g.text(font,msg("← ↑ ↓ →  Seç","← ↑ ↓ →  Select"),x+10,base+4,MUTED,false);
        if(grid.selected()>=0){
            int start=route==null?100:144;
            String action=canGo?"Enter  •  "+results.get(grid.selected()).name():results.get(grid.selected()).name();
            right(g,shorten(action,w-start-12),x+w-10,base+4,canGo?TEAL:MUTED);
        }
        super.extractRenderState(g,mx,my,partial);
        if(tip!=null)g.setTooltipForNextFrame(Component.literal(tip),mx,my);
    }
    private String shorten(String label,int width){
        return font.width(label)>width?font.plainSubstrByWidth(label,Math.max(0,width-font.width("…")))+"…":label;
    }
    @Override public void mouseMoved(double x,double y){
        mouseActive=true;
        super.mouseMoved(x,y);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(grid.limit()==0||vertical==0)return false;
        mouseActive=queued=false;
        manual=true;
        grid.wheel(vertical);
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(dragging){grid.drag(e.y()-top-68-grab);return true;}
        return super.mouseDragged(e,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event){
        if(dragging){dragging=false;return true;}
        return super.mouseReleased(event);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.button()!=0)return super.mouseClicked(event,twice);
        double x=event.x()-left,y=event.y()-top;
        if(inside(x,y,w-23,6,16,16)){onClose();return true;}
        if(inside(x,y,w-42,27,33,22)){input.setValue("");focusInput();return true;}
        if(route!=null&&inside(x,y,10,h-22,126,16)){
            stop(minecraft);return true;
        }
        if(grid.limit()>0&&inside(x,y,w-16,68,10,grid.height())){
            dragging=manual=true;mouseActive=queued=false;
            double at=y-68-grid.thumbTop();
            grab=at>=0&&at<grid.thumbSize()?at:grid.thumbSize()/2.0;
            grid.drag(y-68-grab);return true;
        }
        int j=grid.at(x-10,y-68,cw);
        if(j>=0){
            grid.select(j);manual=true;queued=false;
            activate();
            return true;
        }
        return super.mouseClicked(event,twice);
    }
}

package dev.frameguide.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

public final class FrameClient implements ClientModInitializer {
    record Packet(String data) implements CustomPacketPayload {
        static final Type<Packet> ID=new Type<>(Identifier.parse("frameguide:sync"));
        static final StreamCodec<RegistryFriendlyByteBuf,Packet> CODEC=StreamCodec.of(
                (buf,p)->buf.writeBytes(p.data.getBytes(StandardCharsets.UTF_8)),buf->{
                    int n=buf.readableBytes();
                    if(n>262144) throw new IllegalArgumentException("FrameGuide payload too large");
                    return new Packet(buf.readCharSequence(n,StandardCharsets.UTF_8).toString());
                });
        public Type<Packet> type(){return ID;}
    }
    record Entry(String id,String tr,String en,ItemStack icon,String a,String b,String c) {
        String name(){return msg(tr,en);}
        int score(String q){
            if(a.equals(q)||b.equals(q)||c.equals(q))return 0;
            if(a.startsWith(q)||b.startsWith(q)||c.startsWith(q))return 1;
            return a.contains(q)||b.contains(q)||c.contains(q)?2:3;
        }
    }
    record Hit(int count,double distance,Vec3 local) {}
    record Route(String id,Vec3 point,ClientLevel world,boolean remote) {}
    static final Map<String,Entry> items=new HashMap<>();
    static Route route;
    static KeyMapping searchKey;
    private static final String LOOKUP="@fg_lookup_";
    private static long request;
    public static void gameKey(int action,net.minecraft.client.input.KeyEvent event){
        if(searchKey==null||!searchKey.matches(event)||!searchKey.consumeClick())return;
        if(action==GLFW.GLFW_PRESS)shortcut(Minecraft.getInstance(),event.hasShiftDown(),true);
    }
    private static boolean remote(Minecraft m){
        return m.player.connection.getCommands().getRoot().getChild("frameguide")!=null;
    }
    private static void shortcut(Minecraft m,boolean shift,boolean fromKeyboard){
        if(m.player==null||m.level==null||m.gui.screen()!=null)return;
        if(shift){stop(m);return;}
        load();
        boolean server=remote(m);
        String token=server?LOOKUP+Long.toString(++request,36):null;
        var finder=new Finder("",server?Map.of():local(m),server);
        finder.pending=token;
        finder.openingKey=fromKeyboard;
        m.gui.setScreen(finder);
        if(server)m.player.connection.sendCommand("frameguide "+token);
    }
    static void stop(Minecraft m){
        boolean server=route!=null?route.remote:remote(m);
        if(m.gui.screen() instanceof Finder finder)finder.onClose();
        if(server)m.player.connection.sendCommand("frameguide stop");
        finish(m,"stop","");
    }
    static boolean turkish(){return Minecraft.getInstance().options.languageCode.startsWith("tr");}
    static String msg(String tr,String en){return turkish()?tr:en;}
    static String distance(double n){
        return String.format(Locale.ROOT,"%.1f",n).replace('.',turkish()?',':'.')+msg(" blok"," blocks");
    }
    static String fold(String s){
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","")
                .replace('ı','i').replace('_',' ').replace("minecraft:","").replaceAll("\\s+"," ").strip();
    }
    private static void load(){
        if(!items.isEmpty())return;
        Map<String,String[]> names=new HashMap<>();
        try(var r=new BufferedReader(new InputStreamReader(Objects.requireNonNull(FrameClient.class.getResourceAsStream("/names.tsv")),StandardCharsets.UTF_8))){
            for(String l;(l=r.readLine())!=null;){
                String[] row=l.split("\t");if(row.length==3)names.put(row[0],row);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        for(Item it:BuiltInRegistries.ITEM){
            var key=BuiltInRegistries.ITEM.getKey(it);
            if(it==Items.AIR||!key.getNamespace().equals("minecraft"))continue;
            String id=key.getPath();
            var row=names.get(it.getDescriptionId());
            if(row==null)row=names.get("item.minecraft."+id);
            if(row==null)row=names.get("block.minecraft."+id);
            String en=row==null?id.replace('_',' '):row[1],tr=row==null?en:row[2];
            items.put(id,new Entry(id,tr,en,new ItemStack(it),fold(tr),fold(en),fold(id)));
        }
    }
    @Override public void onInitializeClient(){
        FrameUpdates.init();
        searchKey=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.frameguide.open",GLFW.GLFW_KEY_Y,KeyMapping.Category.INVENTORY));
        PayloadTypeRegistry.clientboundPlay().register(Packet.ID,Packet.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Packet.ID,(packet,context)->handle(context.client(),packet.data));
        ClientTickEvents.END_CLIENT_TICK.register(m->{
            if(m.player==null||m.level==null){route=null;return;}
            while(searchKey.consumeClick())shortcut(m,m.hasShiftDown(),false);
            if(route==null)return;
            if(route.world!=m.level||!m.player.isAlive()){route=null;return;}
            if(m.player.tickCount%4!=0)return;
            Vec3 d=route.point.subtract(origin(m));
            if(!route.remote){
                if(m.player.tickCount%20==0){
                    var h=local(m).get(route.id);
                    if(h==null){finish(m,"lost","");return;}
                    route=new Route(route.id,h.local,m.level,false);
                    d=route.point.subtract(origin(m));
                }
                if(d.length()<=2.5){finish(m,"arrive",route.id);return;}
            }
            int levels=GuideArrow.levels(route.point.y,m.player.getBlockY());
            String direction=heading(d,m.gameRenderer.mainCamera().yRot(),levels);
            m.player.sendOverlayMessage(Component.literal(items.get(route.id).name()).withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("  •  "+distance(d.length())).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(direction.isEmpty()?"":"  •  "+direction).withStyle(ChatFormatting.GOLD)));
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.parse("frameguide:arrow"), GuideArrow::render);
    }
    private static final String[] TR={"İleri","İleri sağ","Sağ","Geri sağ","Geri","Geri sol","Sol","İleri sol"};
    private static final String[] EN={"Forward","Ahead right","Right","Back right","Behind","Back left","Left","Ahead left"};
    private static String heading(Vec3 d,float yaw,int levels){
        double degrees=Math.toDegrees(Math.atan2(-d.x,d.z))-yaw;
        int bin=Math.floorMod(Math.round(degrees/45.0),8);
        String side=d.horizontalDistance()<.75?"":(turkish()?TR:EN)[bin];
        if(levels==0)return side;
        // Block height is absolute relative to the player's feet, while
        // the first-person marker follows the current camera pitch.
        return side+(side.isEmpty()?"":"  •  ")+"Y "+(levels>0?"+":"")+levels;
    }
    static Vec3 origin(Minecraft m){return m.player.position().add(0,.9,0);}
    private static Map<String,Hit> local(Minecraft m){
        Map<String,Hit> hits=new HashMap<>();
        for(var e:m.level.entitiesForRendering())if(e instanceof ItemFrame f && !f.getItem().isEmpty()){
            String id=BuiltInRegistries.ITEM.getKey(f.getItem().getItem()).getPath();
            double d=origin(m).distanceTo(f.position());
            Hit old=hits.get(id);
            hits.put(id,old==null?new Hit(1,d,f.position()):d<old.distance?
                    new Hit(old.count+1,d,f.position()):new Hit(old.count+1,old.distance,old.local));
        }
        return hits;
    }
    static void finish(Minecraft m,String event,String item){
        route=null;
        boolean arrived=event.equals("arrive")&&items.containsKey(item);
        String label=arrived?"✓  "+items.get(item).name()+msg("  •  Ulaştın","  •  Arrived"):
                event.equals("lost")?msg("Hedef bulunamadı","Target unavailable"):msg("Yönlendirme kapatıldı","Navigation stopped");
        m.player.sendOverlayMessage(Component.literal(label).withStyle(arrived?ChatFormatting.GREEN:ChatFormatting.YELLOW));
        if(arrived)m.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,.6f,1.25f);
    }
    private static void handle(Minecraft m,String message){
        if(m.player==null||m.level==null)return;
        load();
        try{
            String[] lines=message.split("\n"),p=lines[0].split(" ");
            switch(p[0]){
                case "open" -> {
                    Map<String,Hit> hits=new HashMap<>();
                    for(int i=1;i<lines.length;i++){
                        String[] row=lines[i].split(" ");
                        if(row.length==3&&items.containsKey(row[0]))
                            hits.put(row[0],new Hit(Integer.parseInt(row[1]),Long.parseLong(row[2])/10.0,null));
                    }
                    String query=lines[0].substring(5);
                    if(query.startsWith(LOOKUP)){
                        if(m.gui.screen() instanceof Finder finder && query.equals(finder.pending))
                            finder.receive(hits);
                    }else m.gui.setScreen(new Finder(query,hits,true));
                }
                case "go" -> {
                    if(!items.containsKey(p[1]))return;
                    Vec3 point=new Vec3(Double.parseDouble(p[2]),Double.parseDouble(p[3]),Double.parseDouble(p[4]));
                    if(Math.abs(point.x)<=3.1e7&&Math.abs(point.z)<=3.1e7&&Math.abs(point.y)<1e6)
                        route=new Route(p[1],point,m.level,true);
                }
                case "arrive","stop","lost" -> finish(m,p[0],p.length>1?p[1]:"");
            }
        }catch(IllegalArgumentException|IndexOutOfBoundsException ignored){}
    }
}



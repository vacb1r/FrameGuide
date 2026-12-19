package dev.frameguide;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.*;
import java.util.*;

public final class FrameGuide extends JavaPlugin implements Listener {
    private static final String CHANNEL="frameguide:sync";
    private final Map<UUID,FrameIndex.Target> routes=new HashMap<>();
    private final Map<UUID,Long> last=new HashMap<>();
    private FrameIndex frames;
    private double arrival;
    @Override public void onEnable(){
        saveDefaultConfig();
        arrival=Math.clamp(getConfig().getDouble("arrival-distance",2.5),0.5,16);
        frames=new FrameIndex(this);
        Bukkit.getPluginManager().registerEvents(frames,this);
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(this,CHANNEL);
        Bukkit.getScheduler().runTaskTimer(this,this::tick,4,4);
    }
    @Override public void onDisable(){
        if(frames!=null) frames.save();
        for(var p:Bukkit.getOnlinePlayers()) if(routes.containsKey(p.getUniqueId())) send(p,"stop");
    }
    private static Location pos(Player p){return p.getLocation().add(0,.9,0);}
    private static String id(Material m){return m.getKey().getKey();}
    private void send(Player p,String line){
        p.sendPluginMessage(this,CHANNEL,line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private void start(Player p,FrameIndex.Target target){
        routes.put(p.getUniqueId(),target);
        var l=target.point();
        send(p,"go "+id(target.type())+" "+l.getX()+" "+l.getY()+" "+l.getZ());
    }
    private void menu(Player p,String query){
        StringBuilder data=new StringBuilder("open "+query+"\n");
        frames.find(pos(p)).forEach((m,match)->data.append(id(m)).append(' ')
                .append(match.count()).append(' ').append(Math.round(Math.sqrt(match.squared())*10)).append('\n'));
        send(p,data.toString());
    }
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!(sender instanceof Player p)){sender.sendMessage("Oyunda kullan / Use in game");return true;}
        boolean tr="tr".equalsIgnoreCase(p.locale().getLanguage());
        if(!p.hasPermission("frameguide.use")){
            p.sendMessage(Component.text(tr?"Arama iznin yok.":"No permission to search.",NamedTextColor.RED));return true;
        }
        if(!p.getListeningPluginChannels().contains(CHANNEL)){
            p.sendMessage(Component.text(tr?"FrameGuide modunu ve Fabric API’yi yükle.":"Install FrameGuide for Fabric and Fabric API.",NamedTextColor.GOLD));return true;
        }
        UUID user=p.getUniqueId();
        String q=String.join(" ",args).strip();
        if(q.equalsIgnoreCase("stop") || q.equalsIgnoreCase("iptal") || q.equalsIgnoreCase("cancel")){
            routes.remove(user);send(p,"stop");return true;
        }
        long now=System.nanoTime();
        if(last.containsKey(user)&&now-last.get(user)<80_000_000L) return true;
        last.put(user,now);
        if(args.length==2 && args[0].equals("go")){
            Material type=Material.matchMaterial(args[1]);
            var match=type==null?null:frames.find(pos(p)).get(type);
            if(match==null){routes.remove(user);send(p,"lost");}
            else start(p,match.nearest());
        }else menu(p,q.substring(0,Math.min(q.length(),64)));
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String l,String[] args){
        return args.length==1?List.of(s instanceof Player p && p.locale().getLanguage().equals("tr")?"iptal":"stop"):List.of();
    }
    @EventHandler public void quit(PlayerQuitEvent e){
        UUID id=e.getPlayer().getUniqueId();last.remove(id);routes.remove(id);
    }
    @EventHandler public void change(PlayerChangedWorldEvent e){
        if(routes.remove(e.getPlayer().getUniqueId())!=null)send(e.getPlayer(),"stop");
    }
    private void tick(){
        var iter=routes.entrySet().iterator();
        while(iter.hasNext()){
            var route=iter.next();
            var p=Bukkit.getPlayer(route.getKey());
            var t=route.getValue();
            if(p==null){iter.remove();continue;}
            if(p.isDead()||!p.hasPermission("frameguide.use")||t.point().getWorld()!=p.getWorld()){
                iter.remove();send(p,"stop");continue;
            }
            if(!frames.valid(t)){
                var alt=frames.find(pos(p)).get(t.type());
                if(alt==null){iter.remove();send(p,"lost");}
                else start(p,alt.nearest());
            }else if(pos(p).distanceSquared(t.point())<=arrival*arrival){
                iter.remove();send(p,"arrive "+id(t.type()));
            }
        }
    }
}

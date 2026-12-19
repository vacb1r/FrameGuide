package dev.frameguide;

import org.bukkit.*;
import org.bukkit.entity.ItemFrame;
import org.bukkit.event.*;
import org.bukkit.event.world.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.*;
import java.nio.file.*;
import java.util.*;

final class FrameIndex implements Listener {
    record Area(UUID world, int x, int z) {
        Area(Chunk c) { this(c.getWorld().getUID(), c.getX(), c.getZ()); }
    }
    record Target(UUID id, Material type, Location point) {}
    record Match(Target nearest, double squared, int count) {}
    private record Saved(UUID id, Material type, double x, double y, double z) {
        Area area(UUID world) { return new Area(world, Location.locToBlock(x)>>4, Location.locToBlock(z)>>4); }
        Target in(World w) { return new Target(id,type,new Location(w,x,y,z)); }
    }

    private final Map<Area,List<Saved>> unloaded = new HashMap<>();
    private final JavaPlugin plugin;
    private final Path file;
    private final boolean remember;

    FrameIndex(JavaPlugin plugin) {
        this.plugin = plugin;
        remember = plugin.getConfig().getBoolean("remember-unloaded",true);
        file = plugin.getDataFolder().toPath().resolve("frames.tsv");
        if (!remember || !Files.exists(file)) return;
        try (var reader = Files.newBufferedReader(file)) {
            for (String line; (line=reader.readLine())!=null;) {
                try {
                    String[] r=line.split("\t");
                    UUID world=UUID.fromString(r[0]);
                    var saved=new Saved(UUID.fromString(r[1]),Material.valueOf(r[2]),
                            Double.parseDouble(r[3]),Double.parseDouble(r[4]),Double.parseDouble(r[5]));
                    add(unloaded,world,saved);
                } catch (RuntimeException ignored) { /* Skip obsolete entries after upgrades. */ }
            }
        } catch(IOException ex) { plugin.getLogger().warning(ex.toString()); }
        for (World w : Bukkit.getWorlds()) for (Chunk c : w.getLoadedChunks())
            if (c.isEntitiesLoaded()) unloaded.remove(new Area(c));
    }

    private static void add(Map<Area,List<Saved>> dest, UUID world, Saved saved) {
        dest.computeIfAbsent(saved.area(world),k->new ArrayList<>()).add(saved);
    }

    private static Saved read(ItemFrame frame) {
        Material item=frame.getItem().getType();
        if (item.isAir()) return null;
        Location l=frame.getLocation();
        return new Saved(frame.getUniqueId(),item,l.getX(),l.getY(),l.getZ());
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void load(EntitiesLoadEvent event) { unloaded.remove(new Area(event.getChunk())); }

    @EventHandler(priority=EventPriority.MONITOR)
    public void unload(EntitiesUnloadEvent event) {
        if (!remember) return;
        unloaded.remove(new Area(event.getChunk()));
        for (var entity : event.getEntities()) if (entity instanceof ItemFrame frame) {
            var item=read(frame);
            if (item!=null) add(unloaded,event.getWorld().getUID(),item);
        }
    }

    Map<Material,Match> find(Location from) {
        World world=from.getWorld();
        Map<Material,Match> found=new EnumMap<>(Material.class);
        for (ItemFrame f : world.getEntitiesByClass(ItemFrame.class)) {
            if (!f.isValid()) continue;
            Saved saved=read(f);
            if (saved!=null) consider(found,from,saved.in(world));
        }
        unloaded.forEach((area,rows)->{
            if (area.world.equals(world.getUID()))
                for (var row:rows) consider(found,from,row.in(world));
        });
        return found;
    }

    private static void consider(Map<Material,Match> found, Location from, Target t) {
        double d=from.distanceSquared(t.point);
        Match old=found.get(t.type);
        if (old==null) found.put(t.type,new Match(t,d,1));
        else if (d<old.squared) found.put(t.type,new Match(t,d,old.count+1));
        else found.put(t.type,new Match(old.nearest,old.squared,old.count+1));
    }

    boolean valid(Target t) {
        var w=t.point.getWorld();
        if (w.getEntity(t.id) instanceof ItemFrame f)
            return f.isValid() && f.getItem().getType()==t.type
                    && f.getLocation().distanceSquared(t.point)<0.01;
        var area=new Area(w.getUID(),t.point.getBlockX()>>4,t.point.getBlockZ()>>4);
        return unloaded.getOrDefault(area,List.of()).stream()
                .anyMatch(s->s.id.equals(t.id) && s.type==t.type);
    }

    void save() {
        try {
            if (!remember) { Files.deleteIfExists(file); return; }
            var all=new HashMap<>(unloaded);
            for (World w:Bukkit.getWorlds()) for (ItemFrame f:w.getEntitiesByClass(ItemFrame.class)) {
                var item=read(f);
                if (item!=null) add(all,w.getUID(),item);
            }
            var tmp=file.resolveSibling("frames.tmp");
            try (var out=Files.newBufferedWriter(tmp)) {
                for (var entry:all.entrySet()) for (var s:entry.getValue())
                    out.write(entry.getKey().world+"\t"+s.id+"\t"+s.type+"\t"+s.x+"\t"+s.y+"\t"+s.z+"\n");
            }
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
        } catch(IOException ex) { plugin.getLogger().warning(ex.toString()); }
    }
}


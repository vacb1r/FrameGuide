package dev.frameguide.client;

import com.google.gson.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.jar.JarFile;

import static dev.frameguide.client.FrameClient.msg;

final class FrameUpdates {
    private static final String REPO="vacb1r/FrameGuide";
    private static final String API="https://api.github.com/repos/"+REPO+"/releases/latest";
    private static final String MC="26.2";
    private static final String STABLE="(0|[1-9][0-9]{0,6})\\.(0|[1-9][0-9]{0,6})\\.(0|[1-9][0-9]{0,6})";
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("FrameGuide");
    record Release(String version,String hash){
        String name(){return "FrameGuide-Fabric-"+version+".jar";}
        String url(){return "https://github.com/"+REPO+"/releases/download/v"+version+"/"+name();}
    }
    private static Release available;
    private static volatile Runnable install;

    static void init(){
        var loader=FabricLoader.getInstance();
        Path root=loader.getGameDir().toAbsolutePath().normalize();
        var mod=loader.getModContainer("frameguide").orElseThrow();
        if(loader.isDevelopmentEnvironment() || mod.getOrigin().getPaths().size()!=1 ||
                Files.exists(loader.getConfigDir().resolve("frameguide-disable-updates")))return;
        Path current=mod.getOrigin().getPaths().getFirst().toAbsolutePath().normalize();
        if(!root.resolve("mods").equals(current.getParent()) || !current.toString().endsWith(".jar")
                || !Files.isRegularFile(current,LinkOption.NOFOLLOW_LINKS))return;
        String version=mod.getMetadata().getVersion().getFriendlyString();
        if(!version.matches(STABLE))return;
        ClientLifecycleEvents.CLIENT_STARTED.register(m->CompletableFuture.runAsync(()->{
            try{
                Release found=parse(get(API,512*1024),version);
                if(found!=null)m.execute(()->available=found);
            }catch(Exception e){LOG.info("FrameGuide update check skipped: {}",e.toString());}
        }));
        ClientTickEvents.END_CLIENT_TICK.register(m->{
            if(available==null || !(m.gui.screen() instanceof TitleScreen title))return;
            Release next=available;
            available=null;
            var prompt=new ConfirmScreen(accept->{
                if(accept)download(m,title,next,current,root);
                else m.gui.setScreen(title);
            },Component.literal("FrameGuide  "+version+" → "+next.version()),
                label("Yeni sürüm GitHub’dan indirilsin mi? İmzası doğrulandıktan sonra oyun kapanınca kurulur.",
                      "Download the new release from GitHub? It will be verified and installed when the game closes."),
                label("İndir ve kur","Download & install"),label("Şimdi değil","Not now"));
            m.gui.setScreen(prompt);
            prompt.setDelay(15);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(m->{Runnable job=install;if(job!=null)job.run();});
    }

    private static Component label(String tr,String en){return Component.literal(msg(tr,en));}

    static boolean newer(String candidate,String current){
        if(!candidate.matches(STABLE)||!current.matches(STABLE))return false;
        var a=candidate.split("\\.");var b=current.split("\\.");
        for(int i=0;i<3;i++){
            int d=Integer.parseInt(a[i])-Integer.parseInt(b[i]);
            if(d!=0)return d>0;
        }
        return false;
    }
    static Release parse(byte[] json,String current){
        var release=JsonParser.parseString(new String(json,StandardCharsets.UTF_8)).getAsJsonObject();
        if(release.get("draft").getAsBoolean()||release.get("prerelease").getAsBoolean())return null;
        String tag=release.get("tag_name").getAsString();
        if(!tag.startsWith("v")||!newer(tag.substring(1),current))return null;
        String version=tag.substring(1),name="FrameGuide-Fabric-"+version+".jar";
        String hash=null;
        boolean signed=false;
        for(var asset:release.getAsJsonArray("assets")){
            var a=asset.getAsJsonObject();
            if(!"uploaded".equals(a.get("state").getAsString()))continue;
            String file=a.get("name").getAsString();
            if(file.equals(name+".sig")&&a.get("size").getAsLong()==64)signed=true;
            if(file.equals(name)&&a.get("size").getAsLong()<=UpdateInstaller.MAX_BYTES){
                String digest=a.get("digest").getAsString();
                if(digest.matches("sha256:[a-f0-9]{64}"))hash=digest.substring(7);
            }
        }
        return signed&&hash!=null?new Release(version,hash):null;
    }

    private static byte[] get(String url,int limit) throws IOException {
        URI uri=URI.create(url);
        for(int i=0;i<4;i++){
            if(!"https".equals(uri.getScheme()) || !("github.com".equals(uri.getHost()) ||
                    "api.github.com".equals(uri.getHost()) || "release-assets.githubusercontent.com".equals(uri.getHost())))
                throw new IOException("Unexpected update host");
            var http=(HttpURLConnection)uri.toURL().openConnection();
            http.setInstanceFollowRedirects(false);
            http.setConnectTimeout(6000);http.setReadTimeout(12000);
            http.setRequestProperty("User-Agent","FrameGuide-Fabric");
            try{
                int status=http.getResponseCode();
                if(status==301||status==302||status==303||status==307||status==308){
                    uri=uri.resolve(http.getHeaderField("Location"));continue;
                }
                if(status!=200 || http.getContentLengthLong()>limit)throw new IOException("Update response "+status);
                try(var in=http.getInputStream()){
                    byte[] data=in.readNBytes(limit+1);
                    if(data.length>limit)throw new IOException("File too large");
                    return data;
                }
            }finally{http.disconnect();}
        }
        throw new IOException("Too many redirects");
    }

    static void validate(Path jar,String version) throws Exception {
        try(var archive=new JarFile(jar.toFile());var in=archive.getInputStream(archive.getJarEntry("fabric.mod.json"))){
            var meta=JsonParser.parseString(new String(in.readNBytes(65536),StandardCharsets.UTF_8)).getAsJsonObject();
            if(!"frameguide".equals(meta.get("id").getAsString()) ||
                    !version.equals(meta.get("version").getAsString()) ||
                    !MC.equals(meta.getAsJsonObject("depends").get("minecraft").getAsString()))
                throw new IOException("Wrong FrameGuide release or Minecraft version");
        }
    }

    private static void download(Minecraft m,TitleScreen title,Release next,Path current,Path root){
        var progress=new AlertScreen(()->m.gui.setScreen(title),Component.literal("FrameGuide "+next.version()),
                label("İndiriliyor ve imza doğrulanıyor…","Downloading and checking the signature…"),
                label("Arka planda sürdür","Continue in background"),true);
        m.gui.setScreen(progress);
        CompletableFuture.runAsync(()->{
            boolean ok=false;
            try{
                byte[] signature=get(next.url()+".sig",64);
                byte[] jar=get(next.url(),UpdateInstaller.MAX_BYTES);
                UpdateInstaller.verify(jar,next.hash(),signature);
                String oldHash=UpdateInstaller.digest(Files.readAllBytes(current));
                Path work=Files.createTempDirectory(Files.createDirectories(root.resolve(".frameguide")),"install-");
                Path stage=work.resolve("update.bin");
                Files.write(stage,jar,StandardOpenOption.CREATE_NEW);
                validate(stage,next.version());
                install=()->{
                    try{UpdateInstaller.launch(current,oldHash,next.version(),next.hash(),signature,work);}
                    catch(Exception e){LOG.warn("Could not launch FrameGuide installer",e);}
                };
                ok=true;
                LOG.info("FrameGuide {} verified for installation at exit",next.version());
            }catch(Exception e){LOG.warn("FrameGuide update failed",e);}
            boolean success=ok;
            m.execute(()->{
                if(m.gui.screen()!=progress)return;
                m.gui.setScreen(new AlertScreen(()->m.gui.setScreen(title),Component.literal("FrameGuide"),
                        success?label("İmza doğrulandı. Kurulum için oyunu tamamen kapatıp yeniden aç.",
                                "Signature verified. Fully quit and reopen Minecraft to apply the update."):
                                label("Güncelleme yüklenemedi. Mevcut sürüm korundu.",
                                      "Update failed. Your installed version is unchanged.")));
            });
        });
    }
}

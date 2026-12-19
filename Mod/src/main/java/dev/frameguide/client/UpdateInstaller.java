package dev.frameguide.client;

import java.io.IOException;
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Offline installer. Only standard JDK classes are available after the game exits. */
public final class UpdateInstaller {
    static final String KEY="MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEU8xnTVt5dct6kIiqNRC6b4hI9ikQ4Yxjmv7y9FEgxr8TjzaJsjipANr+7CgPkDFbjnRsjykRevTu2MHh3kNfkw==";
    static final int MAX_BYTES=8*1024*1024;

    static String digest(byte[] data) throws GeneralSecurityException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    static void verify(byte[] data,String hash,byte[] signature) throws GeneralSecurityException {
        if(data.length>MAX_BYTES || !digest(data).equals(hash))throw new SignatureException("SHA-256 mismatch");
        var key=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(KEY)));
        var verifier=Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(key);
        verifier.update(data);
        if(!verifier.verify(signature))throw new SignatureException("Invalid FrameGuide signature");
    }

    // Use a separate copy of this class alone so neither JVM holds the old mod open.
    static void launch(Path current,String oldHash,String version,String hash,byte[] signature,Path work) throws Exception {
        String name=UpdateInstaller.class.getName();
        String resource=name.replace('.','/')+".class";
        Path helper=work.resolve(resource);
        Files.createDirectories(helper.getParent());
        try(var in=UpdateInstaller.class.getResourceAsStream("/"+resource)){
            Files.copy(Objects.requireNonNull(in),helper);
        }
        String exe=System.getProperty("os.name").startsWith("Windows")?"javaw.exe":"java";
        Path java=Path.of(System.getProperty("java.home"),"bin",exe);
        new ProcessBuilder(java.toString(),"-Xmx96m","-cp",work.toString(),name,
                Long.toString(ProcessHandle.current().pid()),current.toString(),oldHash,version,hash,
                Base64.getEncoder().encodeToString(signature))
                .directory(work.getParent().toFile()).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(work.getParent().resolve("install.log").toFile())).start();
    }

    public static void main(String[] args) throws Exception {
        var parent=ProcessHandle.of(Long.parseLong(args[0]));
        if(parent.isPresent())parent.get().onExit().get(120,TimeUnit.SECONDS);
        Path current=Path.of(args[1]);
        Path dir=Path.of(UpdateInstaller.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if(!dir.getFileName().toString().startsWith("install-") ||
                !dir.getParent().getFileName().toString().equals(".frameguide"))throw new IOException("Invalid staging directory");
        Path stage=dir.resolve("update.bin");
        install(current,args[2],args[3],args[4],Base64.getDecoder().decode(args[5]),stage);
        System.out.println("FrameGuide "+args[3]+" installed");
        Path helper=stage.getParent().resolve(UpdateInstaller.class.getName().replace('.','/')+".class");
        Files.deleteIfExists(helper);
        for(Path folder=helper.getParent();folder.startsWith(dir);folder=folder.getParent()){
            Files.delete(folder);
        }
    }

    static void install(Path current,String oldHash,String version,String hash,byte[] signature,Path stage) throws Exception {
        Path mods=current.getParent();
        if(!mods.getFileName().toString().equals("mods") || !current.getFileName().toString().endsWith(".jar")
                || !version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")
                || !Files.isRegularFile(current,LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(stage,LinkOption.NOFOLLOW_LINKS)
                || Files.size(current)>MAX_BYTES || Files.size(stage)>MAX_BYTES)
            throw new IOException("Unexpected mod path or size");
        byte[] old=Files.readAllBytes(current);
        if(!digest(old).equals(oldHash))throw new IOException("Installed mod changed");
        byte[] next=Files.readAllBytes(stage);
        verify(next,hash,signature);
        Path target=mods.resolve("FrameGuide-Fabric-"+version+".jar");
        if(!current.equals(target) && Files.exists(target))throw new IOException("Target already exists");
        Path backup=stage.getParent().getParent().resolve("previous.jar.bak");
        Path tmp=Files.createTempFile(mods,".frameguide-",".tmp");
        try{
            Files.write(tmp,old);
            Files.move(tmp,backup,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            Files.write(tmp,next,StandardOpenOption.CREATE_NEW);
            Files.move(tmp,current,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            if(!target.equals(current))Files.move(current,target);
            Files.delete(stage);
        }finally{Files.deleteIfExists(tmp);}
    }
}

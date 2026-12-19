package dev.frameguide.client;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

public final class UpdateCheck {
    public static void main(String[] args) throws Exception {
        String hash="ab".repeat(32);
        String json="""
            {"tag_name":"v2.10.0","draft":false,"prerelease":false,"assets":[
            {"state":"uploaded","size":64,"name":"FrameGuide-Fabric-2.10.0.jar.sig"},
            {"state":"uploaded","size":86000,"name":"FrameGuide-Fabric-2.10.0.jar","digest":"sha256:%s"}]}
            """.formatted(hash);
        if(!FrameUpdates.parse(json.getBytes(StandardCharsets.UTF_8),"2.9.1").hash().equals(hash))
            throw new AssertionError("Semver comparison");
        for(String input:new String[]{json.replace("false","true"),json.replace("jar.sig","jar.txt"),
                json.replace("v2.10.0","v2.10.0-beta"),json.replace(hash,"00"),
                json.replace("86000","100000000"),json.replace("Fabric","Paper")})
            if(FrameUpdates.parse(input.getBytes(StandardCharsets.UTF_8),"2.9.1")!=null)
                throw new AssertionError("Unsafe update");
        for(String version:new String[]{"2.10.0","3.0.0"})
            if(FrameUpdates.parse(json.getBytes(StandardCharsets.UTF_8),version)!=null)
                throw new AssertionError("Downgrade");
        byte[] invalid={1,2,3};
        try{
            UpdateInstaller.verify(invalid,UpdateInstaller.digest(invalid),new byte[64]);
            throw new AssertionError("Signature accepted");
        }catch(GeneralSecurityException expected){}
        System.out.println("Update selection and signature rejection checks passed");
    }
}

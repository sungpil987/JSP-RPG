package kr.jsp.rpg.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class RpgHudConfig {
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    boolean showEffects=true;
    boolean showCombat=true;
    boolean showSkills=true;
    boolean showIdentity=true,showMap=true,showQuest=true,showVitals=true;
    boolean statusBottom=false,mapBottom=false,questLeft=false;
    float scale=1.0f;

    static RpgHudConfig load(){
        Path file=FabricLoader.getInstance().getConfigDir().resolve("jsp-rpg-client.json");
        try{
            if(Files.isRegularFile(file)){
                RpgHudConfig cfg=GSON.fromJson(Files.readString(file),RpgHudConfig.class);
                if(cfg!=null){cfg.scale=Math.max(.75f,Math.min(1.4f,cfg.scale));return cfg;}
            }
        }catch(IOException|RuntimeException ignored){}
        return new RpgHudConfig();
    }
    void save(){
        Path file=FabricLoader.getInstance().getConfigDir().resolve("jsp-rpg-client.json");
        try{Files.createDirectories(file.getParent());Files.writeString(file,GSON.toJson(this));}
        catch(IOException ignored){}
    }
}

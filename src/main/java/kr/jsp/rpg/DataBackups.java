package kr.jsp.rpg;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.plugin.java.JavaPlugin;

/** Rolling safety copies of the plugin config, which contains player progression. */
final class DataBackups {
    private static final int RETAIN=7;
    private static final Duration INTERVAL=Duration.ofHours(24);
    private static final DateTimeFormatter NAME=DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
    private final JavaPlugin plugin;
    private final Path directory;

    DataBackups(JavaPlugin plugin){this.plugin=plugin;directory=plugin.getDataFolder().toPath().resolve("backups");}

    void snapshotIfDue(){
        plugin.saveConfig();
        Path source=plugin.getDataFolder().toPath().resolve("config.yml");
        if(!Files.isRegularFile(source))return;
        try{
            Files.createDirectories(directory);
            List<Path> backups=list();
            if(!backups.isEmpty()&&Files.getLastModifiedTime(backups.get(0)).toInstant().plus(INTERVAL).isAfter(Instant.now()))return;
            Path target=directory.resolve("config-"+NAME.format(Instant.now())+".yml");
            Path temporary=directory.resolve(target.getFileName()+".tmp");
            Files.copy(source,temporary,StandardCopyOption.REPLACE_EXISTING);
            try{Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);}
            backups=list();
            for(int i=RETAIN;i<backups.size();i++)Files.deleteIfExists(backups.get(i));
            plugin.getLogger().info("Player-data config snapshot saved: "+target.getFileName());
        }catch(IOException ex){plugin.getLogger().warning("Could not create player-data backup; server will continue: "+ex.getMessage());}
    }

    String diagnostic(){
        try{
            List<Path> backups=list();
            return backups.isEmpty()?"백업=없음":"백업="+backups.get(0).getFileName()+" / 보관="+backups.size()+"개";
        }catch(IOException ex){return "백업=확인 실패 ("+ex.getMessage()+")";}
    }

    private List<Path> list() throws IOException{
        if(!Files.isDirectory(directory))return List.of();
        try(Stream<Path> files=Files.list(directory)){
            return files.filter(path->path.getFileName().toString().startsWith("config-")&&path.getFileName().toString().endsWith(".yml"))
                    .sorted(Comparator.comparing((Path path)->{try{return Files.getLastModifiedTime(path);}catch(IOException ex){return java.nio.file.attribute.FileTime.fromMillis(0);}}).reversed())
                    .toList();
        }
    }
}

package dev.twrbot;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraftforge.fml.loading.FMLPaths;

/** Client-side, per-account gather form preferences, shared across worlds. */
final class GatherDraft {
    record Values(boolean wood,boolean auto,String x,String y,String z,String radius,String mine,String logs,String count) {
        static Values defaults(){return new Values(false,true,"","","","16","minecraft:coal_ore","#minecraft:logs","32");}
        String filter(){return wood?logs:mine;}
    }
    static Path path(UUID user){return FMLPaths.CONFIGDIR.get().resolve("twrbot").resolve("gather").resolve(user+".properties");}
    static Values load(Path path) throws IOException {
        var d=Values.defaults();var p=new Properties();
        if(Files.exists(path))try(var in=Files.newInputStream(path)){p.load(in);}
        return new Values(Boolean.parseBoolean(p.getProperty("wood","false")),Boolean.parseBoolean(p.getProperty("auto","true")),
            p.getProperty("x",d.x),p.getProperty("y",d.y),p.getProperty("z",d.z),p.getProperty("radius",d.radius),
            p.getProperty("mine",d.mine),p.getProperty("logs",d.logs),p.getProperty("count",d.count));
    }
    static void save(Path path,Values d) throws IOException {
        Files.createDirectories(path.getParent());
        var p=new Properties();p.setProperty("wood",Boolean.toString(d.wood));p.setProperty("auto",Boolean.toString(d.auto));
        p.setProperty("x",d.x);p.setProperty("y",d.y);p.setProperty("z",d.z);p.setProperty("radius",d.radius);
        p.setProperty("mine",d.mine);p.setProperty("logs",d.logs);p.setProperty("count",d.count);
        Path tmp=Files.createTempFile(path.getParent(),"gather-",".tmp");
        try {try(var out=Files.newOutputStream(tmp)){p.store(out,"TWRBot gather preferences");}
            try{Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}
        } finally {Files.deleteIfExists(tmp);}
    }
}

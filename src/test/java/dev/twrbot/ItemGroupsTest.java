package dev.twrbot;

import java.nio.file.*;
import java.util.*;

public final class ItemGroupsTest {
    private static void check(boolean ok) {if(!ok)throw new AssertionError("Global group test failed");}
    public static void main(String[] args)throws Exception {
        Path root=Files.createTempDirectory(Path.of("build").toAbsolutePath(),"twrbot-groups-test-");
        UUID alice=UUID.randomUUID(),bob=UUID.randomUUID();
        try {
            var worldOne=new ItemGroups(root);
            worldOne.put(alice,"Wood",List.of("minecraft:oak_log","#minecraft:logs","minecraft:oak_log"));
            worldOne.put(bob,"wood",List.of("minecraft:coal"));
            check(worldOne.members(alice,"WOOD").equals(List.of("minecraft:oak_log","#minecraft:logs")));
            check(worldOne.members(bob,"wood").equals(List.of("minecraft:coal")));
            var worldTwo=new ItemGroups(root);
            check(worldTwo.list(alice).equals(worldOne.list(alice)));
            worldTwo.put(alice,"wood",List.of("minecraft:spruce_log"));
            check(worldTwo.members(alice,"wood").equals(List.of("minecraft:spruce_log")));
            var restarted=new ItemGroups(root);
            check(restarted.members(alice,"wood").equals(List.of("minecraft:spruce_log")));
            check(restarted.remove(alice,"wood"));
            check(new ItemGroups(root).members(alice,"wood").isEmpty());
            check(new ItemGroups(root).members(bob,"wood").equals(List.of("minecraft:coal")));
            try {restarted.put(alice,"bad",List.of("@wood"));throw new AssertionError("Nested group");}catch(IllegalArgumentException expected){}
            try {restarted.put(alice,"bad",List.of("*"));throw new AssertionError("Wildcard");}catch(IllegalArgumentException expected){}
            var malformed=UUID.randomUUID();var malformedFile=root.resolve(malformed+".json");
            Files.writeString(malformedFile,"not-json");
            try {restarted.put(malformed,"new",List.of("minecraft:coal"));throw new AssertionError("Corrupt file overwritten");}catch(IllegalArgumentException expected){}
            check(Files.readString(malformedFile).equals("not-json"));
            Files.deleteIfExists(malformedFile);
        } finally {
            Files.deleteIfExists(root.resolve(alice+".json"));
            Files.deleteIfExists(root.resolve(bob+".json"));
            Files.deleteIfExists(root);
        }
        System.out.println("Global group persistence, cross-world reload, user isolation, update, deletion and validation checks passed.");
    }
}


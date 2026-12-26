package dev.twrbot;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraftforge.fml.loading.FMLPaths;

/** Per-player global configuration, independent of the active world. */
final class ItemGroups {
    static final int MAX_GROUPS=64, MAX_MEMBERS=128, MAX_RULE_CHARS=1800;
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(ItemGroups.class);
    private static ItemGroups shared;
    private final Path root;
    private final Map<UUID,Map<String,List<String>>> cache=new HashMap<>();
    private final Set<UUID> reportedErrors=new HashSet<>();
    ItemGroups(Path root) {this.root=root;}
    static synchronized ItemGroups global() {
        if(shared==null)shared=new ItemGroups(FMLPaths.CONFIGDIR.get().resolve("twrbot").resolve("item-groups"));
        return shared;
    }
    static String normalize(String name) {
        if(name==null || !name.matches("[A-Za-z0-9_-]{1,32}"))throw new IllegalArgumentException("Group name: 1-32 ASCII letters, numbers, _ or -");
        return name.toLowerCase(Locale.ROOT);
    }
    private Path file(UUID owner) {return root.resolve(owner.toString()+".json");}
    synchronized Map<String,List<String>> list(UUID owner) {
        var current=cache.get(owner);if(current!=null)return current;
        var p=file(owner);
        Map<String,List<String>> loaded=new TreeMap<>();
        if(Files.exists(p)) {
            try(var reader=Files.newBufferedReader(p,StandardCharsets.UTF_8)) {
                var document=JsonParser.parseReader(reader).getAsJsonObject();
                if(document.get("version").getAsInt()!=1)throw new IOException("Unsupported item group version");
                var groups=document.getAsJsonObject("groups");
                if(groups.size()>MAX_GROUPS)throw new IOException("Too many groups");
                for(var e:groups.entrySet()) {
                    String n=normalize(e.getKey());var members=new ArrayList<String>();
                    for(var member:e.getValue().getAsJsonArray())members.add(member.getAsString());
                    if(loaded.put(n,validateMembers(members))!=null)throw new IOException("Duplicate group name");
                }
            } catch(IOException | RuntimeException e) {
                throw new IllegalArgumentException("Cannot read global item groups; original file preserved",e);
            }
        }
        var immutable=Collections.unmodifiableMap(loaded);cache.put(owner,immutable);return immutable;
    }
    static List<String> validateMembers(Collection<String> input) {
        List<String> members=List.copyOf(new LinkedHashSet<>(input));
        if(members.isEmpty() || members.size()>MAX_MEMBERS || String.join(",",members).length()>MAX_RULE_CHARS)
            throw new IllegalArgumentException("Group requires 1-128 members, max 1800 characters");
        for(String m:members) {
            if(!m.matches("#?[a-z0-9_.-]+:[a-z0-9/._-]+"))throw new IllegalArgumentException("Only item IDs and #item tags are allowed in groups: "+m);
        }
        return members;
    }
    synchronized void put(UUID owner,String name,List<String> members) {
        name=normalize(name); var next=new TreeMap<>(list(owner));
        if(!next.containsKey(name) && next.size()>=MAX_GROUPS)throw new IllegalArgumentException("Maximum 64 groups");
        next.put(name,validateMembers(members));write(owner,next);
    }
    synchronized boolean remove(UUID owner,String name) {
        var next=new TreeMap<>(list(owner));
        if(next.remove(normalize(name))==null)return false;
        write(owner,next);return true;
    }
    /** Read errors fail closed; no accidental wildcard and no tick crash. */
    synchronized List<String> members(UUID owner,String name) {
        try {return list(owner).getOrDefault(normalize(name),List.of());}
        catch(IllegalArgumentException e) {
            if(reportedErrors.add(owner))LOG.warn("Cannot resolve item group for {}",owner,e);
            return List.of();
        }
    }
    private void write(UUID owner,Map<String,List<String>> next) {
        Path temporary=null;
        try {
            Files.createDirectories(root);
            JsonObject doc=new JsonObject();doc.addProperty("version",1);doc.add("groups",GSON.toJsonTree(next));
            temporary=Files.createTempFile(root,owner.toString(),".tmp");
            Files.writeString(temporary,GSON.toJson(doc)+"\n",StandardCharsets.UTF_8);
            try {Files.move(temporary,file(owner),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temporary,file(owner),StandardCopyOption.REPLACE_EXISTING);}
            cache.put(owner,Collections.unmodifiableMap(new TreeMap<>(next)));reportedErrors.remove(owner);
        } catch(IOException | RuntimeException e) {
            throw new IllegalArgumentException("Cannot save global item groups; changes not applied",e);
        } finally {
            if(temporary!=null)try{Files.deleteIfExists(temporary);}catch(IOException ignored){}
        }
    }
}

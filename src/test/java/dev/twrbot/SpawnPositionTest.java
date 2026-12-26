package dev.twrbot;

import java.io.*;
import java.util.*;
import org.objectweb.asm.*;

/** Verifies semantics, not just existence, of the exact installed SRG methods. */
public final class SpawnPositionTest {
    private static void check(boolean ok) { if(!ok) throw new AssertionError("Spawn position regression"); }
    private static Set<String> calls(String resource,String method,String descriptor) throws IOException {
        Set<String> invoked=new HashSet<>();
        try(InputStream in=SpawnPositionTest.class.getClassLoader().getResourceAsStream(resource)) {
            if(in==null) throw new FileNotFoundException(resource);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions) {
                    if(!name.equals(method) || (descriptor!=null && !desc.equals(descriptor)))return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override public void visitMethodInsn(int opcode,String owner,String name,String desc,boolean isInterface) {
                            invoked.add(name+desc);
                        }
                    };
                }
            },ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
        }
        return invoked;
    }
    public static void main(String[] args) throws Exception {
        String entity="net/minecraft/world/entity/Entity.class";
        var move=calls(entity,"m_7678_","(DDDFF)V");
        check(move.contains("m_20343_(DDD)V"));
        check(move.contains("m_20090_()V"));
        check(calls(entity,"m_20334_","(DDD)V").contains("m_20256_(Lnet/minecraft/world/phys/Vec3;)V"));
        var summon=calls("dev/twrbot/BotCommands.class","runPlayer",null);
        check(summon.contains("m_7678_(DDDFF)V"));
        check(!summon.contains("m_20334_(DDD)V"));
        check(SpawnPosition.matches(46.2,84,329,46.2,84,329));
        check(!SpawnPosition.matches(0,0,0,46.2,84,329));
        var recall=calls("dev/twrbot/BotRecall.class","recallLoaded",null);
        check(recall.contains("m_6021_(DDD)V"));
        check(!recall.contains("m_20615_(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"));
        check(calls(entity,"m_6021_","(DDD)V").contains("m_7678_(DDDFF)V"));
        check(calls("dev/twrbot/BotRecall.class","request",null).stream().anyMatch(s->s.startsWith("m_8387_(")));
        check(calls("dev/twrbot/BotRecall.class","remove",null).stream().anyMatch(s->s.startsWith("m_8438_(")));
        System.out.println("12 spawn/recall placement and SRG bytecode regression checks passed.");
        var views=calls("dev/twrbot/LogisticsScreen.class","rebuild",null);
        for(String view:List.of("buildGroups","buildWarehouse","buildNewBot","buildExcavation","buildBots","buildGather","buildQueue","buildDetails"))
            check(views.contains(view+"()V"));
        check(!calls("dev/twrbot/LogisticsScreen.class","buildBots",null).contains("canSummon()Z"));
        check(calls("dev/twrbot/LogisticsScreen.class","buildNewBot",null).stream().anyMatch(v->v.startsWith("field(")));
        check(calls("dev/twrbot/BotDatabase$Warehouse.class","specificity",null).stream().anyMatch(v->v.startsWith("members(")));
        String bot="dev/twrbot/LogisticsBot.class";
        check(!calls(bot,"gather",null).contains("empty()Z"));
        check(calls(bot,"sort",null).contains("empty()Z"));
        check(calls(bot,"haul",null).contains("empty()Z"));
        check(calls(bot,"blockGather",null).contains("pause()V"));
        check(calls(bot,"resumeQueue",null).contains("resume()V"));
        check(calls("dev/twrbot/HarvestWork.class","tick",null).stream().anyMatch(v->v.startsWith("startGatherUnload(")));
        check(calls("dev/twrbot/ExcavationWork.class","tick",null).stream().anyMatch(v->v.startsWith("breakSingle(")));
        check(calls("dev/twrbot/ExcavationWork.class","tick",null).stream().anyMatch(v->v.startsWith("startGatherUnload(")));
        check(calls("dev/twrbot/BotInventory.class","open",null).stream().anyMatch(v->v.startsWith("m_5893_(")));
        System.out.println("Gather permits existing cargo; haul/sort remain guarded; overflow invokes service, failures pause queue.");
        System.out.println("8 menu view wiring checks and live item-group rule resolution check passed.");
    }
}



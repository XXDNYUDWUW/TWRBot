package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import ht.treechop.common.chop.ChopUtil;
import ht.treechop.common.settings.*;

/** Original adapter to the installed TreeChop runtime. Never modifies global settings. */
final class TreeChopBridge {
    static boolean chopped(BlockState s){
        return "treechop:chopped_log".equals(String.valueOf(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(s.m_60734_())));
    }
    static BlockState original(ServerLevel level,BlockPos p,BlockState state){
        return chopped(state)?ChopUtil.getLogState(level,p):state;
    }
    record Tree(Set<BlockPos> logs,Set<BlockPos> leaves,BlockPos root,AABB drops) {
        boolean permitted(ServerLevel l,ServerPlayer p){
            for(var pos:logs)if(!l.m_46749_(pos)||!l.m_7966_(p,pos)||!l.m_6857_().m_61937_(pos))return false;
            for(var pos:leaves)if(!l.m_46749_(pos)||!l.m_7966_(p,pos)||!l.m_6857_().m_61937_(pos))return false;
            return true;
        }
        boolean allLoaded(ServerLevel l){return logs.stream().allMatch(l::m_46749_);}
        int remaining(ServerLevel l){
            int n=0;for(var p:logs)if(l.m_46749_(p)&&ChopUtil.isBlockALog(l,p))n++;return n;
        }
        int chops(ServerLevel l){return ChopUtil.getNumChops(l,logs);}
    }
    static Tree detect(ServerLevel l,ServerPlayer p,LogisticsBot bot,BlockPos candidate){
        var data=ChopUtil.getTree(l,candidate);
        if(data==null||!data.isAProperTree(true))return null;
        Set<BlockPos> logs=Set.copyOf(data.getLogBlocksOrEmpty());
        if(logs.isEmpty()||logs.size()>8096)return null;
        Set<BlockPos> leaves=new HashSet<>();data.forEachLeaves(leaves::add);
        if(leaves.size()>8096)return null;
        BlockPos root=logs.stream().min(Comparator.comparingInt(BlockPos::m_123342_)
            .thenComparingDouble(pos->bot.m_20238_(net.minecraft.world.phys.Vec3.m_82512_(pos)))).orElse(candidate);
        int minX=root.m_123341_(),minY=root.m_123342_(),minZ=root.m_123343_(),maxX=minX,maxY=minY,maxZ=minZ;
        var all=new HashSet<>(logs);all.addAll(leaves);
        for(var pos:all){minX=Math.min(minX,pos.m_123341_());minY=Math.min(minY,pos.m_123342_());minZ=Math.min(minZ,pos.m_123343_());
            maxX=Math.max(maxX,pos.m_123341_());maxY=Math.max(maxY,pos.m_123342_());maxZ=Math.max(maxZ,pos.m_123343_());}
        var tree=new Tree(logs,Set.copyOf(leaves),root,new AABB(minX-2,minY-2,minZ-2,maxX+3,maxY+3,maxZ+3));
        return tree.permitted(l,p)?tree:null;
    }
    static boolean breakSingle(ServerPlayer fake,BlockPos pos){
        if(!(fake instanceof ChoppingEntity entity))throw new IllegalStateException("TreeChop player integration unavailable");
        var old=entity.getChopData();
        entity.setChopData(new SyncedChopData(new ChopSettings().setChoppingEnabled(false).setFellingEnabled(false)));
        try{return fake.f_8941_.m_9280_(pos);}finally{entity.setChopData(old);}
    }
    /** Forge BreakEvent is still dispatched; TreeChop may cancel vanilla break after a successful chop. */
    static boolean breakOnce(ServerPlayer fake,BlockPos pos,boolean wood){
        if(!wood)return fake.f_8941_.m_9280_(pos);
        if(!(fake instanceof ChoppingEntity entity))throw new IllegalStateException("TreeChop player integration unavailable");
        var old=entity.getChopData();
        var settings=new ChopSettings().setChoppingEnabled(true).setFellingEnabled(true)
            .setTreesMustHaveLeaves(true).setSneakBehavior(SneakBehavior.NONE);
        entity.setChopData(new SyncedChopData(settings));
        try{return fake.f_8941_.m_9280_(pos);}
        finally{entity.setChopData(old);}
    }
}

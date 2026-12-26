package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Original segmented waypoint routing around native mob navigation's short search horizon. */
final class LongRoute {
    private BlockPos goal,waypoint;
    private int attempts;
    private double lastDistance=Double.POSITIVE_INFINITY;
    void reset(){goal=waypoint=null;attempts=0;lastDistance=Double.POSITIVE_INFINITY;}
    boolean advance(LogisticsBot bot,ServerLevel level,BlockPos target){
        var nav=bot.m_21573_();
        if(!target.equals(goal)){reset();goal=target;}
        double distance=bot.m_20238_(Vec3.m_82512_(target));
        if(waypoint!=null&&!nav.m_26571_()&&++attempts<120)return true;
        if(waypoint!=null){
            // Require progress to avoid looping when the destination is obstructed.
            if(distance>=lastDistance-1){reset();return false;}
            nav.m_26573_();waypoint=null;attempts=0;
        }
        lastDistance=distance;
        double dx=target.m_123341_()+.5-bot.m_20185_(),dz=target.m_123343_()+.5-bot.m_20189_();
        double horizontal=Math.hypot(dx,dz);
        if(horizontal<1)return false;
        double ux=dx/horizontal,uz=dz/horizontal;
        for(int step:new int[]{24,16,8}){
            double length=Math.min(step,Math.max(1,horizontal-1));var goals=new HashSet<BlockPos>();
            for(int side:new int[]{0,-4,4,-8,8})for(int dy=-6;dy<=6;dy+=2){
                var p=BlockPos.m_274561_(bot.m_20185_()+ux*length-uz*side,bot.m_20186_()+dy,bot.m_20189_()+uz*length+ux*side);
                if(level.m_46749_(p)&&!level.m_151570_(p)&&Vec3.m_82512_(p).m_82557_(Vec3.m_82512_(target))<distance-4)goals.add(p);
            }
            if(goals.isEmpty())continue;
            var path=nav.m_26548_(goals,1);
            if(path!=null&&path.m_77403_()&&nav.m_26536_(path,1)){waypoint=path.m_77406_();return true;}
        }
        reset();return false;
    }
}

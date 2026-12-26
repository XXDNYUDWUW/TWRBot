package dev.twrbot;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.block.state.BlockState;

/** Search loaded chunk sections only, eliminating sections whose palette has no matching block. */
final class LoadedGatherScan {
    private final BlockPos center;
    private final int radius;
    private final List<int[]> chunks=new ArrayList<>();
    private int chunkIndex,section,index;
    LoadedGatherScan(BlockPos center,int radius){
        if(radius<1||radius>GatherScan.MAX_RADIUS)throw new IllegalArgumentException("Radius 1-512");
        this.center=center;this.radius=radius;
        int cx=center.m_123341_()>>4,cz=center.m_123343_()>>4;
        for(int x=(center.m_123341_()-radius)>>4;x<=(center.m_123341_()+radius)>>4;x++)
            for(int z=(center.m_123343_()-radius)>>4;z<=(center.m_123343_()+radius)>>4;z++)chunks.add(new int[]{x,z});
        chunks.sort(Comparator.comparingInt(p->Math.max(Math.abs(p[0]-cx),Math.abs(p[1]-cz))));
    }
    boolean exhausted(){return chunkIndex>=chunks.size();}
    int progress(){return chunkIndex;}
    int total(){return chunks.size();}
    boolean contains(BlockPos p){return Math.abs((long)p.m_123341_()-center.m_123341_())<=radius &&
        Math.abs((long)p.m_123342_()-center.m_123342_())<=radius && Math.abs((long)p.m_123343_()-center.m_123343_())<=radius;}
    private void nextChunk(){chunkIndex++;section=index=0;}
    void batch(ServerLevel level,Predicate<BlockState> filter,List<BlockPos> out){
        int budget=4096,metadata=128;
        while(!exhausted()&&budget>0&&metadata>0&&out.size()<32){
            var c=chunks.get(chunkIndex);
            var chunk=level.m_7726_().m_7131_(c[0],c[1]);
            if(chunk==null){nextChunk();metadata--;continue;}
            var sections=chunk.m_7103_();
            if(section>=sections.length){nextChunk();metadata--;continue;}
            LevelChunkSection s=sections[section];
            int baseY=level.m_141937_()+section*16;
            if(index==0){
                metadata--;
                if(baseY>center.m_123342_()+radius||baseY+15<center.m_123342_()-radius||s.m_188008_()||!s.m_63002_(filter)){section++;continue;}
            }
            int i=index++;budget--;
            int x=i&15,z=(i>>4)&15,y=(i>>8)&15;
            if(index>=4096){index=0;section++;}
            if(!filter.test(s.m_62982_(x,y,z)))continue;
            var p=new BlockPos((c[0]<<4)+x,baseY+y,(c[1]<<4)+z);
            if(contains(p))out.add(p);
        }
    }
}

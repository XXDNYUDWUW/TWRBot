package dev.twrbot;
import java.util.*;
import net.minecraft.core.BlockPos;

/** Finite, explicitly bounded coordinates; no expansion past the selected volume. */
final class ExcavationPlan {
    static final int MAX_VOLUME=32768, MAX_LENGTH=128;
    final String kind;
    final List<BlockPos> blocks;
    private ExcavationPlan(String kind,List<BlockPos> blocks){this.kind=kind;this.blocks=List.copyOf(blocks);}
    static ExcavationPlan tunnel(BlockPos start,String direction,int length,int width,int height){
        if(length<1||length>MAX_LENGTH||width<1||width>5||width%2==0||height<2||height>4)
            throw new IllegalArgumentException("Tunnel length 1-128, odd width 1-5, height 2-4");
        int dx=0,dz=0;
        switch(direction.toLowerCase(Locale.ROOT)){case "north"->dz=-1;case "south"->dz=1;case "east"->dx=1;case "west"->dx=-1;default->throw new IllegalArgumentException("Direction north/south/east/west");}
        var result=new ArrayList<BlockPos>();
        for(int step=0;step<length;step++)for(int i=0;i<width;i++)for(int y=height-1;y>=0;y--){
            int side=i==0?0:(i%2==1?-1:1)*((i+1)/2);
            result.add(new BlockPos(Math.addExact(start.m_123341_(),dx*step-dz*side),Math.addExact(start.m_123342_(),y),Math.addExact(start.m_123343_(),dz*step+dx*side)));
        }
        return new ExcavationPlan("tunnel",result);
    }
    static ExcavationPlan clear(BlockPos a,BlockPos b){
        int x0=Math.min(a.m_123341_(),b.m_123341_()),x1=Math.max(a.m_123341_(),b.m_123341_());
        int y0=Math.min(a.m_123342_(),b.m_123342_()),y1=Math.max(a.m_123342_(),b.m_123342_());
        int z0=Math.min(a.m_123343_(),b.m_123343_()),z1=Math.max(a.m_123343_(),b.m_123343_());
        long dx=(long)x1-x0+1,dy=(long)y1-y0+1,dz=(long)z1-z0+1;
        if(dx>128||dy>128||dz>128||dx*dy*dz>MAX_VOLUME)throw new IllegalArgumentException("Clear maximum 128 per axis and 32768 blocks");
        var result=new ArrayList<BlockPos>();
        for(long y=y1;y>=y0;y--)for(long x=x0;x<=x1;x++)for(long i=0;i<dz;i++){
            long z=(x-x0)%2==0?z0+i:z1-i;
            result.add(new BlockPos((int)x,(int)y,(int)z));
        }
        return new ExcavationPlan("clear",result);
    }
}

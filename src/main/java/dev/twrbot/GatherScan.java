package dev.twrbot;

import net.minecraft.core.BlockPos;

/** Incremental nearest-shell cube scan: every coordinate exactly once, O(1) memory. */
final class GatherScan {
    static final int MAX_RADIUS=512, BUDGET=4096;
    private final BlockPos center;
    private final int radius;
    private int shell=0,index=0;
    GatherScan(BlockPos center,int radius) {
        if(radius<1 || radius>MAX_RADIUS)throw new IllegalArgumentException("Radius 1-512");
        this.center=center;this.radius=radius;
    }
    BlockPos next() {
        if(shell>radius)return null;
        int r=shell, x,y,z;
        if(r==0){shell++;return center;}
        int n=2*r+1,m=2*r-1;
        int a=2*n*n,b=2*m*n,c=2*m*m;
        int i=index++;
        if(i<a){x=i<n*n?-r:r;i%=n*n;y=i/n-r;z=i%n-r;}
        else if(i<a+b){i-=a;y=i<m*n?-r:r;i%=m*n;x=i/n-r+1;z=i%n-r;}
        else {i-=a+b;z=i<m*m?-r:r;i%=m*m;x=i/m-r+1;y=i%m-r+1;}
        if(index==a+b+c){index=0;shell++;}
        return new BlockPos(center.m_123341_()+x,center.m_123342_()+y,center.m_123343_()+z);
    }
    boolean exhausted(){return shell>radius;}
    int shell(){return Math.min(shell,radius);}
}

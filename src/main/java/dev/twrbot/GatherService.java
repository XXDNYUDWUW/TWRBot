package dev.twrbot;
import net.minecraft.core.BlockPos;

/** A nested service trip, independent from the FIFO. The active gather job is retained. */
final class GatherService {
    enum Phase { UNLOAD, RETURN, BLOCKED }
    final BlockPos origin;
    private Phase phase=Phase.UNLOAD, resumePhase=Phase.UNLOAD;
    GatherService(BlockPos origin){this.origin=origin;}
    Phase phase(){return phase;}
    void returning(){phase=Phase.RETURN;}
    void block(){if(phase!=Phase.BLOCKED){resumePhase=phase;phase=Phase.BLOCKED;}}
    void resume(){if(phase==Phase.BLOCKED)phase=resumePhase;}
}

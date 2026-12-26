package dev.twrbot;
import net.minecraft.nbt.CompoundTag;
final class CargoLayout {
    static final int SLOTS=27;
    static boolean slotHasRoom(int count,int itemLimit,int slotLimit){
        return count<Math.min(itemLimit,slotLimit);
    }
    static CompoundTag expand(CompoundTag original){
        var copy=original.m_6426_();copy.m_128405_("Size",SLOTS);return copy;
    }
}

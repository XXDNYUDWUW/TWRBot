package dev.twrbot;

/** A quick-move must conserve the selected item across both inventories. */
final class TransferCheck {
    static int moved(boolean loading, int playerBefore, int playerAfter,
                     int containerBefore, int containerAfter) {
        int playerDelta = playerAfter - playerBefore;
        int containerDelta = containerAfter - containerBefore;
        if (playerDelta != -containerDelta) return -1;
        int moved = loading ? playerDelta : -playerDelta;
        return moved >= 0 ? moved : -1;
    }
}

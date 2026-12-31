package com.fjordsandfathoms.atlas;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;

/**
 * What the server tells a client about its player's voyage.
 *
 * @param reset forget everything that was sent before
 * @param seed  the seed of the terrain, for drawing the atlas. This is not the world seed.
 * @param bank  the fog bank on the map in the Overworld, or null
 * @param seen  regions of the chart that changed
 * @param marks landmarks that changed
 */
public record ChartSync(boolean reset, long seed, FogBank bank, Map<Long, long[]> seen, Map<Long, Integer> marks) {
    public static ChartSync read(FriendlyByteBuf buf) {
        boolean reset = buf.readBoolean();
        long seed = buf.readLong();
        FogBank bank = buf.readBoolean() ? new FogBank(buf.readInt(), buf.readInt(), 0) : null;
        Map<Long, long[]> seen = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) {
            seen.put(buf.readLong(), buf.readLongArray());
        }
        Map<Long, Integer> marks = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) {
            marks.put(buf.readLong(), (int) buf.readByte());
        }
        return new ChartSync(reset, seed, bank, seen, marks);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(reset);
        buf.writeLong(seed);
        buf.writeBoolean(bank != null);
        if (bank != null) {
            buf.writeInt(bank.x());
            buf.writeInt(bank.z());
        }
        buf.writeVarInt(seen.size());
        seen.forEach((region, words) -> {
            buf.writeLong(region);
            buf.writeLongArray(words);
        });
        buf.writeVarInt(marks.size());
        marks.forEach((landmark, state) -> {
            buf.writeLong(landmark);
            buf.writeByte(state);
        });
    }
}

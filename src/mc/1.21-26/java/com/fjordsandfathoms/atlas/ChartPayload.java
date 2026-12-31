package com.fjordsandfathoms.atlas;

import com.fjordsandfathoms.platform.Mc;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Network packet that carries a {@link ChartSync} to a player. */
public record ChartPayload(ChartSync sync) implements CustomPacketPayload {
    public static final Type<ChartPayload> TYPE = new Type<>(Mc.id("chart"));
    public static final StreamCodec<FriendlyByteBuf, ChartPayload> CODEC = CustomPacketPayload.codec(
            (payload, buf) -> payload.sync.write(buf), buf -> new ChartPayload(ChartSync.read(buf)));

    @Override
    public Type<ChartPayload> type() {
        return TYPE;
    }
}

package com.sporeadds.sporeaddsmod.network;

import com.sporeadds.sporeaddsmod.PlayerData.PlayerDataProvider;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: the eye patterns picked in the eye visualizer, the same ones /eyes sets. */
public class SetEyesPacket {

    private final int base;
    private final int glow;

    public SetEyesPacket(int base, int glow) {
        this.base = base;
        this.glow = glow;
    }

    public static void encode(SetEyesPacket packet, FriendlyByteBuf buffer) {
        buffer.writeByte(packet.base);
        buffer.writeByte(packet.glow);
    }

    public static SetEyesPacket decode(FriendlyByteBuf buffer) {
        return new SetEyesPacket(buffer.readByte(), buffer.readByte());
    }

    public static void handle(SetEyesPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                // Clamped to the four patterns there are, and sent on to everyone who sees the player.
                PlayerDataProvider.get(player).setEyesAndSync(packet.base, packet.glow, player);
            }
        });
        context.setPacketHandled(true);
    }
}

package com.uniye.mysticartifacts.network;

import com.uniye.mysticartifacts.event.FlagSpearEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端空挥（左键空气或方块）请求包：只携带“请求挥舞”意图，
 * 充能、攻击冷却、目标筛选与伤害全部由服务端在 {@link FlagSpearEvents} 中校验与结算。
 */
public class FlagSpearSwingPacket {
    public FlagSpearSwingPacket() {
    }

    public static void encode(FlagSpearSwingPacket message, FriendlyByteBuf buffer) {
    }

    public static FlagSpearSwingPacket decode(FriendlyByteBuf buffer) {
        return new FlagSpearSwingPacket();
    }

    public static void handle(FlagSpearSwingPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                FlagSpearEvents.requestEmptySwing(player);
            }
        });
        context.setPacketHandled(true);
    }
}

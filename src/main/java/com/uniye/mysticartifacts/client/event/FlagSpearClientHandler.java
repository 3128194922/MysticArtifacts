package com.uniye.mysticartifacts.client.event;

import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.FlagSpearItem;
import com.uniye.mysticartifacts.network.FlagSpearSwingPacket;
import com.uniye.mysticartifacts.network.NetworkHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 旗枪充能左键请求：客户端只发送输入意图，不携带任何伤害、范围、充能或目标数据。
 * 准星瞄准实体时由原版攻击事件在服务端触发；对空气（LeftClickEmpty）与方块（LeftClickBlock START）
 * 在这里补发请求，使强化普攻与插地旗枪一样可以原地范围挥舞。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FlagSpearClientHandler {
    private FlagSpearClientHandler() {
    }

    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        sendIfCharged(event.getEntity());
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        // 只在按下瞬间请求一次，持续挖掘的 CLIENT_HOLD 不会重复发包
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }
        sendIfCharged(event.getEntity());
    }

    private static void sendIfCharged(Player entity) {
        if (!(entity instanceof LocalPlayer player)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof FlagSpearItem) || FlagSpearItem.getCharge(stack) <= 0) {
            return;
        }
        // 不在客户端按攻击强度节流：原版对空气空挥会先重置本地攻击强度再触发 LeftClickEmpty，
        // 冷却与充能校验统一由服务端负责。
        NetworkHandler.INSTANCE.sendToServer(new FlagSpearSwingPacket());
    }
}

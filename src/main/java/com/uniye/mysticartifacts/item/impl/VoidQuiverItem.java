package com.uniye.mysticartifacts.item.impl;

import com.uniye.mysticartifacts.init.ModItems;
import com.uniye.mysticartifacts.util.VoidQuiverLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import javax.annotation.Nullable;
import java.util.List;

public class VoidQuiverItem extends Item implements ICurioItem {
    private static final String TOOLTIP_FIELDS = "tooltip.mysticartifacts.void_quiver.fields";
    private static final String TOOLTIP_SPEED = "tooltip.mysticartifacts.void_quiver.speed";

    public VoidQuiverItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canEquipFromUse(SlotContext context, ItemStack stack) {
        return true;
    }

    public static boolean isWearing(LivingEntity livingEntity) {
        return CuriosApi.getCuriosInventory(livingEntity)
                .map(handler -> !handler.findCurios(ModItems.VOID_QUIVER.get()).isEmpty())
                .orElse(false);
    }

    public static double fieldAimYawDegrees(LivingEntity livingEntity, double futureTicks) {
        return VoidQuiverLogic.fieldAimYawDegrees(
                livingEntity.level().getGameTime() + futureTicks,
                livingEntity.getId()
        );
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(TOOLTIP_FIELDS).withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable(
                TOOLTIP_SPEED,
                Math.round(VoidQuiverLogic.ARROW_SPEED_BONUS * 100.0D)
        ).withStyle(ChatFormatting.GRAY));
    }
}

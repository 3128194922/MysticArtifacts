package com.uniye.mysticartifacts.event;

import com.mojang.logging.LogUtils;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.config.LightningBottleConfig;
import com.uniye.mysticartifacts.init.ModDamageTypes;
import com.uniye.mysticartifacts.init.ModSounds;
import com.uniye.mysticartifacts.item.impl.LightningBottleItem;
import com.uniye.mysticartifacts.lightning.LightningBottleLogic;
import com.uniye.mysticartifacts.network.LightningBottlePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class LightningBottleEvents {
    private static final double CHAIN_RANGE = 8.0D;
    private static final double FIELD_RADIUS = 5.0D;
    private static final float BOTTLE_DAMAGE = 2.0F;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Method ACTUALLY_HURT = ObfuscationReflectionHelper.findMethod(
            LivingEntity.class, "m_6475_", DamageSource.class, float.class);

    private LightningBottleEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) return;
        if (event.getSource().is(ModDamageTypes.LIGHTNING_BOTTLE_CHAIN)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        LivingEntity primaryTarget = event.getEntity();
        if (!LightningBottleItem.isWearing(player)) return;

        int maxTargets = LightningBottleLogic.effectiveMaxTargets(
                LightningBottleConfig.MAX_TARGETS.get(),
                player.level().isRaining()
        );
        if (maxTargets <= 0) return;

        DamageSource chainSource = ModDamageTypes.getSource(player.level(), ModDamageTypes.LIGHTNING_BOTTLE_CHAIN, player, player);
        // 被玩家攻击的实体也吃一段与连锁同类型的闪电伤害。
        // 外层 hurt 已把受击帧设为 20，直接 hurt 会被无敌帧吞掉；这里走 actuallyHurt
        // 单独结算闪电段，不改写外层受击帧与 lastHurt，避免影响原攻击的连击节奏。
        applyLightningDamage(primaryTarget, chainSource, BOTTLE_DAMAGE);

        AABB searchArea = primaryTarget.getBoundingBox().inflate(CHAIN_RANGE);
        List<LivingEntity> candidates = player.level().getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                candidate -> candidate.isAlive()
                        && candidate != player
                        && candidate != primaryTarget
                        && !candidate.isSpectator()
                        && (!(candidate instanceof Player targetPlayer) || player.canHarmPlayer(targetPlayer))
        );
        candidates.sort(Comparator.comparingDouble(primaryTarget::distanceToSqr));

        List<Vec3> path = new ArrayList<>();
        path.add(player.getEyePosition());
        path.add(primaryTarget.position().add(0.0D, primaryTarget.getBbHeight() * 0.5D, 0.0D));
        List<LivingEntity> struck = new ArrayList<>();
        for (LivingEntity candidate : candidates) {
            if (struck.size() >= maxTargets) break;
            if (!candidate.hurt(chainSource, BOTTLE_DAMAGE)) continue;
            struck.add(candidate);
            path.add(candidate.position().add(0.0D, candidate.getBbHeight() * 0.5D, 0.0D));
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(
                    null,
                    primaryTarget.getX(),
                    primaryTarget.getY(),
                    primaryTarget.getZ(),
                    ModSounds.LIGHTNING_BOTTLE_ZAP.get(),
                    SoundSource.PLAYERS,
                    0.9F,
                    1.0F
            );
            ItemStack bottle = LightningBottleItem.findEquippedBottle(player).orElse(ItemStack.EMPTY);
            boolean fieldReleased = !bottle.isEmpty() && LightningBottleItem.addThunderPower(
                    bottle,
                    1 + struck.size(),
                    LightningBottleConfig.MAX_THUNDER_POWER.get()
            );
            if (fieldReleased) {
                releaseLightningField(player);
            }
            LightningBottlePacket.send(
                    serverLevel,
                    primaryTarget.position(),
                    path,
                    fieldReleased ? player.position() : null
            );
        }
    }

    private static void applyLightningDamage(LivingEntity target, DamageSource source, float amount) {
        try {
            ACTUALLY_HURT.invoke(target, source, amount);
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Failed to apply Lightning Bottle chain damage directly", exception);
            target.hurt(source, amount);
        }
    }

    private static void releaseLightningField(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                ModSounds.LIGHTNING_BOTTLE_BURST.get(),
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );
        AABB area = player.getBoundingBox().inflate(FIELD_RADIUS);
        List<LivingEntity> targets = level.getEntitiesOfClass(
                LivingEntity.class,
                area,
                target -> target.isAlive()
                        && target != player
                        && !target.isSpectator()
                        && target.distanceToSqr(player) <= FIELD_RADIUS * FIELD_RADIUS
                        && (!(target instanceof Player targetPlayer) || player.canHarmPlayer(targetPlayer))
        );
        DamageSource fieldSource = ModDamageTypes.getSource(level, ModDamageTypes.LIGHTNING_BOTTLE_CHAIN, player, player);
        for (LivingEntity target : targets) {
            target.hurt(fieldSource, BOTTLE_DAMAGE);
        }
    }
}

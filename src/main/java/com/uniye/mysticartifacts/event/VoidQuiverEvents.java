package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.VoidQuiverItem;
import com.uniye.mysticartifacts.util.VoidQuiverLogic;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class VoidQuiverEvents {
    public static final String BOOSTED_TAG = "VoidQuiverBoosted";
    private static final int FIELD_AURA_INTERVAL_TICKS = 3;
    private static final int FIELD_CORE_INTERVAL_TICKS = 6;
    private static final double FIELD_AURA_SPREAD = VoidQuiverLogic.FIELD_RADIUS * 0.55D;

    private VoidQuiverEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (!VoidQuiverItem.isWearing(player)) return;

        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        VoidQuiverLogic.FieldPoint[] centers = VoidQuiverLogic.fieldCenters(
                player.getX(),
                player.getY(),
                player.getZ(),
                gameTime,
                player.getId()
        );

        spawnFieldVisuals(level, centers, gameTime);
        boostWearerArrows(level, player, centers);
    }

    private static void boostWearerArrows(ServerLevel level, ServerPlayer player,
                                          VoidQuiverLogic.FieldPoint[] centers) {
        AABB searchArea = player.getBoundingBox().inflate(VoidQuiverLogic.ARROW_SEARCH_RANGE);
        List<AbstractArrow> arrows = level.getEntitiesOfClass(
                AbstractArrow.class,
                searchArea,
                arrow -> arrow.getOwner() == player
                        && !arrow.getPersistentData().getBoolean(BOOSTED_TAG)
        );

        for (AbstractArrow arrow : arrows) {
            Vec3 velocity = arrow.getDeltaMovement();
            if (velocity.lengthSqr() <= 1.0E-8D) continue;
            if (!crossesAnyField(arrow, centers)) continue;

            arrow.setDeltaMovement(velocity.scale(VoidQuiverLogic.ARROW_SPEED_MULTIPLIER));
            arrow.hasImpulse = true;
            arrow.getPersistentData().putBoolean(BOOSTED_TAG, true);
            level.sendParticles(
                    ParticleTypes.REVERSE_PORTAL,
                    arrow.getX(),
                    arrow.getY(),
                    arrow.getZ(),
                    8,
                    0.15D,
                    0.15D,
                    0.15D,
                    0.02D
            );
        }
    }

    private static boolean crossesAnyField(AbstractArrow arrow,
                                           VoidQuiverLogic.FieldPoint[] centers) {
        double startX = arrow.xo;
        double startY = arrow.yo;
        double startZ = arrow.zo;
        double endX = arrow.getX();
        double endY = arrow.getY();
        double endZ = arrow.getZ();

        for (VoidQuiverLogic.FieldPoint center : centers) {
            if (VoidQuiverLogic.segmentIntersectsField(
                    startX,
                    startY,
                    startZ,
                    endX,
                    endY,
                    endZ,
                    center
            )) {
                return true;
            }
        }
        return false;
    }

    private static void spawnFieldVisuals(ServerLevel level,
                                          VoidQuiverLogic.FieldPoint[] centers,
                                          long gameTime) {
        boolean spawnAura = gameTime % FIELD_AURA_INTERVAL_TICKS == 0L;
        boolean spawnCore = gameTime % FIELD_CORE_INTERVAL_TICKS == 0L;
        if (!spawnAura && !spawnCore) return;

        for (VoidQuiverLogic.FieldPoint center : centers) {
            if (spawnAura) {
                level.sendParticles(
                        ParticleTypes.REVERSE_PORTAL,
                        center.x(),
                        center.y(),
                        center.z(),
                        2,
                        FIELD_AURA_SPREAD,
                        FIELD_AURA_SPREAD,
                        FIELD_AURA_SPREAD,
                        0.01D
                );
            }
            if (spawnCore) {
                level.sendParticles(
                        ParticleTypes.PORTAL,
                        center.x(),
                        center.y(),
                        center.z(),
                        1,
                        0.12D,
                        0.12D,
                        0.12D,
                        0.0D
                );
            }
        }
    }
}

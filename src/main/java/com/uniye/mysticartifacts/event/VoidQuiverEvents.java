package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.VoidQuiverItem;
import com.uniye.mysticartifacts.util.VoidQuiverLogic;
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

    private VoidQuiverEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (!VoidQuiverItem.isWearing(player)) return;

        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        VoidQuiverLogic.FieldRect[] fields = VoidQuiverLogic.fieldRects(
                player.getX(),
                player.getY(),
                player.getZ(),
                gameTime,
                player.getId()
        );

        boostWearerArrows(level, player, fields);
    }

    private static void boostWearerArrows(ServerLevel level, ServerPlayer player,
                                          VoidQuiverLogic.FieldRect[] fields) {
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
            if (!crossesAnyField(arrow, fields)) continue;

            arrow.setDeltaMovement(velocity.scale(VoidQuiverLogic.ARROW_SPEED_MULTIPLIER));
            arrow.hasImpulse = true;
            arrow.getPersistentData().putBoolean(BOOSTED_TAG, true);
        }
    }

    private static boolean crossesAnyField(AbstractArrow arrow,
                                           VoidQuiverLogic.FieldRect[] fields) {
        double startX = arrow.xo;
        double startY = arrow.yo;
        double startZ = arrow.zo;
        double endX = arrow.getX();
        double endY = arrow.getY();
        double endZ = arrow.getZ();

        for (VoidQuiverLogic.FieldRect field : fields) {
            if (VoidQuiverLogic.segmentIntersectsField(
                    startX,
                    startY,
                    startZ,
                    endX,
                    endY,
                    endZ,
                    field
            )) {
                return true;
            }
        }
        return false;
    }
}

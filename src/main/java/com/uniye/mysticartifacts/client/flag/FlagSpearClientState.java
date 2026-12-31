package com.uniye.mysticartifacts.client.flag;

import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 客户端旗枪挥舞事件队列（有界、随世界生命周期清理）。
 * 服务器只发时间轴事件；本类保存最近事件供手部动画、实体挥舞和世界特效共同读取同一时间轴。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FlagSpearClientState {
    public static final int MAX_SWINGS = FlagSpearTrailProfile.MAX_SWINGS;
    private static final List<SwingFx> SWINGS = new ArrayList<>();

    private FlagSpearClientState() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            SWINGS.clear();
            return;
        }
        trim(minecraft.level.getGameTime());
    }

    /** 世界切换/断开连接时的额外清理入口。 */
    public static void clear() {
        SWINGS.clear();
    }

    public static void acceptSwing(int sourceEntityId, byte sourceType, int stageId, byte flags,
                                   double x, double y, double z, float yaw, float pitch,
                                   float range, int duration, long startGameTime, long seed) {
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(range)) return;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;

        // 同一来源只保留最新事件：极短间隔连续攻击时重定向而非无限堆积
        SWINGS.removeIf(existing -> existing.sourceEntityId() == sourceEntityId
                && existing.sourceType() == sourceType);
        if (SWINGS.size() >= MAX_SWINGS) {
            SWINGS.remove(0);
        }
        // 玩家挥舞以收到事件为起点，避免短起势被网络延迟吞掉。插地旗枪仍对齐实体时钟。
        long start = sourceType == FlagSpearTrailPacketTypes.SOURCE_PLAYER
                ? minecraft.level.getGameTime() : startGameTime;
        SWINGS.add(new SwingFx(sourceEntityId, sourceType, stageId, flags,
                new Vec3(x, y, z), yaw, pitch, range, duration, start, seed));
    }

    public static List<SwingFx> snapshot(ClientLevel level) {
        trim(level.getGameTime());
        return SWINGS;
    }

    /** 本地玩家当前第一人称挥舞事件（用于手部与握持模型动画）。 */
    public static SwingFx activePlayerSwing(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return null;
        return playerSwing(minecraft.player.getId(), minecraft.level.getGameTime(), partialTick);
    }

    /** 每个来源仅保留一段，第三人称按正在渲染的玩家查询。 */
    public static SwingFx playerSwing(int playerId, long gameTime, float partialTick) {
        for (SwingFx fx : SWINGS) {
            if (fx.sourceEntityId() != playerId || fx.sourceType() != FlagSpearTrailPacketTypes.SOURCE_PLAYER) continue;
            if (fx.stageId() <= 0) continue;
            float age = fx.ageTicks(gameTime, partialTick);
            if (age >= 0.0F && age < fx.duration()) return fx;
        }
        return null;
    }

    private static void trim(long currentTick) {
        Iterator<SwingFx> iterator = SWINGS.iterator();
        while (iterator.hasNext()) {
            SwingFx fx = iterator.next();
            if (currentTick - fx.startGameTime() > fx.duration() + FlagSpearTrailProfile.FX_LIFETIME_MARGIN + 2) {
                iterator.remove();
            }
        }
    }

    /** 避免客户端状态类直接依赖网络包常量（保持职责清晰）。 */
    private static final class FlagSpearTrailPacketTypes {
        private static final byte SOURCE_PLAYER = 1;
    }

    public record SwingFx(int sourceEntityId, byte sourceType, int stageId, byte flags,
                          Vec3 origin, float yaw, float pitch, float range,
                          int duration, long startGameTime, long seed) {
        public Stage stage() {
            return FlagSpearSwingTimeline.stageById(stageId);
        }

        public boolean charged() {
            return (flags & 1) != 0;
        }

        public boolean hitConfirmed() {
            return (flags & 2) != 0;
        }

        public boolean quiet() {
            return (flags & 4) != 0;
        }

        public boolean planted() {
            return sourceType == 0;
        }

        public float ageTicks(long gameTime, float partialTick) {
            return (float) (gameTime - startGameTime) + partialTick;
        }
    }
}

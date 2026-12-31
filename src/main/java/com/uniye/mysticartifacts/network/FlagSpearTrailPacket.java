package com.uniye.mysticartifacts.network;

import com.uniye.mysticartifacts.client.network.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * 旗枪挥舞/插旗/插地爆发动画事件包（保留旧类名以复用既有注册）。
 *
 * <p>只同步动画事件的时间轴参数，不同步旗布顶点、轨迹点或粒子：
 * 客户端使用相同 seed 与时间轴自行生成 Ribbon、符文、碎片与旗布形变。</p>
 *
 * <ul>
 *   <li>sourceEntityId：施法实体 id（玩家或插地旗枪实体）</li>
 *   <li>sourceType：0=插地旗枪，1=玩家充能攻击</li>
 *   <li>stage：1..4 四段动作；0=仅插地冲击（无挥舞）</li>
 *   <li>origin：挥舞中心（世界坐标）</li>
 *   <li>yaw/pitch：基础朝向</li>
 *   <li>startGameTime/duration：时间轴起点与总时长（tick）</li>
 *   <li>range：本次攻击范围（配置读取值）</li>
 *   <li>seed：稳定随机种子</li>
 *   <li>flags：bit0 充能攻击，bit1 命中确认，bit2 静默/空目标（降低特效强度）</li>
 * </ul>
 */
public final class FlagSpearTrailPacket {
    public static final byte SOURCE_PLANTED = 0;
    public static final byte SOURCE_PLAYER = 1;
    public static final byte FLAG_CHARGED = 1;
    public static final byte FLAG_HIT = 2;
    public static final byte FLAG_QUIET = 4;
    /** 插地瞬间冲击特效阶段。 */
    public static final int STAGE_PLANT_IMPACT = 0;

    private final int sourceEntityId;
    private final byte sourceType;
    private final byte stage;
    private final byte flags;
    private final double originX;
    private final double originY;
    private final double originZ;
    private final float yaw;
    private final float pitch;
    private final float range;
    private final int duration;
    private final long startGameTime;
    private final long seed;
    private final boolean valid;

    public FlagSpearTrailPacket(int sourceEntityId, byte sourceType, int stage, byte flags,
                                Vec3 origin, float yaw, float pitch, float range,
                                int duration, long startGameTime, long seed) {
        this.sourceEntityId = sourceEntityId;
        this.sourceType = sourceType;
        this.stage = (byte) stage;
        this.flags = flags;
        this.originX = origin.x;
        this.originY = origin.y;
        this.originZ = origin.z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.range = range;
        this.duration = duration;
        this.startGameTime = startGameTime;
        this.seed = seed;
        this.valid = isFinite(origin) && Float.isFinite(yaw) && Float.isFinite(pitch)
                && Float.isFinite(range) && range > 0.0F && duration > 0
                && stage >= 0 && stage <= 4 && (sourceType == SOURCE_PLANTED || sourceType == SOURCE_PLAYER);
    }

    public static void encode(FlagSpearTrailPacket message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.sourceEntityId);
        buffer.writeByte(message.sourceType);
        buffer.writeByte(message.stage);
        buffer.writeByte(message.flags);
        buffer.writeDouble(message.originX);
        buffer.writeDouble(message.originY);
        buffer.writeDouble(message.originZ);
        buffer.writeFloat(message.yaw);
        buffer.writeFloat(message.pitch);
        buffer.writeFloat(message.range);
        buffer.writeVarInt(message.duration);
        buffer.writeLong(message.startGameTime);
        buffer.writeLong(message.seed);
    }

    public static FlagSpearTrailPacket decode(FriendlyByteBuf buffer) {
        return new FlagSpearTrailPacket(
                buffer.readVarInt(),
                buffer.readByte(),
                buffer.readByte(),
                buffer.readByte(),
                new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readVarInt(),
                buffer.readLong(),
                buffer.readLong()
        );
    }

    public static void handle(FlagSpearTrailPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        if (!message.valid) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientPacketHandler.handleFlagSpearSwing(
                        message.sourceEntityId,
                        message.sourceType,
                        message.stage,
                        message.flags,
                        message.originX,
                        message.originY,
                        message.originZ,
                        message.yaw,
                        message.pitch,
                        message.range,
                        message.duration,
                        message.startGameTime,
                        message.seed)
        ));
        context.setPacketHandled(true);
    }

    public static void send(ServerLevel level, int sourceEntityId, byte sourceType, int stage, byte flags,
                            Vec3 origin, float yaw, float pitch, float range,
                            int duration, long startGameTime, long seed) {
        NetworkHandler.INSTANCE.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        origin.x, origin.y, origin.z, 96.0D, level.dimension())),
                new FlagSpearTrailPacket(sourceEntityId, sourceType, stage, flags, origin, yaw, pitch,
                        range, duration, startGameTime, seed)
        );
    }

    public int sourceEntityId() {
        return sourceEntityId;
    }

    public byte sourceType() {
        return sourceType;
    }

    public byte stage() {
        return stage;
    }

    public byte flags() {
        return flags;
    }

    public Vec3 origin() {
        return new Vec3(originX, originY, originZ);
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public float range() {
        return range;
    }

    public int duration() {
        return duration;
    }

    public long startGameTime() {
        return startGameTime;
    }

    public long seed() {
        return seed;
    }

    public boolean valid() {
        return valid;
    }

    private static boolean isFinite(Vec3 value) {
        return value != null
                && Double.isFinite(value.x)
                && Double.isFinite(value.y)
                && Double.isFinite(value.z);
    }
}

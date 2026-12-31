package com.uniye.mysticartifacts.entity;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline;
import com.uniye.mysticartifacts.init.ModDamageTypes;
import com.uniye.mysticartifacts.init.ModEntities;
import com.uniye.mysticartifacts.init.ModSounds;
import com.uniye.mysticartifacts.item.impl.FlagSpearItem;
import com.uniye.mysticartifacts.network.FlagSpearTrailPacket;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 右键掷出的旗枪幻影：飞行途中穿透敌人并造成投掷伤害，命中方块后按命中面姿态插在落点，
 * 插住期间按配置周期执行四段军旗挥舞并对周围敌人造成范围伤害（AABB.inflate 判定）。
 *
 * <p>插地姿态所需的命中面法线、命中点相对偏移、旗面朝向、攻击阶段与起始游戏刻均通过
 * {@link SynchedEntityData} 同步并写入 NBT，保证多人、追踪范围重进、存档与区块重载后恢复一致；
 * 攻击挥舞动画与伤害判定解耦：即使没有目标也会推进阶段并广播动画事件（静默降低强度）。</p>
 */
public class FlagSpearEntity extends AbstractArrow implements ItemSupplier {
    private static final EntityDataAccessor<Vector3f> DATA_PLANT_NORMAL =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> DATA_PLANT_OFFSET =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> DATA_PLANT_YAW =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_PLANTED =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PLANT_TICK =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ATTACK_STAGE =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ATTACK_START =
            SynchedEntityData.defineId(FlagSpearEntity.class, EntityDataSerializers.INT);

    /** 插旗瞬间冲击特效时长（tick）。 */
    public static final int PLANT_IMPACT_TICKS = 10;

    /** 无充能外观的旗枪副本，仅用于实体渲染与回收判定 */
    private ItemStack spearStack = FlagSpearItem.createThrownDisplayStack();
    private float strikeDamage = 6.0F;
    private int burstTimer = 0;
    private int groundTime = 0;
    private int attackCount = 0;
    private Vec3 plantNormal = new Vec3(0.0D, 1.0D, 0.0D);
    private Vec3 plantOffset = Vec3.ZERO;
    private float plantYaw = 0.0F;
    private final Set<Integer> piercedIds = new HashSet<>();

    public FlagSpearEntity(EntityType<? extends AbstractArrow> type, Level level) {
        super(type, level);
        this.setSilent(true);
        this.pickup = AbstractArrow.Pickup.ALLOWED;
    }

    public FlagSpearEntity(Level level, LivingEntity shooter, ItemStack stack, float strikeDamage) {
        super(ModEntities.FLAG_SPEAR.get(), shooter, level);
        this.setSilent(true);
        this.pickup = AbstractArrow.Pickup.ALLOWED;
        // 只借外观，不带主手旗枪的充能等数据，避免投掷物显示成满充能状态
        this.spearStack = FlagSpearItem.createThrownDisplayStack();
        this.strikeDamage = strikeDamage;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PLANT_NORMAL, new Vector3f(0.0F, 1.0F, 0.0F));
        this.entityData.define(DATA_PLANT_OFFSET, new Vector3f(0.0F, 0.0F, 0.0F));
        this.entityData.define(DATA_PLANT_YAW, 0.0F);
        this.entityData.define(DATA_PLANTED, 0);
        this.entityData.define(DATA_PLANT_TICK, 0);
        this.entityData.define(DATA_ATTACK_STAGE, 0);
        this.entityData.define(DATA_ATTACK_START, 0);
    }

    /** 是否处于插地/无物理固定状态：同步标志保证客户端无需依赖未同步的 AbstractArrow.inGround。 */
    public boolean isPlanted() {
        return this.entityData.get(DATA_PLANTED) != 0 || this.isNoPhysics();
    }

    // ---------------- 插地姿态（客户端读取同步数据） ----------------

    public Vector3f getPlantNormal() {
        return this.entityData.get(DATA_PLANT_NORMAL);
    }

    public Vector3f getPlantOffset() {
        return this.entityData.get(DATA_PLANT_OFFSET);
    }

    public float getPlantYaw() {
        return this.entityData.get(DATA_PLANT_YAW);
    }

    public int getPlantTick() {
        return this.entityData.get(DATA_PLANT_TICK);
    }

    public int getAttackStage() {
        return this.entityData.get(DATA_ATTACK_STAGE);
    }

    public int getAttackStart() {
        return this.entityData.get(DATA_ATTACK_START);
    }

    /** 当前插地姿态（无需额外同步即可在客户端重建）。 */
    public FlagSpearPlantMath.PlantPose getPlantPose() {
        Vector3f n = getPlantNormal();
        return FlagSpearPlantMath.compute(n.x(), n.y(), n.z(), getPlantYaw());
    }

    /** 世界坐标下的插地点（实体位置 + 命中点相对偏移）。 */
    public Vec3 getPlantHitPos() {
        Vector3f offset = getPlantOffset();
        return this.position().add(offset.x(), offset.y(), offset.z());
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) return;
        if (!this.inGround) return;

        this.groundTime++;
        if (++this.burstTimer >= Config.FlagSpearBurstInterval) {
            this.burstTimer = 0;
            burst();
        }

        if (this.groundTime >= Config.FlagSpearGroundDuration) {
            // 幻影到期直接消失，不掉落旗枪物品（本体一直在玩家手里）
            this.discard();
        }
    }

    @Override
    public void playerTouch(Player player) {
        if (this.level().isClientSide) return;
        // 发射者由 Projectile 保存并随实体持久化；无主人时也不允许他人回收。
        if (this.getOwner() != player) return;
        // 仅插住（或无物理）状态可回收，与原版箭一致
        if (!this.inGround && !this.isNoPhysics()) return;

        ItemStack pickup = this.getPickupItem();
        if (FlagSpearItem.isThrownMarker(pickup)) {
            // 幻影回收：给物品栏里的旗枪充能 +1（上限 MAX_CHARGE），并奖励 4s 迅捷
            if (FlagSpearItem.chargePlayerSpear(player)) {
                player.take(this, 1);
                player.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SPEED,
                        FlagSpearItem.PICKUP_SPEED_DURATION_TICKS,
                        0
                ));
            }
            // 物品栏里没有旗枪（或已满充能）时充能丢失，实体直接消失
            this.discard();
            return;
        }

        // 兜底分支：非幻影的旗枪物品（旧存档实体）仍按原逻辑入包
        if (!player.getInventory().add(pickup)) {
            this.spawnAtLocation(pickup);
            return;
        }
        player.take(this, 0);
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED,
                FlagSpearItem.PICKUP_SPEED_DURATION_TICKS,
                0
        ));
        this.discard();
    }

    /**
     * 一次插地范围爆发：推进一次视觉阶段（与是否命中无关），
     * 目标是 AABB.inflate(range) 内的合法活体（不再做球形距离过滤）。
     */
    private void burst() {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        double range = Config.FlagSpearBurstRange;
        Entity owner = this.getOwner();
        int stageId = (attackCount % FlagSpearSwingTimeline.MAX_STAGES) + 1;
        attackCount++;
        this.entityData.set(DATA_ATTACK_STAGE, stageId);
        this.entityData.set(DATA_ATTACK_START, (int) serverLevel.getGameTime());

        AABB area = this.getBoundingBox().inflate(range);
        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                area,
                candidate -> isValidBurstTarget(owner, candidate)
        );

        boolean anyHit = false;
        if (!candidates.isEmpty()) {
            DamageSource source = ModDamageTypes.getSource(this.level(), ModDamageTypes.SPEAR, this, owner);
            for (LivingEntity candidate : candidates) {
                candidate.invulnerableTime = 0;
                if (!candidate.hurt(source, this.strikeDamage)) continue;
                anyHit = true;
            }
        }

        broadcastSwing(serverLevel, stageId, anyHit);

        if (anyHit) {
            serverLevel.playSound(
                    null,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    ModSounds.FLAG_SPEAR_BURST.get(),
                    SoundSource.PLAYERS,
                    0.9F,
                    1.0F
            );
        } else {
            // 空目标：保留周期挥舞的视觉存在感，但显著降低音效强度避免持续噪声
            serverLevel.playSound(
                    null,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    ModSounds.FLAG_SPEAR_BURST.get(),
                    SoundSource.PLAYERS,
                    0.28F,
                    0.85F
            );
        }
    }

    private void broadcastSwing(ServerLevel serverLevel, int stageId, boolean anyHit) {
        FlagSpearSwingTimeline.Stage stage = FlagSpearSwingTimeline.stageById(stageId);
        if (stage == null) return;
        FlagSpearPlantMath.PlantPose pose = getPlantPose();
        Vec3 hit = getPlantHitPos();
        double[] origin = FlagSpearPlantMath.fxOrigin(hit.x, hit.y, hit.z, pose, 1.55D);
        byte flags = (byte) ((anyHit ? FlagSpearTrailPacket.FLAG_HIT : 0)
                | (anyHit ? 0 : FlagSpearTrailPacket.FLAG_QUIET));
        long seed = this.getId() * 0x9E3779B97F4A7C15L ^ (attackCount * 0xBF58476D1CE4E5B9L);
        FlagSpearTrailPacket.send(
                serverLevel,
                this.getId(),
                FlagSpearTrailPacket.SOURCE_PLANTED,
                stageId,
                flags,
                new Vec3(origin[0], origin[1], origin[2]),
                pose.baseYaw(),
                0.0F,
                (float) Config.FlagSpearBurstRange,
                stage.totalTicks(),
                serverLevel.getGameTime(),
                seed
        );
    }

    /** 插地瞬间冲击特效（金色闪光/地面尘光），由客户端按 seed 与时间轴生成。 */
    private void broadcastPlantImpact(ServerLevel serverLevel, Direction direction, Vec3 hit) {
        FlagSpearPlantMath.PlantPose pose = getPlantPose();
        byte flags = FlagSpearTrailPacket.FLAG_HIT;
        FlagSpearTrailPacket.send(
                serverLevel,
                this.getId(),
                FlagSpearTrailPacket.SOURCE_PLANTED,
                FlagSpearTrailPacket.STAGE_PLANT_IMPACT,
                flags,
                new Vec3(hit.x, hit.y, hit.z),
                pose.baseYaw(),
                0.0F,
                (float) Math.max(1.5D, Config.FlagSpearBurstRange * 0.45D),
                PLANT_IMPACT_TICKS,
                serverLevel.getGameTime(),
                this.getId() * 0x94D049BB133111EBL ^ serverLevel.getRandom().nextLong()
        );
    }

    private static boolean isValidBurstTarget(Entity owner, LivingEntity candidate) {
        if (candidate == owner) return false;
        if (!candidate.isAlive() || candidate.isSpectator() || candidate.isInvulnerable()) return false;
        if (candidate instanceof Player targetPlayer) {
            return !(owner instanceof Player shooterPlayer) || shooterPlayer.canHarmPlayer(targetPlayer);
        }
        return true;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        // 排除发射者与已穿透实体，避免 pierce 循环反复命中同一目标导致 tick 停滞
        return super.canHitEntity(entity) && entity != this.getOwner() && !piercedIds.contains(entity.getId());
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        // 不调用 super：命中敌人后继续飞行（穿透），直到撞上方块插住
        Entity entity = result.getEntity();
        piercedIds.add(entity.getId());

        DamageSource source = ModDamageTypes.getSource(this.level(), ModDamageTypes.SPEAR, this, this.getOwner());
        boolean hurt = entity.hurt(source, this.strikeDamage);
        if (entity instanceof LivingEntity living) {
            living.invulnerableTime = 0;
        }

        if (hurt && this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(
                    null,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    SoundEvents.TRIDENT_HIT,
                    SoundSource.PLAYERS,
                    0.8F,
                    1.1F
            );
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        Vec3 hit = result.getLocation();
        Direction direction = result.getDirection();
        this.plantNormal = new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        this.plantOffset = hit.subtract(this.position());
        this.plantYaw = FlagSpearPlantMath.plantYaw(this.plantNormal.x, this.plantNormal.y, this.plantNormal.z, this.getId());
        this.entityData.set(DATA_PLANT_NORMAL, new Vector3f(
                (float) this.plantNormal.x, (float) this.plantNormal.y, (float) this.plantNormal.z));
        this.entityData.set(DATA_PLANT_OFFSET, new Vector3f(
                (float) this.plantOffset.x, (float) this.plantOffset.y, (float) this.plantOffset.z));
        this.entityData.set(DATA_PLANT_YAW, this.plantYaw);
        this.entityData.set(DATA_PLANTED, 1);
        this.entityData.set(DATA_PLANT_TICK, (int) serverLevel.getGameTime());
        this.entityData.set(DATA_ATTACK_STAGE, 0);
        this.burstTimer = 0;
        this.groundTime = 0;
        this.attackCount = 0;

        // 插旗瞬间：小范围尘光与轻微粒子（大量表现由客户端特效层绘制）
        broadcastPlantImpact(serverLevel, direction, hit);
        serverLevel.playSound(
                null,
                this.getX(),
                this.getY(),
                this.getZ(),
                SoundEvents.TRIDENT_HIT_GROUND,
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );
    }

    @Override
    public ItemStack getItem() {
        return this.spearStack.copy();
    }

    @Override
    public ItemStack getPickupItem() {
        // 交给 playerTouch 的「幻影」物品：带标记，回收时只转化为充能，绝不进入背包
        return FlagSpearItem.markThrown(this.spearStack.copy());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Item", this.spearStack.save(new CompoundTag()));
        tag.putFloat("StrikeDamage", this.strikeDamage);
        tag.putInt("BurstTimer", this.burstTimer);
        tag.putInt("GroundTime", this.groundTime);
        tag.putInt("AttackCount", this.attackCount);
        tag.putDouble("PlantNormalX", this.plantNormal.x);
        tag.putDouble("PlantNormalY", this.plantNormal.y);
        tag.putDouble("PlantNormalZ", this.plantNormal.z);
        tag.putDouble("PlantOffsetX", this.plantOffset.x);
        tag.putDouble("PlantOffsetY", this.plantOffset.y);
        tag.putDouble("PlantOffsetZ", this.plantOffset.z);
        tag.putFloat("PlantYaw", this.plantYaw);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // 只保留外观，旧的充能数据不带到投掷物上
        this.spearStack = FlagSpearItem.createThrownDisplayStack();
        this.strikeDamage = tag.getFloat("StrikeDamage");
        this.burstTimer = tag.getInt("BurstTimer");
        this.groundTime = tag.getInt("GroundTime");
        this.attackCount = tag.getInt("AttackCount");
        if (tag.contains("PlantNormalX")) {
            this.plantNormal = new Vec3(tag.getDouble("PlantNormalX"), tag.getDouble("PlantNormalY"), tag.getDouble("PlantNormalZ"));
            this.plantOffset = new Vec3(tag.getDouble("PlantOffsetX"), tag.getDouble("PlantOffsetY"), tag.getDouble("PlantOffsetZ"));
            this.plantYaw = tag.getFloat("PlantYaw");
            this.entityData.set(DATA_PLANT_NORMAL, new Vector3f(
                    (float) this.plantNormal.x, (float) this.plantNormal.y, (float) this.plantNormal.z));
            this.entityData.set(DATA_PLANT_OFFSET, new Vector3f(
                    (float) this.plantOffset.x, (float) this.plantOffset.y, (float) this.plantOffset.z));
            this.entityData.set(DATA_PLANT_YAW, this.plantYaw);
            this.entityData.set(DATA_PLANTED, 1);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}

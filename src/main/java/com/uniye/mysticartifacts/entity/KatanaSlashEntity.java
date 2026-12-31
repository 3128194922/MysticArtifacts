package com.uniye.mysticartifacts.entity;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.init.ModDamageTypes;
import com.uniye.mysticartifacts.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** MysticArtifacts 自己的刀光实体；伤害源始终是持刀玩家。 */
public class KatanaSlashEntity extends Projectile {
    /** 居合冲刺的刀光：随玩家冲刺方向平移，创建时结算一次路径伤害。 */
    public static final int STYLE_DASH = 0;
    /** 鬼刀剑气：向玩家视线方向飞行，射程由配置控制，途中持续判定实体伤害。 */
    public static final int STYLE_GHOST = 1;

    private static final EntityDataAccessor<Integer> STYLE =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ROTATION_OFFSET =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ROTATION_ROLL =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BASE_SIZE =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WAVE_DIR_X =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WAVE_DIR_Y =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WAVE_DIR_Z =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FADE_AGE =
            SynchedEntityData.defineId(KatanaSlashEntity.class, EntityDataSerializers.INT);
    private static final int MAX_LIFETIME = 80;
    private static final int GHOST_FADE_TICKS = 6;
    private static final double GHOST_SPEED = 2.5D;
    private static final float GHOST_ROLL_RANGE_DEGREES = 35.0F;
    private static final float GHOST_FIXED_BASE_SIZE = 1.0F;
    private static final float VISUAL_ROLL_RANGE_DEGREES = 45.0F;
    private static final float VISUAL_OFFSET_RANGE_DEGREES = 20.0F;
    private static final float VISUAL_SIZE_MIN = 0.92F;
    private static final float VISUAL_SIZE_MAX = 1.08F;
    /** 发射点位于视线上（与眼睛共线），保证第一人称沿飞行轴观察时月牙平面包含镜头。 */
    private static final double GHOST_SPAWN_DISTANCE = 1.0D;
    private static final double GHOST_SPAWN_CLEARANCE_STEP = 0.1D;

    private ItemStack attackStack = ItemStack.EMPTY;
    private final Set<UUID> hitTargets = new HashSet<>();
    private final List<KatanaGhostWaveGeometry.Bounds> scratchBlockBoxes = new ArrayList<>();
    private final BlockPos.MutableBlockPos scratchBlockPos = new BlockPos.MutableBlockPos();
    private double distanceTravelled;

    public KatanaSlashEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.noCulling = true;
        this.setNoGravity(true);
    }

    public static KatanaSlashEntity createDash(Level level, Player player, ItemStack stack,
                                               Vec3 dashVector, boolean damageTargets) {
        RandomSource random = level.random;
        KatanaSlashEntity slash = new KatanaSlashEntity(ModEntities.KATANA_SLASH.get(), level);
        slash.setOwner(player);
        slash.setStyle(STYLE_DASH);
        slash.attackStack = stack.copy();
        slash.setRotationRoll(randomSymmetric(random, VISUAL_ROLL_RANGE_DEGREES));
        slash.setRotationOffset(randomSymmetric(random, VISUAL_OFFSET_RANGE_DEGREES));
        slash.setBaseSize(randomBetween(random, VISUAL_SIZE_MIN, VISUAL_SIZE_MAX));
        slash.setPos(player.getX(), player.getEyeY(), player.getZ());
        slash.setYRot(player.getYRot());
        slash.setXRot(player.getXRot());
        slash.setDeltaMovement(dashVector);
        slash.setWaveDirection(dashVector.x, dashVector.y, dashVector.z);
        level.addFreshEntity(slash);
        if (damageTargets) {
            slash.damageDashTargets(player, dashVector);
        }
        return slash;
    }

    /**
     * 鬼刀剑气：沿玩家准星方向飞行，滚转角在发射时随机一次（±35°）并同步。
     * 出生点沿视线射线搜索不嵌入方块的最大距离，兼顾地面/侧墙且不穿墙。
     */
    public static KatanaSlashEntity createGhostSlash(Level level, Player player, ItemStack stack) {
        RandomSource random = level.random;
        KatanaSlashEntity slash = new KatanaSlashEntity(ModEntities.KATANA_SLASH.get(), level);
        slash.setOwner(player);
        slash.setStyle(STYLE_GHOST);
        slash.attackStack = stack.copy();
        slash.setRotationRoll(randomSymmetric(random, GHOST_ROLL_RANGE_DEGREES));
        slash.setRotationOffset(0.0F);
        slash.setBaseSize(GHOST_FIXED_BASE_SIZE);

        Vec3 look = normalizeLook(player.getLookAngle());
        Vec3 eye = player.getEyePosition();
        Vec3 desired = eye.add(look.scale(GHOST_SPAWN_DISTANCE));
        Vec3 spawn = resolveGhostSpawn(level, player, slash, look, desired);

        slash.setPos(spawn.x, spawn.y, spawn.z);
        slash.setWaveDirection(look.x, look.y, look.z);
        slash.setDeltaMovement(look.scale(GHOST_SPEED));
        slash.setYRot(player.getYRot());
        slash.setXRot(player.getXRot());
        level.addFreshEntity(slash);
        return slash;
    }

    private static Vec3 normalizeLook(Vec3 look) {
        double length = look.length();
        if (!(length > 1.0E-6D)) {
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        if (Math.abs(length - 1.0D) <= 1.0E-6D) {
            return look;
        }
        return look.scale(1.0D / length);
    }

    /**
     * 沿视线射线搜索不嵌入方块的出生点；射线与视线共线，月牙平面始终包含镜头。
     * 找不到空闲位置时退回中心射线阻挡点，首 tick 以 t=0 命中进入仅视觉淡出（可见、不穿墙）。
     */
    private static Vec3 resolveGhostSpawn(Level level, Player player, KatanaSlashEntity slash,
                                          Vec3 look, Vec3 desired) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return desired;
        }
        Vec3 eye = player.getEyePosition();
        KatanaGhostWaveGeometry.Orientation orientation = KatanaGhostWaveGeometry.orientation(
                (float) look.x, (float) look.y, (float) look.z, slash.getRotationRoll());
        KatanaGhostWaveGeometry.Bounds swept = KatanaGhostWaveGeometry.sweptBounds(
                eye.x, eye.y, eye.z, orientation,
                look.x * GHOST_SPAWN_DISTANCE, look.y * GHOST_SPAWN_DISTANCE,
                look.z * GHOST_SPAWN_DISTANCE);
        slash.collectBlockBoxes(serverLevel, swept);
        double clearDistance = KatanaGhostWaveGeometry.findClearSpawnDistance(
                eye.x, eye.y, eye.z, orientation, look.x, look.y, look.z,
                GHOST_SPAWN_DISTANCE, 0.0D, GHOST_SPAWN_CLEARANCE_STEP, slash.scratchBlockBoxes);
        if (Double.isFinite(clearDistance)) {
            return eye.add(look.scale(clearDistance));
        }
        return clipGhostSpawn(serverLevel, player, eye, desired);
    }

    private static Vec3 clipGhostSpawn(Level level, Player player, Vec3 eye, Vec3 desired) {
        Vec3 delta = desired.subtract(eye);
        double distance = delta.length();
        if (distance < 1.0E-4D) {
            return desired;
        }
        BlockHitResult hit = level.clip(new ClipContext(eye, desired,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) {
            return desired;
        }
        Vec3 direction = delta.scale(1.0D / distance);
        double safeDistance = Math.max(0.0D, hit.getLocation().distanceTo(eye) - 0.05D);
        return eye.add(direction.scale(safeDistance));
    }

    public void setStyle(int style) {
        this.entityData.set(STYLE, style);
    }

    public int getStyle() {
        return this.entityData.get(STYLE);
    }

    public void setRotationRoll(float roll) {
        this.entityData.set(ROTATION_ROLL, roll);
    }

    public void setRotationOffset(float offset) {
        this.entityData.set(ROTATION_OFFSET, offset);
    }

    public float getRotationOffset() {
        return this.entityData.get(ROTATION_OFFSET);
    }

    public float getRotationRoll() {
        return this.entityData.get(ROTATION_ROLL);
    }

    public void setBaseSize(float size) {
        this.entityData.set(BASE_SIZE, size);
    }

    public float getBaseSize() {
        return this.entityData.get(BASE_SIZE);
    }

    public void setFadeAge(int age) {
        this.entityData.set(FADE_AGE, age);
    }

    public int getFadeAge() {
        return this.entityData.get(FADE_AGE);
    }

    public boolean isFading() {
        return getFadeAge() >= 0;
    }

    /** 渲染透明度：活动期 1.0，撞墙/到达射程后的仅视觉淡出阶段线性衰减到 0。 */
    public float getFadeAlpha(float partialTicks) {
        int age = getFadeAge();
        if (age < 0) {
            return 1.0F;
        }
        float remaining = (GHOST_FADE_TICKS - (age + partialTicks)) / (float) GHOST_FADE_TICKS;
        return Math.max(0.0F, Math.min(1.0F, remaining));
    }

    /** 同步的飞行单位方向向量（客户端渲染与服务端碰撞共用）。 */
    public Vec3 getWaveDirection() {
        float x = this.entityData.get(WAVE_DIR_X);
        float y = this.entityData.get(WAVE_DIR_Y);
        float z = this.entityData.get(WAVE_DIR_Z);
        double length = Math.sqrt((double) x * x + (double) y * y + (double) z * z);
        if (!(length > 1.0E-6D) || Double.isNaN(length) || Double.isInfinite(length)) {
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        return new Vec3(x / length, y / length, z / length);
    }

    public void setWaveDirection(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (!(length > 1.0E-6D) || Double.isNaN(length) || Double.isInfinite(length)) {
            x = 0.0D;
            y = 0.0D;
            z = 1.0D;
            length = 1.0D;
        }
        this.entityData.set(WAVE_DIR_X, (float) (x / length));
        this.entityData.set(WAVE_DIR_Y, (float) (y / length));
        this.entityData.set(WAVE_DIR_Z, (float) (z / length));
    }

    /** 同步方向向量分量（供脚本/调试读取，避免直接访问 Vec3 字段）。 */
    public double getWaveDirectionX() {
        return getWaveDirection().x;
    }

    public double getWaveDirectionY() {
        return getWaveDirection().y;
    }

    public double getWaveDirectionZ() {
        return getWaveDirection().z;
    }

    /** 当前朝向与滚转对应的正交基；渲染器与服务端碰撞使用同一方法。 */
    public KatanaGhostWaveGeometry.Orientation getWaveOrientation() {
        Vec3 direction = getWaveDirection();
        return KatanaGhostWaveGeometry.orientation(
                (float) direction.x, (float) direction.y, (float) direction.z,
                getRotationRoll() + getRotationOffset());
    }

    private static float randomSymmetric(RandomSource random, float range) {
        return (random.nextFloat() * 2.0F - 1.0F) * range;
    }

    private static float randomBetween(RandomSource random, float minimum, float maximum) {
        return minimum + random.nextFloat() * (maximum - minimum);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(STYLE, STYLE_DASH);
        this.entityData.define(ROTATION_OFFSET, 0.0F);
        this.entityData.define(ROTATION_ROLL, 0.0F);
        this.entityData.define(BASE_SIZE, 1.0F);
        this.entityData.define(WAVE_DIR_X, 0.0F);
        this.entityData.define(WAVE_DIR_Y, 0.0F);
        this.entityData.define(WAVE_DIR_Z, 1.0F);
        this.entityData.define(FADE_AGE, -1);
    }

    @Override
    protected AABB makeBoundingBox() {
        if (this.entityData != null && getStyle() == STYLE_GHOST) {
            KatanaGhostWaveGeometry.Orientation orientation = getWaveOrientation();
            KatanaGhostWaveGeometry.Bounds bounds = KatanaGhostWaveGeometry.bounds(
                    this.getX(), this.getY(), this.getZ(), orientation);
            return new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX(), bounds.maxY(), bounds.maxZ());
        }
        return super.makeBoundingBox();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (STYLE.equals(accessor) || ROTATION_ROLL.equals(accessor)
                || WAVE_DIR_X.equals(accessor) || WAVE_DIR_Y.equals(accessor)
                || WAVE_DIR_Z.equals(accessor)) {
            if (this.level() != null) {
                this.reapplyPosition();
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > MAX_LIFETIME) {
            this.discard();
            return;
        }

        if (getStyle() == STYLE_DASH) {
            Vec3 motion = this.getDeltaMovement();
            this.setPos(this.getX() + motion.x, this.getY() + motion.y,
                    this.getZ() + motion.z);
            return;
        }

        boolean serverSide = !this.level().isClientSide;
        if (serverSide) {
            Entity owner = this.getOwner();
            if (!(owner instanceof Player player) || !player.isAlive()) {
                this.discard();
                return;
            }
        }
        if (isFading()) {
            if (serverSide) {
                int nextFade = getFadeAge() + 1;
                if (nextFade >= GHOST_FADE_TICKS) {
                    this.discard();
                    return;
                }
                setFadeAge(nextFade);
            }
            return;
        }

        Vec3 motion = getWaveDirection().scale(GHOST_SPEED);
        if (!serverSide) {
            // 客户端仅做视觉外推；生命周期完全由服务端同步决定，避免客户端提前 discard。
            this.setDeltaMovement(motion);
            this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
            return;
        }
        double range = ghostRange();
        double remaining = range - this.distanceTravelled;
        if (remaining <= 0.0D) {
            enterGhostFade();
            return;
        }
        double stepLength = motion.length();
        boolean rangeCapped = stepLength >= remaining;
        if (rangeCapped) {
            motion = motion.scale(remaining / stepLength);
        }
        this.setDeltaMovement(motion);
        Vec3 origin = this.position();
        KatanaGhostWaveGeometry.Orientation orientation = getWaveOrientation();

        float blockHitT = Float.POSITIVE_INFINITY;
        if (this.getOwner() instanceof Player player && this.level() instanceof ServerLevel serverLevel) {
            blockHitT = findEarliestBlockHit(serverLevel, origin, orientation, motion);
            damageGhostTargets(player, origin, orientation, motion, blockHitT);
        }

        if (blockHitT <= 1.0F) {
            if (blockHitT > 0.0F && Float.isFinite(blockHitT)) {
                this.setPos(origin.x + motion.x * blockHitT,
                        origin.y + motion.y * blockHitT,
                        origin.z + motion.z * blockHitT);
            }
            enterGhostFade();
            return;
        }

        this.setPos(origin.x + motion.x, origin.y + motion.y, origin.z + motion.z);
        this.distanceTravelled += motion.length();
        if (rangeCapped || this.distanceTravelled >= range) {
            enterGhostFade();
        }
    }

    /** 进入仅视觉淡出阶段：停止移动与伤害，淡出结束后由服务端移除。 */
    private void enterGhostFade() {
        this.setFadeAge(0);
    }

    private static double ghostRange() {
        return KatanaGhostWaveGeometry.effectiveGhostRange(Config.KatanaGhostSlashRange);
    }

    private void damageDashTargets(Player player, Vec3 dashVector) {
        if (this.level().isClientSide) {
            return;
        }
        AABB hitBox = player.getBoundingBox().expandTowards(dashVector).inflate(1.0D, 0.8D, 1.0D);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, hitBox,
                target -> target != player && target.isAlive() && !target.isSpectator() && !target.isAlliedTo(player)
                        && !this.hitTargets.contains(target.getUUID()));
        for (LivingEntity target : targets) {
            if (damageTarget(player, target, Config.KatanaDashDamageMultiplier,
                    player.damageSources().playerAttack(player))) {
                this.hitTargets.add(target.getUUID());
            }
        }
    }

    /**
     * 鬼刀剑气实体伤害：宽阶段每 tick 只做一次扫掠 AABB 查询；精确阶段用共享月牙分段棱柱
     * 与目标实际 AABB 做扫掠 SAT，只结算早于方块阻挡时间 tBlock 的命中。
     */
    private void damageGhostTargets(Player player, Vec3 origin,
                                    KatanaGhostWaveGeometry.Orientation orientation,
                                    Vec3 motion, float blockHitT) {
        KatanaGhostWaveGeometry.Bounds swept = KatanaGhostWaveGeometry.sweptBounds(
                origin.x, origin.y, origin.z, orientation, motion.x, motion.y, motion.z);
        AABB broadPhase = new AABB(
                swept.minX() - 0.01D, swept.minY() - 0.01D, swept.minZ() - 0.01D,
                swept.maxX() + 0.01D, swept.maxY() + 0.01D, swept.maxZ() + 0.01D);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, broadPhase,
                target -> target != player && target.isAlive() && !target.isRemoved() && !target.isSpectator()
                        && !target.isAlliedTo(player) && !this.hitTargets.contains(target.getUUID()));
        if (targets.isEmpty()) {
            return;
        }
        DamageSource source = ModDamageTypes.getSource(this.level(),
                ModDamageTypes.KATANA_GHOST_SLASH, this, player);
        for (LivingEntity target : targets) {
            AABB targetBox = target.getBoundingBox();
            KatanaGhostWaveGeometry.Bounds bounds = new KatanaGhostWaveGeometry.Bounds(
                    targetBox.minX, targetBox.minY, targetBox.minZ,
                    targetBox.maxX, targetBox.maxY, targetBox.maxZ);
            float tEntity = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                    origin.x, origin.y, origin.z, orientation, motion.x, motion.y, motion.z, bounds);
            if (!Float.isFinite(tEntity)) {
                continue;
            }
            if (tEntity >= blockHitT) {
                // 同一时刻或方块之后的命中由方块阻挡
                continue;
            }
            if (damageTarget(player, target, 1.0D, source)) {
                this.hitTargets.add(target.getUUID());
            }
        }
    }

    /** 使用方块真实碰撞 VoxelShape 的 AABB 分解，计算整道月牙本 tick 最早撞墙时间。 */
    private float findEarliestBlockHit(ServerLevel serverLevel, Vec3 origin,
                                       KatanaGhostWaveGeometry.Orientation orientation, Vec3 motion) {
        KatanaGhostWaveGeometry.Bounds swept = KatanaGhostWaveGeometry.sweptBounds(
                origin.x, origin.y, origin.z, orientation, motion.x, motion.y, motion.z);
        collectBlockBoxes(serverLevel, swept);
        if (this.scratchBlockBoxes.isEmpty()) {
            return Float.POSITIVE_INFINITY;
        }
        return KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                origin.x, origin.y, origin.z, orientation, motion.x, motion.y, motion.z,
                this.scratchBlockBoxes);
    }

    /** 收集给定世界包围盒内所有方块的碰撞 VoxelShape AABB 到 scratchBlockBoxes。 */
    private void collectBlockBoxes(ServerLevel serverLevel, KatanaGhostWaveGeometry.Bounds area) {
        int minX = Mth.floor(area.minX() - 1.0E-3D);
        int minY = Mth.floor(area.minY() - 1.0E-3D);
        int minZ = Mth.floor(area.minZ() - 1.0E-3D);
        int maxX = Mth.floor(area.maxX() + 1.0E-3D);
        int maxY = Mth.floor(area.maxY() + 1.0E-3D);
        int maxZ = Mth.floor(area.maxZ() + 1.0E-3D);

        this.scratchBlockBoxes.clear();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!serverLevel.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                    // 不为了碰撞检测强制加载未加载区块
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    this.scratchBlockPos.set(x, y, z);
                    BlockState state = serverLevel.getBlockState(this.scratchBlockPos);
                    if (state.isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(serverLevel, this.scratchBlockPos,
                            CollisionContext.empty());
                    if (shape.isEmpty()) {
                        continue;
                    }
                    List<AABB> boxes = shape.toAabbs();
                    for (int index = 0; index < boxes.size(); index++) {
                        AABB box = boxes.get(index);
                        this.scratchBlockBoxes.add(new KatanaGhostWaveGeometry.Bounds(
                                box.minX + x, box.minY + y, box.minZ + z,
                                box.maxX + x, box.maxY + y, box.maxZ + z));
                    }
                }
            }
        }
    }

    private boolean damageTarget(Player player, LivingEntity target, double multiplier, DamageSource source) {
        float damage = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * multiplier
                + EnchantmentHelper.getDamageBonus(this.attackStack, target.getMobType()));
        if (target.hurt(source, damage)) {
            EnchantmentHelper.doPostHurtEffects(target, player);
            return true;
        }
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setStyle(tag.getInt("Style"));
        if (tag.contains("AttackStack")) {
            this.attackStack = ItemStack.of(tag.getCompound("AttackStack"));
        }
        this.distanceTravelled = tag.getDouble("Travelled");
        if (tag.contains("RotationRoll")) {
            setRotationRoll(tag.getFloat("RotationRoll"));
        }
        if (tag.contains("RotationOffset")) {
            setRotationOffset(tag.getFloat("RotationOffset"));
        }
        if (tag.contains("BaseSize")) {
            setBaseSize(tag.getFloat("BaseSize"));
        }
        setFadeAge(tag.contains("FadeAge") ? tag.getInt("FadeAge") : -1);
        if (tag.contains("WaveDirX") && tag.contains("WaveDirY") && tag.contains("WaveDirZ")) {
            setWaveDirection(tag.getFloat("WaveDirX"), tag.getFloat("WaveDirY"), tag.getFloat("WaveDirZ"));
        } else {
            Vec3 motion = this.getDeltaMovement();
            if (motion.lengthSqr() > 1.0E-6D) {
                setWaveDirection(motion.x, motion.y, motion.z);
            }
        }
        this.hitTargets.clear();
        if (tag.contains("HitTargets", Tag.TAG_LIST)) {
            ListTag list = tag.getList("HitTargets", Tag.TAG_STRING);
            for (int index = 0; index < list.size(); index++) {
                try {
                    this.hitTargets.add(UUID.fromString(list.getString(index)));
                } catch (IllegalArgumentException ignored) {
                    // 忽略损坏的 UUID 记录
                }
            }
        }
        if (getStyle() == STYLE_GHOST) {
            if (!isFading()) {
                Vec3 direction = getWaveDirection();
                this.setDeltaMovement(direction.scale(GHOST_SPEED));
            }
            this.reapplyPosition();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Style", getStyle());
        if (!this.attackStack.isEmpty()) {
            tag.put("AttackStack", this.attackStack.save(new CompoundTag()));
        }
        tag.putDouble("Travelled", this.distanceTravelled);
        tag.putFloat("RotationRoll", getRotationRoll());
        tag.putFloat("RotationOffset", getRotationOffset());
        tag.putFloat("BaseSize", getBaseSize());
        tag.putInt("FadeAge", getFadeAge());
        Vec3 direction = getWaveDirection();
        tag.putFloat("WaveDirX", (float) direction.x);
        tag.putFloat("WaveDirY", (float) direction.y);
        tag.putFloat("WaveDirZ", (float) direction.z);
        if (!this.hitTargets.isEmpty()) {
            ListTag list = new ListTag();
            for (UUID uuid : this.hitTargets) {
                list.add(StringTag.valueOf(uuid.toString()));
            }
            tag.put("HitTargets", list);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}

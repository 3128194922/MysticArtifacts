package com.uniye.mysticartifacts.item.impl;

import com.uniye.mysticartifacts.MysticArtifacts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 捕梦网：右键方块将其收入网中，再次右键放置回世界。
 *
 * <p>相比 CreatureFeature 原版实现：
 * <ul>
 *   <li>保留完整 {@link BlockState}（朝向、半砖、箱子类型等）而不只是默认状态；</li>
 *   <li>保留方块实体 NBT（容器物品、刷怪笼数据、告示牌文本等），不再拒绝 {@code Container}；</li>
 *   <li>拒绝基岩/屏障等不可破坏方块、黑名单标签 {@code mysticartifacts:uncatchable}、
 *       以及门/床/高花/活塞头/双箱等拆一半会出问题的多方块结构。</li>
 * </ul>
 */
public class DreamCatcherItem extends Item {
    public static final TagKey<Block> UNCATCHABLE = TagKey.create(
            Registries.BLOCK, new ResourceLocation(MysticArtifacts.MODID, "uncatchable"));

    private static final String TAG_CAPTURED = "CapturedBlock";
    private static final String TAG_STATE = "State";
    private static final String TAG_BLOCK_ENTITY = "BlockEntity";

    public DreamCatcherItem(Properties properties) {
        super(properties);
    }

    public static boolean hasCaptured(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_CAPTURED, Tag.TAG_COMPOUND);
    }

    @Nullable
    private static CompoundTag getCapturedTag(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return null;
        }
        return tag.contains(TAG_CAPTURED, Tag.TAG_COMPOUND) ? tag.getCompound(TAG_CAPTURED) : null;
    }

    @Nullable
    public static BlockState getCapturedState(ItemStack stack) {
        CompoundTag captured = getCapturedTag(stack);
        if (captured == null || !captured.contains(TAG_STATE, Tag.TAG_COMPOUND)) {
            return null;
        }
        BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), captured.getCompound(TAG_STATE));
        return state.isAir() ? null : state;
    }

    @Nullable
    private static CompoundTag getCapturedBlockEntityTag(ItemStack stack) {
        CompoundTag captured = getCapturedTag(stack);
        if (captured == null || !captured.contains(TAG_BLOCK_ENTITY, Tag.TAG_COMPOUND)) {
            return null;
        }
        return captured.getCompound(TAG_BLOCK_ENTITY);
    }

    private static void clearCaptured(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            tag.remove(TAG_CAPTURED);
            if (tag.isEmpty()) {
                stack.setTag(null);
            }
        }
    }

    /**
     * 在方块自身交互之前拦截右键：容器（箱子、熔炉等）的 {@code Block.use} 会先打开界面并消耗点击，
     * 导致 {@link #useOn} 永远拿不到它们。空网在非潜行时优先执行捕获；捕获返回 PASS 时
     * 正常回落到方块交互（例如对着门、基岩仍执行原版行为），潜行时也跳过捕获以便打开箱子。
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (hasCaptured(stack)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null && (player.isSecondaryUseActive() || !player.mayBuild())) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        return capture(serverLevel, context, stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        if (player != null && !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        return hasCaptured(stack)
                ? placeCaptured(serverLevel, context, stack)
                : capture(serverLevel, context, stack);
    }

    private static InteractionResult capture(ServerLevel level, UseOnContext context, ItemStack stack) {
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return InteractionResult.PASS;
        }
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            return InteractionResult.PASS;
        }
        if (state.is(UNCATCHABLE) || !isSafeToCapture(state)) {
            return InteractionResult.PASS;
        }
        if (!(state.getBlock().asItem() instanceof BlockItem)
                || state.getBlock().asItem() == Items.AIR
                || new ItemStack(state.getBlock()).isEmpty()) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null && !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null
                && blockEntity.onlyOpCanSetNbt()
                && (player == null || !player.canUseGameMasterBlocks())) {
            return InteractionResult.PASS;
        }

        CompoundTag captured = new CompoundTag();
        captured.put(TAG_STATE, NbtUtils.writeBlockState(state));
        if (blockEntity != null) {
            CompoundTag beTag = blockEntity.saveWithFullMetadata();
            beTag.remove("x");
            beTag.remove("y");
            beTag.remove("z");
            captured.put(TAG_BLOCK_ENTITY, beTag);
        }
        stack.getOrCreateTag().put(TAG_CAPTURED, captured);

        // 捕获数据已经写进物品；移除方块前必须清空现场方块实体里的存储。
        // 原版容器方块（箱子、木桶、漏斗、熔炉、发射器、酿造台、雕纹书架、营火、讲台、唱片机等）
        // 会在 onRemove 里无条件把内容倒出/弹出，与 destroyBlock 的掉落开关无关；
        // 不清空就会「地上掉一份、网里还存一份」，形成复制。
        clearLiveStorage(blockEntity);

        level.playSound(null, pos, state.getSoundType().getBreakSound(), SoundSource.PLAYERS, 1.2F, 0.8F);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.1F, 0.6F);
        Vec3 center = pos.getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                center.x, center.y, center.z, 20, 0.3D, 0.3D, 0.3D, 0.3D);
        level.destroyBlock(pos, false);
        if (player != null) {
            player.swing(context.getHand(), true);
        }
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult placeCaptured(ServerLevel level, UseOnContext context, ItemStack stack) {
        BlockState state = DreamCatcherItem.getCapturedState(stack);
        if (state == null) {
            clearCaptured(stack);
            return InteractionResult.FAIL;
        }
        BlockPos targetPos = context.getClickedPos().relative(context.getClickedFace());
        if (!level.isInWorldBounds(targetPos)) {
            return InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        if (player != null && !level.mayInteract(player, targetPos)) {
            return InteractionResult.FAIL;
        }
        BlockPlaceContext placeContext = new BlockPlaceContext(context);
        if (!level.getBlockState(targetPos).canBeReplaced(placeContext)) {
            return InteractionResult.FAIL;
        }
        if (!state.canSurvive(level, targetPos)) {
            return InteractionResult.FAIL;
        }

        if (!level.setBlock(targetPos, state, Block.UPDATE_ALL)) {
            return InteractionResult.FAIL;
        }
        CompoundTag beTag = getCapturedBlockEntityTag(stack);
        if (beTag != null) {
            BlockEntity blockEntity = level.getBlockEntity(targetPos);
            if (blockEntity != null) {
                blockEntity.load(beTag.copy());
                blockEntity.setChanged();
                level.sendBlockUpdated(targetPos, state, state, Block.UPDATE_ALL);
            }
        }

        level.playSound(null, targetPos, state.getSoundType().getPlaceSound(),
                SoundSource.BLOCKS, 1.0F, 0.9F);
        clearCaptured(stack);
        if (player != null) {
            player.swing(context.getHand(), true);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * 清空方块实体里尚未被取走的存储，但不动已经保存到物品上的捕获 NBT。
     *
     * <p>战利品表容器（未开启的奖励箱等）在 {@code getItem}/{@code removeItem} 时会自动抽取内容，
     * 所以先摘掉活体战利品表，再清空物品槽；这样 {@code onRemove} 里的
     * {@code Containers.dropContents} 只会看到空格子，不会生成掉落。
     */
    private static void clearLiveStorage(@Nullable BlockEntity blockEntity) {
        if (blockEntity == null) {
            return;
        }
        if (blockEntity instanceof RandomizableContainerBlockEntity randomizable) {
            randomizable.setLootTable(null, 0L);
        }
        if (blockEntity instanceof Clearable clearable) {
            clearable.clearContent();
        }
    }

    private static boolean isSafeToCapture(BlockState state) {
        Block block = state.getBlock();
        if (state.is(BlockTags.DOORS) || state.is(BlockTags.BEDS) || state.is(BlockTags.TALL_FLOWERS)) {
            return false;
        }
        if (block instanceof PistonHeadBlock || block instanceof MovingPistonBlock) {
            return false;
        }
        if (block instanceof ChestBlock
                && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return false;
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltipComponents, TooltipFlag isAdvanced) {
        tooltipComponents.add(Component.translatable("tooltip.mysticartifacts.dream_catcher.desc")
                .withStyle(ChatFormatting.GRAY));
        BlockState state = getCapturedState(stack);
        if (state != null) {
            tooltipComponents.add(Component.translatable("tooltip.mysticartifacts.dream_catcher.captured",
                    state.getBlock().getName()).withStyle(ChatFormatting.AQUA));
        }
        super.appendHoverText(stack, level, tooltipComponents, isAdvanced);
    }
}

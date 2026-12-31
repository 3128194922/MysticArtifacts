package com.uniye.mysticartifacts.client.flag;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.uniye.mysticartifacts.MysticArtifacts;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * 旗枪渲染状态集合：全部使用 Minecraft 原版 RenderType 体系与自带着色器，
 * 贴图统一最近邻采样（blur=false, mipmap=false）保持像素边缘与真实 Alpha。
 */
public final class FlagSpearRenderTypes extends RenderStateShard {
    public static final ResourceLocation TEX_POLE = tex("entity/flag_spear/pole");
    public static final ResourceLocation TEX_BLADE = tex("entity/flag_spear/blade");
    public static final ResourceLocation TEX_BANNER = tex("entity/flag_spear/banner");
    public static final ResourceLocation TEX_BANNER_EMISSIVE = tex("entity/flag_spear/banner_emissive");
    public static final ResourceLocation TEX_RIBBON = tex("entity/flag_spear/ribbon");
    public static final ResourceLocation TEX_SLASH_RED = tex("effect/flag_spear/slash_red");
    public static final ResourceLocation TEX_SLASH_GOLD = tex("effect/flag_spear/slash_gold");
    public static final ResourceLocation TEX_SLASH_CORE = tex("effect/flag_spear/slash_core");
    public static final ResourceLocation TEX_SLASH_NOISE = tex("effect/flag_spear/slash_noise");
    public static final ResourceLocation TEX_RUNE_ATLAS = tex("effect/flag_spear/rune_atlas");
    public static final ResourceLocation TEX_SPARKLE = tex("effect/flag_spear/sparkle");
    public static final ResourceLocation TEX_FRAGMENT = tex("effect/flag_spear/fragment");
    public static final ResourceLocation TEX_GROUND_WAVE = tex("effect/flag_spear/ground_wave");
    public static final ResourceLocation TEX_ENERGY_LINE = tex("effect/flag_spear/energy_line");

    private static final RenderStateShard.TransparencyStateShard ADDITIVE_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("flag_spear_additive", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                        GlStateManager.DestFactor.ONE,
                        GlStateManager.SourceFactor.ONE,
                        GlStateManager.DestFactor.ZERO);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    // ---- 实体/物品：裁切贴图 ----
    private static final RenderType POLE = cutout("pole", TEX_POLE);
    private static final RenderType BLADE = cutout("blade", TEX_BLADE);
    private static final RenderType BANNER = cutout("banner", TEX_BANNER);
    private static final RenderType RIBBON = cutout("ribbon", TEX_RIBBON);
    private static final RenderType BANNER_EMISSIVE = additive("banner_emissive", TEX_BANNER_EMISSIVE, false);
    private static final RenderType ENERGY_LINE = additive("energy_line", TEX_ENERGY_LINE, true);

    // ---- 特效 ----
    private static final RenderType SLASH_RED = translucent("slash_red", TEX_SLASH_RED, false);
    private static final RenderType SLASH_GOLD = additive("slash_gold", TEX_SLASH_GOLD, true);
    private static final RenderType SLASH_CORE = additive("slash_core", TEX_SLASH_CORE, true);
    private static final RenderType SLASH_NOISE = additive("slash_noise", TEX_SLASH_NOISE, true);
    private static final RenderType RUNE = additive("rune_atlas", TEX_RUNE_ATLAS, true);
    private static final RenderType SPARKLE = additive("sparkle", TEX_SPARKLE, true);
    private static final RenderType FRAGMENT = translucent("fragment", TEX_FRAGMENT, false);
    private static final RenderType GROUND_WAVE = translucent("ground_wave", TEX_GROUND_WAVE, false);

    private FlagSpearRenderTypes() {
        super("flag_spear_render_types", () -> { }, () -> { });
    }

    private static ResourceLocation tex(String path) {
        return new ResourceLocation(MysticArtifacts.MODID, "textures/" + path + ".png");
    }

    public static RenderType pole() { return POLE; }
    public static RenderType blade() { return BLADE; }
    public static RenderType banner() { return BANNER; }
    public static RenderType ribbon() { return RIBBON; }
    public static RenderType bannerEmissive() { return BANNER_EMISSIVE; }
    public static RenderType energyLine() { return ENERGY_LINE; }
    public static RenderType slashRed() { return SLASH_RED; }
    public static RenderType slashGold() { return SLASH_GOLD; }
    public static RenderType slashCore() { return SLASH_CORE; }
    public static RenderType slashNoise() { return SLASH_NOISE; }
    public static RenderType rune() { return RUNE; }
    public static RenderType sparkle() { return SPARKLE; }
    public static RenderType fragment() { return FRAGMENT; }
    public static RenderType groundWave() { return GROUND_WAVE; }

    /** 双面裁切（旗布/飘带/枪尖），正常深度写入。 */
    private static RenderType cutout(String layer, ResourceLocation texture) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(NO_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .createCompositeState(true);
        return RenderType.create("mysticartifacts_flag_spear_" + layer, DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, true, false, state);
    }

    /** 常规透明混合，双面、不写深度。 */
    private static RenderType translucent(String layer, ResourceLocation texture, boolean depthWrite) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(depthWrite ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                .createCompositeState(false);
        return RenderType.create("mysticartifacts_flag_spear_" + layer, DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, true, true, state);
    }

    /** 加法混合，双面、不写深度。 */
    private static RenderType additive(String layer, ResourceLocation texture, boolean sort) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(ADDITIVE_TRANSPARENCY)
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false);
        return RenderType.create("mysticartifacts_flag_spear_" + layer, DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, true, sort, state);
    }
}

package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.init.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MissingMappingsHandler {
    private MissingMappingsHandler() {
    }

    @SubscribeEvent
    public static void onMissingMappings(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<Item> mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, "rainbow")) {
            ResourceLocation key = mapping.getKey();
            if ("quantum_key".equals(key.getPath())) {
                mapping.remap(ModItems.QUANTUM_KEY.get());
            } else if ("mandel_brick".equals(key.getPath())) {
                mapping.remap(ModItems.MANDEL_BRICK.get());
            }
        }
    }
}

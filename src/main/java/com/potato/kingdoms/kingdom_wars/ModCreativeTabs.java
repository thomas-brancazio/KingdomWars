package com.potato.kingdoms.kingdom_wars;

import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.item.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Kingdom_wars.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> KINGDOM_WARS_TAB =
            CREATIVE_MODE_TABS.register("kingdom_wars_tab", () -> CreativeModeTab.builder()
                    // The tab's name (comes from the lang file)
                    .title(Component.translatable("itemGroup.kingdom_wars"))
                    // Place our tab after the Combat tab
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    // The crown is the tab's icon
                    .icon(() -> ModItems.ROYAL_CROWN.get().getDefaultInstance())
                    // Every item that shows up inside the tab
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.ROYAL_CROWN.get());
                        output.accept(ModItems.GOLD_COIN.get());
                        output.accept(ModItems.KINGDOM_SOLDIER_SPAWN_EGG.get());
                        output.accept(ModItems.KINGDOM_ARCHER_SPAWN_EGG.get());
                        output.accept(ModItems.KINGDOM_SUBJECT_SPAWN_EGG.get());
                        output.accept(ModItems.KINGDOM_KNIGHT_SPAWN_EGG.get());
                    })
                    .build());

    public static void register(IEventBus eventBus){
        CREATIVE_MODE_TABS.register(eventBus);
    }
}

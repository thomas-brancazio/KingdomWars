package com.potato.kingdoms.kingdom_wars.item;

import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Kingdom_wars.MODID);

    public static final DeferredItem<Item> ROYAL_CROWN =
            ITEMS.registerSimpleItem("royal_crown", p -> p.stacksTo(1));

    public static final DeferredItem<Item> GOLD_COIN =
            ITEMS.registerSimpleItem("gold_coin", p -> p);

    public static final DeferredItem<SpawnEggItem> KINGDOM_SOLDIER_SPAWN_EGG =
            ITEMS.registerItem("kingdom_soldier_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.KINGDOM_SOLDIER.get())));

    public static final DeferredItem<SpawnEggItem> KINGDOM_ARCHER_SPAWN_EGG =
            ITEMS.registerItem("kingdom_archer_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.KINGDOM_ARCHER.get())));

    public static final DeferredItem<SpawnEggItem> KINGDOM_SUBJECT_SPAWN_EGG =
            ITEMS.registerItem("kingdom_subject_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.KINGDOM_SUBJECT.get())));

    public static final DeferredItem<SpawnEggItem> KINGDOM_KNIGHT_SPAWN_EGG =
            ITEMS.registerItem("kingdom_knight_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.KINGDOM_KNIGHT.get())));

    public static void register(IEventBus eventBus){
        ITEMS.register(eventBus);
    }
}

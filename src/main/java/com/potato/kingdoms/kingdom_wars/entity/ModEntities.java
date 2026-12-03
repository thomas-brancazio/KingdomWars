package com.potato.kingdoms.kingdom_wars.entity;

import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Kingdom_wars.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomSoldierEntity>> KINGDOM_SOLDIER =
            ENTITY_TYPES.register("kingdom_soldier", id ->
                    EntityType.Builder.of(KingdomSoldierEntity::new, MobCategory.CREATURE)
                            .sized(0.6f, 1.8f) // hitbox: same size as a player
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomRulerEntity>> KINGDOM_RULER =
            ENTITY_TYPES.register("kingdom_ruler", id ->
                    EntityType.Builder.of(KingdomRulerEntity::new, MobCategory.CREATURE)
                            .sized(0.6f, 2.1f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomArcherEntity>> KINGDOM_ARCHER =
            ENTITY_TYPES.register("kingdom_archer", id ->
                    EntityType.Builder.of(KingdomArcherEntity::new, MobCategory.CREATURE)
                            .sized(0.6f, 1.8f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomSubjectEntity>> KINGDOM_SUBJECT =
            ENTITY_TYPES.register("kingdom_subject", id ->
                    EntityType.Builder.of(KingdomSubjectEntity::new, MobCategory.CREATURE)
                            .sized(0.6f, 1.8f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomKnightEntity>> KINGDOM_KNIGHT =
            ENTITY_TYPES.register("kingdom_knight", id ->
                    EntityType.Builder.of(KingdomKnightEntity::new, MobCategory.CREATURE)
                            .sized(1.4f, 2.8f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<BanditEntity>> BANDIT =
            ENTITY_TYPES.register("bandit", id ->
                    EntityType.Builder.of(BanditEntity::new, MobCategory.MONSTER)
                            .sized(0.6f, 1.8f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<BanditArcherEntity>> BANDIT_ARCHER =
            ENTITY_TYPES.register("bandit_archer", id ->
                    EntityType.Builder.of(BanditArcherEntity::new, MobCategory.MONSTER)
                            .sized(0.6f, 1.8f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static final DeferredHolder<EntityType<?>, EntityType<BanditChiefEntity>> BANDIT_CHIEF =
            ENTITY_TYPES.register("bandit_chief", id ->
                    EntityType.Builder.of(BanditChiefEntity::new, MobCategory.MONSTER)
                            .sized(0.6f, 1.8f)
                            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    public static void register(IEventBus eventBus){
        ENTITY_TYPES.register(eventBus);
    }
}

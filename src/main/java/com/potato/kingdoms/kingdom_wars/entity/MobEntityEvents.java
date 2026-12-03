package com.potato.kingdoms.kingdom_wars.entity;

import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class MobEntityEvents {
    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event){
        event.put(ModEntities.KINGDOM_SOLDIER.get(), KingdomSoldierEntity.createAttributes().build());
        event.put(ModEntities.KINGDOM_RULER.get(), KingdomRulerEntity.createRulerAttributes().build());
        event.put(ModEntities.KINGDOM_ARCHER.get(), KingdomArcherEntity.createArcherAttributes().build());
        event.put(ModEntities.KINGDOM_SUBJECT.get(), KingdomSubjectEntity.createSubjectAttributes().build());
        event.put(ModEntities.KINGDOM_KNIGHT.get(), KingdomKnightEntity.createKnightAttributes().build());
        event.put(ModEntities.BANDIT.get(), BanditEntity.createAttributes().build());
        event.put(ModEntities.BANDIT_ARCHER.get(), KingdomSoldierEntity.createAttributes().build());
        event.put(ModEntities.BANDIT_CHIEF.get(), BanditChiefEntity.createAttributes().build());
    }
}

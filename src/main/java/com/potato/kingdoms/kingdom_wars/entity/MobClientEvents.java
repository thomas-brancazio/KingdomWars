package com.potato.kingdoms.kingdom_wars.entity;

import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Kingdom_wars.MODID, value = Dist.CLIENT)
public class MobClientEvents {
    @SubscribeEvent
    public static void registerRenders(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(ModEntities.KINGDOM_SOLDIER.get(),
                context -> new KingdomSoldierRenderer<>(context, "kingdom_soldier"));
        event.registerEntityRenderer(ModEntities.KINGDOM_RULER.get(),
                context -> new KingdomSoldierRenderer<>(context, "kingdom_ruler"));
        event.registerEntityRenderer(ModEntities.KINGDOM_ARCHER.get(),
                context -> new KingdomSoldierRenderer<>(context, "kingdom_archer"));
        event.registerEntityRenderer(ModEntities.KINGDOM_SUBJECT.get(),
                context -> new KingdomSoldierRenderer<>(context, "kingdom_subject"));
        event.registerEntityRenderer(ModEntities.KINGDOM_KNIGHT.get(),
                context -> new KingdomSoldierRenderer<>(context, "kingdom_knight"));
        event.registerEntityRenderer(ModEntities.BANDIT.get(), context -> new KingdomSoldierRenderer<>(context, new BanditModel("kingdom_soldier")));
        event.registerEntityRenderer(ModEntities.BANDIT_ARCHER.get(), context -> new KingdomSoldierRenderer<>(context, new BanditModel("kingdom_archer")));
        event.registerEntityRenderer(ModEntities.BANDIT_CHIEF.get(), context -> new KingdomSoldierRenderer<>(context, new BanditModel("kingdom_soldier")));
    }
}

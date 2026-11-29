package com.potato.kingdoms.kingdom_wars;

import com.mojang.logging.LogUtils;
import com.potato.kingdoms.kingdom_wars.item.ModItems;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
import com.potato.kingdoms.kingdom_wars.kingdom.PlayerKingdoms;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.slf4j.Logger;

@Mod(Kingdom_wars.MODID)
public class Kingdom_wars{
    public static final String MODID = "kingdom_wars";

    public static final Logger LOGGER = LogUtils.getLogger();

    public Kingdom_wars(IEventBus modEventBus, ModContainer modContainer){
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModEntities.register(modEventBus);
        PlayerKingdoms.register(modEventBus);
        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLClientSetupEvent event){
        LOGGER.info("Kingdom Wars is loading");
    }
}
package com.potato.kingdoms.kingdom_wars.entity;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
// Our main class
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Minecraft: a file location
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import net.minecraft.resources.Identifier;

public class BanditModel extends DefaultedEntityGeoModel<KingdomSoldierEntity> {

    public BanditModel(String baseName){
        super(Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, baseName));
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState){
        String variant = renderState.getOrDefaultGeckolibData(KingdomSoldierRenderer.VARIANT, "");
        // "bandit", "bandit_archer", or "bandit_chief"
        String name = variant.isEmpty() ? "bandit" : "bandit_" + variant;
        return Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "textures/entity/" + name + ".png");
    }
}

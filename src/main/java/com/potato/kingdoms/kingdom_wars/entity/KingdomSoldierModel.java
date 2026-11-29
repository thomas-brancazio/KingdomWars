package com.potato.kingdoms.kingdom_wars.entity;

// Our main class, for the mod ID
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our Kingdom enum
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Minecraft: a "namespace:path" location for a file, like "kingdom_wars:textures/entity/..."
import net.minecraft.resources.Identifier;
// Java: rules for lowercase conversion that work the same in every language
import java.util.Locale;

public class KingdomSoldierModel extends DefaultedEntityGeoModel<KingdomSoldierEntity> {
    private final String baseName;

    // Constructor: takes the base name, so one class works for any of our mobs
    public KingdomSoldierModel(String baseName) {
        // Tell GeckoLib the base name, so it finds the matching .geo.json and .animation.json
        super(Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, baseName));
        // Remember the base name for building texture paths
        this.baseName = baseName;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState){
        Kingdom kingdom = renderState.getOrDefaultGeckolibData(KingdomSoldierRenderer.KINGDOM, Kingdom.VALORIA);

        String variant = renderState.getOrDefaultGeckolibData(KingdomSoldierRenderer.VARIANT, "");

        String kingdomName = kingdom.name().toLowerCase(Locale.ROOT);

        String middle = variant.isEmpty() ? "" : "_" + variant;

        return Identifier.fromNamespaceAndPath(Kingdom_wars.MODID,
                "textures/entity/" + this.baseName + middle + "_" + kingdomName + ".png");
    }
}

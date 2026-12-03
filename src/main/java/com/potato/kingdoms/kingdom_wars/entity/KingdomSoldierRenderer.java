package com.potato.kingdoms.kingdom_wars.entity;

// Our Kingdom enum
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.event.GeoRenderEvent;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.ItemInHandGeoLayer;
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Minecraft: gives renderers access to game tools when they're created
import net.minecraft.client.renderer.entity.EntityRendererProvider;
// Minecraft: the snapshot of a living entity used for drawing it
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class KingdomSoldierRenderer<R extends LivingEntityRenderState & GeoRenderState>
        extends GeoEntityRenderer<KingdomSoldierEntity, R> {
    public static final DataTicket<Kingdom> KINGDOM = DataTicket.create("kingdom_wars_kingdom", Kingdom.class);
    public static final DataTicket<String> VARIANT = DataTicket.create("kingdom_wars_variant", String.class);

    public KingdomSoldierRenderer(EntityRendererProvider.Context context, String baseName){
        super(context, new KingdomSoldierModel(baseName)); //render model and animations
        this.withRenderLayer(new ItemInHandGeoLayer<>(context, this)); //render weapon
    }

    public KingdomSoldierRenderer(EntityRendererProvider.Context context, GeoModel<KingdomSoldierEntity> model){
        super(context, model);
        this.withRenderLayer(new ItemInHandGeoLayer<>(context, this)); // render weapon
    }

    @Override
    public void addRenderData(KingdomSoldierEntity animatable, Void relatedObject, R renderState, float partialTick){
        renderState.addGeckolibData(KINGDOM, animatable.getKingdom()); //add info to render
        renderState.addGeckolibData(VARIANT, animatable.getTextureVariant());
    }
}

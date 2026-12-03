package com.potato.kingdoms.kingdom_wars.entity;

import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class BanditChiefEntity extends BanditEntity {

    public BanditChiefEntity(EntityType<? extends PathfinderMob> type, Level level){
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected ItemStack createWeapon(){
        return new ItemStack(Items.IRON_SWORD);
    }

    @Override
    protected Component createName(Kingdom kingdom) {
        return Component.literal("Bandit Chief").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public String getTextureVariant() {
        return "chief";
    }
}

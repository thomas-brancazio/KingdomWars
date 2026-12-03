package com.potato.kingdoms.kingdom_wars.entity;

import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import com.potato.kingdoms.kingdom_wars.kingdom.bandit.KingdomBandits;
// Minecraft
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;


public class BanditArcherEntity extends KingdomArcherEntity implements Outlaw{
    public BanditArcherEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected Component createName(Kingdom kingdom){
        return Component.literal("Bandit Archer").withStyle(ChatFormatting.DARK_RED);
    }

    @Override
    public String getTextureVariant(){
        return "archer";
    }

    @Override
    protected boolean canBeRecruited(){
        return false;
    }

    @Override
    protected boolean receivesUpgrades(){
        return false;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other){
        return other instanceof Outlaw;
    }

    @Override
    protected boolean shouldStopFighting(LivingEntity target, ServerLevel level){
        return !target.isAlive() || this.distanceToSqr(target) > 48 * 48 || target instanceof Outlaw;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level() instanceof ServerLevel serverLevel && this.tickCount % 20 == 0
                && KingdomBandits.shouldLeave(serverLevel, this)) {
            this.discard();
        }
    }

    @Override
    public void die(DamageSource damageSource){
        super.die(damageSource);
        if (this.level() instanceof ServerLevel serverLevel) {
            KingdomBandits.onBanditDied(serverLevel, this);
        }
    }

}

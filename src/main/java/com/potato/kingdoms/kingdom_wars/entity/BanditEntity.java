package com.potato.kingdoms.kingdom_wars.entity;
// Our bandit manager, and the Kingdom enum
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class BanditEntity extends KingdomSoldierEntity implements Outlaw{

    public BanditEntity(EntityType<? extends PathfinderMob> type, Level level){
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes(){
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected ItemStack createWeapon(){
        return new ItemStack(Items.IRON_AXE);
    }

    @Override
    protected Component createName(Kingdom kingdom){
        return Component.literal("Bandit").withStyle(ChatFormatting.DARK_RED);
    }

    @Override
    public String getTextureVariant(){
        return "";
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
    protected void registerGoals(){
        super.registerGoals();
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    @Override
    protected boolean shouldStopFighting(LivingEntity target, ServerLevel level) {
        return !target.isAlive() || this.distanceToSqr(target) > 48 * 48 || target instanceof Outlaw;
    }

    @Override
    public void aiStep(){
        super.aiStep();
        if(this.level() instanceof ServerLevel serverLevel && this.tickCount % 20 == 0
                && KingdomBandits.shouldLeave(serverLevel, this)){
            this.discard();
        }
    }

    @Override
    public void die(DamageSource damageSource) {
        super.die(damageSource);
        if (this.level() instanceof ServerLevel serverLevel) {
            KingdomBandits.onBanditDied(serverLevel, this);
        }
    }

}

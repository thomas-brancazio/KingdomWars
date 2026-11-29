package com.potato.kingdoms.kingdom_wars.entity;

import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Minecraft
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class KingdomKnightEntity extends KingdomSoldierEntity {
    private static final double CHARGE_SPEED = 0.01;
    private static final float CHARGE_KNOCKBACK = 1.5f;

    public KingdomKnightEntity(EntityType<? extends PathfinderMob> entityType, Level level){
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createKnightAttributes(){
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected Component createName(Kingdom kingdom){
        return Component.literal(kingdom.getDisplayName() + " Knight").withStyle(kingdom.getColor(), ChatFormatting.BOLD);
    }

    @Override
    protected void registerCombatGoal(){
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.5, true));
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target){
        boolean charging = this.getDeltaMovement().horizontalDistanceSqr() > CHARGE_SPEED;
        boolean hit = super.doHurtTarget(level, target);

        if(hit && charging && target instanceof LivingEntity living){
            float facing = this.getYRot() * Mth.DEG_TO_RAD;
            double pushX = -Mth.sin(facing) * CHARGE_KNOCKBACK;
            double pushZ = Mth.cos(facing) * CHARGE_KNOCKBACK;
            living.push(pushX, 0.4, pushZ);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                    this.getSoundSource(), 1.0f, 0.8f);
        }
        return hit;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state){
        this.playSound(SoundEvents.HORSE_GALLOP, 0.25f, 1.0f);
    }

    @Override
    protected SoundEvent getAmbientSound(){
        return SoundEvents.HORSE_BREATHE;
    }

    @Override
    public int getAmbientSoundInterval(){
        return 200;
    }
}

package com.potato.kingdoms.kingdom_wars.entity;

// Our Kingdom enum
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Our custom goal (we'll write it in Part 4)
import com.potato.kingdoms.kingdom_wars.entity.goal.ReturnToCapitalGoal;
// Minecraft: text styles like BOLD
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomSavedData;
import net.minecraft.ChatFormatting;
// Minecraft: text shown in chat or on name tags
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
// Minecraft: the server-side version of a world
import net.minecraft.server.level.ServerLevel;
// Minecraft: describes how something died or got hurt
import net.minecraft.world.damagesource.DamageSource;
// Minecraft: the "ID card" for a kind of mob
import net.minecraft.world.entity.EntityType;
// Minecraft: any living thing (mobs, players)
import net.minecraft.world.entity.LivingEntity;
// Minecraft: base class for walking mobs
import net.minecraft.world.entity.PathfinderMob;
// Minecraft: builds a list of stats
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
// Minecraft: the stat names
import net.minecraft.world.entity.ai.attributes.Attributes;
// Minecraft: the world
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
// Java: a list of things
import java.util.List;

public class KingdomRulerEntity extends KingdomSoldierEntity {
    private static final double GUARD_CALL_RANGE = 24.0;
    private static final double LEASH = 20;

    public KingdomRulerEntity(EntityType<? extends PathfinderMob> entityType, Level level){
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createRulerAttributes(){
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected Component createName(Kingdom kingdom){
        return Component.literal(kingdom.getRulerTitle() + " of " + kingdom.getDisplayName())
                .withStyle(kingdom.getColor(), ChatFormatting.BOLD);
    }

    @Override
    protected void registerGoals(){
        super.registerGoals();

        this.goalSelector.addGoal(1, new ReturnToCapitalGoal(this, 1.0, 16));
    }

    @Override
    public void aiStep(){
        super.aiStep();

        if(this.level() instanceof ServerLevel serverLevel && this.tickCount % 40 == 0
                && !KingdomSavedData.NPC_RULER.equals(KingdomSavedData.get(serverLevel).getRuler(this.getKingdom()))){
            this.discard();
            return;
        }



        if(this.level() instanceof ServerLevel serverLevel && this.tickCount % 10 == 0){
            LivingEntity attacker = this.getLastHurtByMob();

            if(attacker != null && attacker.isAlive() && !this.isAlliedTo(attacker)){
                List<KingdomSoldierEntity> guards = serverLevel.getEntitiesOfClass(
                        KingdomSoldierEntity.class,
                        this.getBoundingBox().inflate(GUARD_CALL_RANGE),
                        soldier -> soldier != this && soldier.getKingdom() == this.getKingdom()
                );

                for(KingdomSoldierEntity guard : guards){
                    if(guard.getTarget() == null){
                        guard.setTarget(attacker);
                    }
                }
            }
            BlockPos throne = KingdomSavedData.get(serverLevel).getCapital(this.getKingdom());
            if(throne != null && this.blockPosition().distSqr(throne) > LEASH * LEASH){
                this.setTarget(null);
            }
        }

    }

    @Override
    public void die(DamageSource damageSource){
        super.die(damageSource);

        if(this.level() instanceof ServerLevel serverLevel){
            Kingdom kingdom = this.getKingdom();

            Component message = Component.literal("The " + kingdom.getRulerTitle()
                    + " of " + kingdom.getDisplayName() + " has fallen!")
                    .withStyle(kingdom.getColor(), ChatFormatting.BOLD);

            KingdomSavedData data = KingdomSavedData.get(serverLevel);
            if(KingdomSavedData.NPC_RULER.equals(data.getRuler(kingdom))){
                data.setRuler(kingdom, "");
                data.changeKingdomHappiness(kingdom, -15);
            }

            serverLevel.getServer().getPlayerList().broadcastSystemMessage(message, true);
        }
    }

    @Override
    protected boolean canBeRecruited(){
        return false;
    }

    @Override
    protected ItemStack createWeapon(){
        return new ItemStack(Items.DIAMOND_SWORD);
    }
}

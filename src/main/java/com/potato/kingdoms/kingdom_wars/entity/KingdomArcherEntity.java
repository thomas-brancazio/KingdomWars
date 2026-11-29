package com.potato.kingdoms.kingdom_wars.entity;

// Our Kingdom enum
import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Minecraft: text for name tags
import net.minecraft.network.chat.Component;
// Minecraft: the server-side world
import net.minecraft.server.level.ServerLevel;
// Minecraft: built-in sounds
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
// Minecraft: the "ID card" for a kind of mob
import net.minecraft.world.entity.EntityType;
// Minecraft: any living thing
import net.minecraft.world.entity.LivingEntity;
// Minecraft: base class for walking mobs
import net.minecraft.world.entity.PathfinderMob;
// Minecraft: builds a list of stats
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
// Minecraft: the stat names
import net.minecraft.world.entity.ai.attributes.Attributes;
// Minecraft: an item in a slot
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
// Minecraft: all the vanilla item types
import net.minecraft.world.item.Items;
// Minecraft: the world
import net.minecraft.world.level.Level;


public class KingdomArcherEntity extends KingdomSoldierEntity implements RangedAttackMob {
    private static final RawAnimation AIM = RawAnimation.begin().thenLoop("attack.aim");
    private static final RawAnimation SHOOT = RawAnimation.begin().thenPlay("attack.shoot");

    public KingdomArcherEntity(EntityType<? extends PathfinderMob> entityType, Level level){
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createArcherAttributes(){
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    //Identity

    @Override
    protected Component createName(Kingdom kingdom){
        return Component.literal(kingdom.getDisplayName() + " Archer").withStyle(kingdom.getColor());
    }

    @Override
    protected ItemStack createWeapon(){
        return new ItemStack(Items.BOW);
    }

    @Override
    protected void registerCombatGoal(){
        this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, 30, 50, 15.0f));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power){
        Arrow arrow = new Arrow(this.level(), this, new ItemStack(Items.ARROW), this.getMainHandItem());

        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;

        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333) - arrow.getY();
        double dz = target.getZ() - this.getZ();

        double distance = Math.sqrt(dx * dx + dz * dz);

        arrow.shoot(dx, dy + distance * 0.2, dz, 1.6f, 6.0f);

        this.level().addFreshEntity(arrow);

        this.playSound(SoundEvents.SKELETON_SHOOT, 1.0f, 1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));

        this.triggerAnim("ranged", "shoot");

    }

    @Override
    public void aiStep(){
        super.aiStep();

        if(this.level() instanceof ServerLevel){
            LivingEntity target = this.getTarget();
            this.setAggressive(this.getTarget() != null && target.isAlive());
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers){
        super.registerControllers(controllers);

        controllers.add(new AnimationController<>("aim", 5, test ->
                this.isAggressive() ? test.setAndContinue(AIM) : PlayState.STOP));

        controllers.add(new AnimationController<>("ranged", 0, test -> PlayState.STOP)
                .triggerableAnim("shoot", SHOOT));
    }
}

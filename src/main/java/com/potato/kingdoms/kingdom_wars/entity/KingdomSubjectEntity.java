package com.potato.kingdoms.kingdom_wars.entity;

// Our Kingdom enum
import com.potato.kingdoms.kingdom_wars.item.ModItems;
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Our goal for staying near home (Part 4)
import com.potato.kingdoms.kingdom_wars.entity.goal.StayNearHomeGoal;
// Minecraft: a block position
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomEconomy;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.PlayerKingdoms;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
// Minecraft: chat text
import net.minecraft.network.chat.Component;
// Minecraft: synced data
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
// Minecraft: difficulty info (for finalizeSpawn)
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
// Minecraft: entity basics
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
// Minecraft: stats
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
// Minecraft: goals for scared, peaceful mobs
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
// Minecraft: hostile mobs and players
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
// Minecraft: items
import net.minecraft.world.item.ItemStack;
// Minecraft: the world
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
// Minecraft 26.x: saving and loading
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
// "this value may be null"
import org.jspecify.annotations.Nullable;
// Java: lowercase rules
import java.util.Locale;

public class KingdomSubjectEntity extends KingdomSoldierEntity {
    private static final EntityDataAccessor<Integer> JOB_ID =
            SynchedEntityData.defineId(KingdomSubjectEntity.class, EntityDataSerializers.INT);

    private BlockPos home = null;
    private BlockPos village = null;

    public BlockPos getVillage(){
        return this.village;
    }

    public void setVillage(BlockPos village){
        this.village = village;
    }

    public KingdomSubjectEntity(EntityType<? extends PathfinderMob> entityType, Level level){
        super(entityType, level);
        if(!level.isClientSide()){
            this.setJob(SubjectJob.random(this.getRandom()));
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(JOB_ID, 0);
    }

    public static AttributeSupplier.Builder createSubjectAttributes(){
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    //=====JOB=====
    public SubjectJob getJob(){
        return SubjectJob.byId(this.entityData.get(JOB_ID));
    }

    public void setJob(SubjectJob job){
        this.entityData.set(JOB_ID, job.ordinal());
    }

    //======HOME======
    public BlockPos getHome(){
        return this.home;
    }

    public void setHome(BlockPos home){
        this.home = home;
    }

    //======IDENTITY=======
    @Override
    protected Component createName(Kingdom kingdom){
        return Component.literal(kingdom.getDisplayName() + " " + this.getJob().getDisplayName())
                .withStyle(kingdom.getColor());
    }

    @Override
    protected ItemStack createWeapon(){
        return this.getJob().createTool();
    }

    @Override
    public String getTextureVariant(){
        return this.getJob().name().toLowerCase(Locale.ROOT);
    }

    //======BRIAN=====

    @Override
    public void registerGoals(){
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.4));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, LivingEntity.class, 12.0f, 1.0, 1.4, this::isThreat));
        this.goalSelector.addGoal(3, new StayNearHomeGoal(this, 0.8, 24));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    private boolean isThreat(LivingEntity entity){
        if(entity instanceof Monster){
            return true;
        }
        return entity instanceof KingdomSoldierEntity soldier
                && !(soldier instanceof KingdomSubjectEntity)
                && !this.isAlliedTo(soldier);
    }

    //=======SPAWNING========

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason spawnReason, @Nullable SpawnGroupData groupData){
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnReason, groupData);

        if(this.home == null){
            this.home = this.blockPosition();
        }
        return result;
    }

    //========SAVING========
    @Override
    protected void addAdditionalSaveData(ValueOutput output){
        super.addAdditionalSaveData(output);
        output.putString("Job", this.getJob().name());

        if(this.home != null){
            output.putString("Home", Long.toString(this.home.asLong()));
        }
        if(this.village != null){
            output.putString("Village", Long.toString(this.village.asLong()));
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input){
        super.readAdditionalSaveData(input);
        this.setJob(SubjectJob.fromName(input.getStringOr("Job", "FARMER")));
        String savedHome = input.getStringOr("Home", "");
        this.home = savedHome.isEmpty() ? null : BlockPos.of(Long.parseLong(savedHome));
        String savedVillage = input.getStringOr("Village", "");
        this.village = savedVillage.isEmpty() ? null : BlockPos.of(Long.parseLong(savedVillage));
    }

    //=======TRADING========

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand){
        if(hand != InteractionHand.MAIN_HAND){
            return super.mobInteract(player, hand);
        }

        if(this.level().isClientSide()){
            return InteractionResult.SUCCESS;
        }

        if(PlayerKingdoms.getKingdom(player) != this.getKingdom()){
            this.tellPlayer(player, Component.literal("I only trade with subjects of "
                    + this.getKingdom().getDisplayName() + ".").withStyle(ChatFormatting.RED));
            this.playSound(SoundEvents.VILLAGER_NO, 1.0f, 1.0f);
            return InteractionResult.SUCCESS;
        }

        ItemStack held = player.getItemInHand(hand);
        int price = this.getJob().getPrice();

        if(!held.is(ModItems.GOLD_COIN.get()) || held.getCount() < price){
            this.tellPlayer(player, Component.literal("The " + this.getJob().getDisplayName().toLowerCase()
                            + " will trade for " + price + " gold coin" + (price == 1 ? "" : "s") + ".")
                    .withStyle(ChatFormatting.YELLOW));
            return InteractionResult.SUCCESS;
        }

        held.consume(price, player);

        ItemStack goods = this.getJob().createGoods(this.random);
        Component goodNames = goods.getHoverName();
        int count = goods.count();
        KingdomEconomy.giveItem((ServerPlayer) player, goods);

        if(this.level() instanceof ServerLevel serverLevel){
            KingdomSavedData data = KingdomSavedData.get(serverLevel);
            data.addGold(this.getKingdom(), price);
            if(this.village != null){
                data.changeHappiness(this.village, 1);
            }
        }

        this.playSound(SoundEvents.VILLAGER_YES, 1.0f, 1.0f);
        this.tellPlayer(player, Component.literal("Bought " + count + " x ").append(goodNames)
                .withStyle(this.getKingdom().getColor()));
        return InteractionResult.SUCCESS;
    }

    //=======AI========
    @Override
    public void aiStep(){
        super.aiStep();
        if(this.village != null && this.level() instanceof ServerLevel serverLevel && this.tickCount % 100 == 0){
            Kingdom ruler = KingdomSavedData.get(serverLevel).getVillageOwner(this.village);
            if(ruler != null && ruler != this.getKingdom()){
                this.setKingdom(ruler);
            }
        }
    }

    @Override
    public void die(DamageSource damageSource){
        super.die(damageSource);
        if(this.village != null && this.level() instanceof ServerLevel serverLevel){
            KingdomSavedData.get(serverLevel).changeHappiness(village, -5);
        }
    }

    @Override
    protected boolean receivesUpgrades(){
        return false;
    }

}

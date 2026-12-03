package com.potato.kingdoms.kingdom_wars.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.potato.kingdoms.kingdom_wars.entity.goal.FollowLeaderGoal;
import com.potato.kingdoms.kingdom_wars.entity.goal.HelpLeaderGoal;
import com.potato.kingdoms.kingdom_wars.entity.goal.MarchToTargetGoal;
import com.potato.kingdoms.kingdom_wars.kingdom.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.KingdomForts;

import java.util.UUID;

public class KingdomSoldierEntity extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private UUID leaderId = null;

    private static final EntityDataAccessor<Integer> KINGDOM_ID =
            SynchedEntityData.defineId(KingdomSoldierEntity.class, EntityDataSerializers.INT);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);

        builder.define(KINGDOM_ID, 0);
    }

    public KingdomSoldierEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);

        if(!level.isClientSide()){
            this.setKingdom(Kingdom.random(this.getRandom()));
        }
    }

    //GET AND SET KINGDOM
    public Kingdom getKingdom(){
        return Kingdom.byId(this.entityData.get(KINGDOM_ID));
    }

    public void setKingdom(Kingdom kingdom){
        this.entityData.set(KINGDOM_ID, kingdom.ordinal());

        this.setCustomName(createName(kingdom));
    }

    //=== LEADER ===

    public Player getLeader(){
        if(this.leaderId == null){
            return null;
        }

        return this.level().getPlayerByUUID(this.leaderId);
    }

    public boolean isLeader(Player player){
        return this.leaderId != null && this.leaderId.equals(player.getUUID());
    }

    public void setLeader(Player player){
        this.leaderId = (player == null) ? null : player.getUUID();
    }

    protected boolean canBeRecruited(){
        return true;
    }

    protected void tellPlayer(Player player, Component message) {
        if (player instanceof ServerPlayer serverPlayer) {
            // true = show it above the hotbar (action bar), not in chat
            serverPlayer.sendSystemMessage(message, true);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand){
        if(hand != InteractionHand.MAIN_HAND || !this.canBeRecruited()){
            return super.mobInteract(player, hand);
        }

        if(this.level().isClientSide()){
            return InteractionResult.SUCCESS;
        }

        if(PlayerKingdoms.getKingdom(player) != this.getKingdom()){
            this.tellPlayer(player, Component.literal("This soldier serves "
                            + this.getKingdom().getDisplayName() + ", not you.")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.SUCCESS;
        }

        if(this.isLeader(player)){
            this.setLeader(null);
            this.tellPlayer(player, Component.literal("Soldier dismissed.")
                    .withStyle(ChatFormatting.GRAY));
        }
        else if(this.leaderId == null){
            this.setLeader(player);

            this.tellPlayer(player, Component.literal("A soldier joins your army!")
                    .withStyle(this.getKingdom().getColor()));
        }
        else{
            this.tellPlayer(player, Component.literal("This soldier already follows another commander.")
                    .withStyle(ChatFormatting.GRAY));
        }

        return InteractionResult.SUCCESS;
    }

    //=== EQUIPMENT ===
    protected ItemStack createWeapon(){
        return new ItemStack(Items.IRON_SWORD);
    }

    //=== NAME AND  ATTRIBUTES===
    protected Component createName(Kingdom kingdom){
        return Component.literal(kingdom.getDisplayName() + " Soldier").withStyle(kingdom.getColor());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    //=== GOALS ===
    @Override
    protected void registerGoals(){
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.registerCombatGoal();
        this.goalSelector.addGoal(2, new MarchToTargetGoal(this, 1.0));
        this.goalSelector.addGoal(2, new FollowLeaderGoal(this, 1.1));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new HelpLeaderGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, KingdomSoldierEntity.class, true));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                (target, level) -> this.isEnemyPlayer(target, level)));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Monster.class, true));
    }

    protected void registerCombatGoal(){
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
    }

    //ANIMATION
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation SWING = RawAnimation.begin().thenPlay("attack.swing");

    @Override
    public void swingForAttack(InteractionHand hand) {
        super.swingForAttack(hand);

        if (!this.level().isClientSide()) {
            this.triggerAnim("attack", "swing");
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("walk_idle", 5, test -> {
            boolean isWalking = this.walkAnimation.speed() > 0.05f;
            return test.setAndContinue(isWalking ? WALK : IDLE);
        }));

        controllers.add(new AnimationController<>("attack", 0, test -> PlayState.STOP)
                .triggerableAnim("swing", SWING));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }

    //save and load
    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Kingdom", this.getKingdom().name());
        if(this.leaderId != null){
            output.putString("Leader", this.leaderId.toString());
        }
        if(this.armyId != null){
            output.putString("Army", this.armyId);
        }
        if(this.garrisonOf != null){
            output.putString("Garrison", this.garrisonOf);
        }
        if(this.campOf != 0){
            output.putLong("Camp", this.campOf);
        }
        if(this.workplace != null){
            output.putString("Workplace", this.workplace);
            output.putLong("WorkPost", this.workPost.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setKingdom(Kingdom.fromName(input.getStringOr("Kingdom", "VALORIA")));

        String savedLeader = input.getStringOr("Leader", "");
        this.leaderId = savedLeader.isEmpty() ? null : UUID.fromString(savedLeader);

        String savedArmy = input.getStringOr("Army", "");
        this.armyId = savedArmy.isEmpty() ? null : savedArmy;

        String savedGarrison = input.getStringOr("Garrison", "");
        this.garrisonOf = savedGarrison.isEmpty() ? null : savedGarrison;
        this.campOf = input.getLongOr("Camp", 0L);

        String savedWorkplace = input.getStringOr("Workplace", "");
        this.workplace = savedWorkplace.isEmpty() ? null : savedWorkplace;
        this.workPost = this.workplace == null ? null : BlockPos.of(input.getLongOr("WorkPost", 0L));

    }

    //allies and enemies

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        if(other instanceof KingdomSoldierEntity otherSolider){
            if(otherSolider.getKingdom() == this.getKingdom()){
                return true;
            }

            if(this.level() instanceof ServerLevel serverLevel){
                return !KingdomSavedData.get(serverLevel).isAtWar(this.getKingdom(), otherSolider.getKingdom());
            }

            return false;
        }

        if(other instanceof Player player){
            return PlayerKingdoms.getKingdom(player) == this.getKingdom();
        }

        return super.considersEntityAsAlly(other);
    }

    //AI OF SOLIDER
    @Override
    public void aiStep(){
        super.aiStep();

        if(this.level() instanceof ServerLevel serverLevel && this.tickCount % 20 == 0){

            if(this.tickCount % 100 == 0 && this.receivesUpgrades()){
                KingdomUpgrades.applyTo(this, KingdomSavedData.get(serverLevel));
            }

            if(KingdomForts.isOrphanGuard(serverLevel, this)){
                this.discard();
                return;
            }

            LivingEntity target = this.getTarget();

            if(target != null && this.shouldStopFighting(target, serverLevel)){
                this.setTarget(null);
            }

            if(this.garrisonOf != null
                    && KingdomSavedData.get(serverLevel).getGarrison(Kingdom.fromName(this.garrisonOf)) == null){
                this.discard();
                return;
            }

            if(this.campOf != 0
                    && KingdomSavedData.get(serverLevel).getCamp(this.campOf) == null){
                this.discard();
                return;
            }

            if(this.armyId != null){
                WarParty party = KingdomSavedData.get(serverLevel).getArmy(this.armyId);
                if(party == null || !party.present()){
                    this.discard();
                    return;
                }
            }

            if(this.workplace != null){
                KingdomSavedData data = KingdomSavedData.get(serverLevel);
                if(!KingdomBuildings.isOpen(data, workplace)){
                    this.discard();
                    return;
                }
                if(this.getTarget() == null && this.blockPosition().distSqr(this.workPost) > 10 * 10){
                    this.getNavigation().moveTo(this.workPost.getX() + 0.5, this.workPost.getY(),
                            this.workPost.getZ() + 0.5, 1);
                }
                else{
                    KingdomBuildings.doWork(serverLevel, this);
                }
            }
        }

        Player leader = this.getLeader();

        if(leader != null && PlayerKingdoms.getKingdom(leader) != this.getKingdom()){
            this.setLeader(null);
        }
    }

    protected boolean shouldStopFighting(LivingEntity target, ServerLevel level){
        if(target instanceof Outlaw){
            return false;
        }
        if(!target.isAlive()){
            return true;
        }
        if(this.distanceToSqr(target) > 48 * 48){
            return true;
        }
        if(this.isAlliedTo(target)){
            return true;
        }
        if(target instanceof Player){
            if(this.isEnemyPlayer(target, level)){
                return false;
            }

            if(target == this.getLastHurtByMob()){
                return false;
            }

            Player leader = this.getLeader();

            if(leader != null && (target == leader.getLastHurtByMob() || target == leader.getLastHurtMob())){
                return false;
            }

            return true;
        }
        return false;
    }

    //hunt

    private boolean isEnemyPlayer(LivingEntity target, ServerLevel level){
        if(!(target instanceof Player player)){
            return false;
        }

        Kingdom playerKingdom = PlayerKingdoms.getKingdom(player);

        if(playerKingdom == null){
            return false;
        }

        return KingdomSavedData.get(level).isAtWar(this.getKingdom(), playerKingdom);
    }

    //Spawn

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnReason, @Nullable SpawnGroupData groupData) {
        KingdomSavedData data = KingdomSavedData.get(level.getLevel());

        Kingdom localKingdom = data.findKingdomAt(this.blockPosition());

        if(localKingdom != null){
            this.setKingdom(localKingdom);
        }

        this.setItemSlot(EquipmentSlot.MAINHAND, this.createWeapon());

        return super.finalizeSpawn(level, difficulty, spawnReason, groupData);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer){
        return false;
    }

    public String getTextureVariant(){
        return "";
    }

    //======WAR PARTY=======

    private String armyId = null;
    private BlockPos marchTarget = null;

    public String getArmyId(){
        return this.armyId;
    }

    public void setArmyId(String armyId){
        this.armyId = armyId;
    }

    public BlockPos getMarchTarget(){
        return this.marchTarget;
    }

    public void setMarchTarget(BlockPos marchTarget){
        this.marchTarget = marchTarget;
    }

    // ===== GARRISON =====

    private String garrisonOf = null;

    public boolean isGuardOf(Kingdom kingdom){
        return kingdom.name().equals(this.garrisonOf);
    }

    public void joinGarrison(Kingdom kingdom){
        this.garrisonOf = kingdom.name();
    }

    @Override
    public void die(DamageSource damageSource){
        super.die(damageSource);
        if(this.level() instanceof ServerLevel serverLevel){
            KingdomForts.onGuardDied(serverLevel, this);
        }
        if(this.garrisonOf != null && this.level() instanceof ServerLevel serverLevel){
            KingdomSavedData data = KingdomSavedData.get(serverLevel);
            Kingdom kingdom = Kingdom.fromName(this.garrisonOf);
            Garrison garrison = data.getGarrison(kingdom);
            if(garrison != null){
                boolean isArcher = this instanceof KingdomArcherEntity;
                data.setGarrison(kingdom, isArcher
                        ? garrison.withTroops(garrison.soldiers(), garrison.archers() - 1)
                        : garrison.withTroops(garrison.soldiers() - 1, garrison.archers()));
            }
        }
        if(this.campOf != 0 && this.level() instanceof ServerLevel serverLevel){
            KingdomSavedData data = KingdomSavedData.get(serverLevel);
            Camp camp = data.getCamp(this.campOf);
            if(camp != null){
                Garrison guards = camp.guards();
                boolean isArcher = this instanceof KingdomArcherEntity;
                data.updateCamp(camp.withGuards(isArcher
                        ? guards.withTroops(guards.soldiers(), guards.archers() - 1)
                        : guards.withTroops(guards.soldiers() - 1, guards.archers())));
            }
        }
    }

    // ===== CAMP GUARD =====

    private long campOf = 0;

    public boolean isGuardOfCamp(long campPos){
        return this.campOf != 0 && this.campOf == campPos;
    }

    public void joinCamp(long campOf){
        this.campOf = campOf;
    }

    protected boolean receivesUpgrades(){
        return true;
    }

    // ===== WORKPLACE =====

    private String workplace = null;
    private BlockPos workPost = null;

    public String getWorkplace(){
        return this.workplace;
    }

    public BlockPos getWorkPost(){
        return this.workPost;
    }

    public void joinWorkplace(String workplace, BlockPos post){
        this.workplace = workplace;
        this.workPost = post;
    }
}

package com.potato.kingdoms.kingdom_wars.entity.goal;

// Our soldier class
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
// Minecraft: any living thing
import net.minecraft.world.entity.LivingEntity;
// Minecraft: the base class for all AI goals
import net.minecraft.world.entity.ai.goal.Goal;
// Minecraft: the player
import net.minecraft.world.entity.player.Player;
// Java: a small set of options (for goal flags)
import java.util.EnumSet;

public class HelpLeaderGoal extends Goal {
    private final KingdomSoldierEntity soldier;
    private LivingEntity enemy;
    private int lastHurtByTime;
    private int lastAttackTime;

    public HelpLeaderGoal(KingdomSoldierEntity soldier){
        this.soldier = soldier;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse(){
        Player leader = this.soldier.getLeader();

        if(leader == null){
            return false;
        }

        if(leader.getLastHurtByMobTimestamp() != this.lastHurtByTime && this.isValidEnemy(leader.getLastHurtByMob())){
            this.enemy = leader.getLastHurtByMob();
            this.lastHurtByTime = leader.getLastHurtByMobTimestamp();
            return true;
        }

        if(leader.getLastHurtMobTimestamp() != this.lastAttackTime && this.isValidEnemy(leader.getLastHurtMob())){
            this.enemy = leader.getLastHurtMob();
            this.lastAttackTime = leader.getLastHurtMobTimestamp();
            return true;
        }

        return false;
    }

    private boolean isValidEnemy(LivingEntity entity){
        return entity != null
                && entity.isAlive()
                && entity != this.soldier
                && !this.soldier.isAlliedTo(entity);
    }

    @Override
    public void start(){
        this.soldier.setTarget(this.enemy);
    }

    @Override
    public boolean canContinueToUse(){
        return false;
    }
}

package com.potato.kingdoms.kingdom_wars.entity.goal;

// Our soldier class
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
// Minecraft: the base class for all AI goals
import net.minecraft.world.entity.ai.goal.Goal;
// Minecraft: the player
import net.minecraft.world.entity.player.Player;
// Java: a small set of options (for goal flags)
import java.util.EnumSet;

public class FollowLeaderGoal extends Goal {
    // Start following when farther than 6 blocks
    private static final double START_DISTANCE_SQR = 36.0;
    //Stop when within 3 blocks
    private static final double STOP_DISTANCE_SQR = 9.0;
    //Teleport if too far, 24 blocks
    private static final double TELEPORT_DISTANCE_SQR = 576.0;

    private final KingdomSoldierEntity soldier;
    private final double speed;
    private Player leader;
    private int repathTimer;

    public FollowLeaderGoal(KingdomSoldierEntity soldier, double speed){
        this.soldier = soldier;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse(){
        Player leader = this.soldier.getLeader();

        if(leader == null || !leader.isAlive() || leader.isSpectator()){
            return false;
        }

        if(this.soldier.getTarget() != null){
            return false;
        }

        if(this.soldier.distanceToSqr(leader) < START_DISTANCE_SQR){
            return false;
        }

        this.leader = leader;
        return true;
    }

    @Override
    public boolean canContinueToUse(){
        return this.leader.isAlive()
                && this.soldier.getTarget() == null
                && this.soldier.distanceToSqr(this.leader) > STOP_DISTANCE_SQR;
    }

    @Override
    public void start(){
        this.repathTimer = 0;
    }

    @Override
    public void stop(){
        this.soldier.getNavigation().stop();
        this.leader = null;
    }

    @Override
    public void tick(){
        this.soldier.getLookControl().setLookAt(this.leader, 10.0f, this.soldier.getMaxHeadXRot());

        if(--this.repathTimer <= 0){
            this.repathTimer = 10;

            if(this.soldier.distanceToSqr(this.leader) > TELEPORT_DISTANCE_SQR){
                this.soldier.teleportTo(this.leader.getX(), this.leader.getY(), this.leader.getZ());
                this.soldier.getNavigation().stop();
            }
            else{
                this.soldier.getNavigation().moveTo(this.leader, this.speed);
            }
        }
    }
}

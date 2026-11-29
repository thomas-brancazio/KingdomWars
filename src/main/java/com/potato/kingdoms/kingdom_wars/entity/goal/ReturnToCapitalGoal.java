package com.potato.kingdoms.kingdom_wars.entity.goal;

// Our soldier class (this goal works for soldiers and rulers)
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
// Our world data, to look up capitals
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomSavedData;
// Minecraft: a block position
import net.minecraft.core.BlockPos;
// Minecraft: the server-side world
import net.minecraft.server.level.ServerLevel;
// Minecraft: the base class for all AI goals
import net.minecraft.world.entity.ai.goal.Goal;
// Java: a small set of options (used for goal flags)
import java.util.EnumSet;

public class ReturnToCapitalGoal extends Goal {
    private final KingdomSoldierEntity mob;
    private final double speed;
    private final int maxDistance;
    private BlockPos capital;

    public ReturnToCapitalGoal(KingdomSoldierEntity mob, double speed, int maxDistance){
        this.mob = mob;
        this.speed = speed;
        this.maxDistance = maxDistance;

        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse(){
        if(!(this.mob.level() instanceof ServerLevel serverLevel)){
            return false;
        }

        this.capital = KingdomSavedData.get(serverLevel).getCapital(this.mob.getKingdom());

        if(this.capital == null){
            return false;
        }

        return this.mob.blockPosition().distSqr(this.capital) > (double) this.maxDistance;
    }

    @Override
    public void start(){
        this.mob.getNavigation().moveTo(
                this.capital.getX() + 0.5, this.capital.getY(), this.capital.getZ() + 0.5, this.speed
        );
    }

    @Override
    public boolean canContinueToUse(){
        return !this.mob.getNavigation().isDone();
    }

}

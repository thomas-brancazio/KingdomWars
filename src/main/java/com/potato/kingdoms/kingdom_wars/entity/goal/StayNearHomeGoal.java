package com.potato.kingdoms.kingdom_wars.entity.goal;

// Our subject class
import com.potato.kingdoms.kingdom_wars.entity.KingdomSubjectEntity;
// Minecraft: a block position
import net.minecraft.core.BlockPos;
// Minecraft: the base class for goals
import net.minecraft.world.entity.ai.goal.Goal;
// Java: goal flags
import java.util.EnumSet;

public class StayNearHomeGoal extends Goal {
    private final KingdomSubjectEntity subject;
    private final double speed;
    private final int maxDistance;

    public StayNearHomeGoal(KingdomSubjectEntity subject, double speed, int maxDistance){
        this.subject = subject;
        this.speed = speed;
        this.maxDistance = maxDistance;

        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse(){
        BlockPos home = this.subject.getHome();
        return home != null
                && this.subject.blockPosition().distSqr(home) > (double) this.maxDistance * this.maxDistance;
    }

    @Override
    public void start(){
        BlockPos home = this.subject.getHome();
        this.subject.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, speed);
    }

    @Override
    public boolean canContinueToUse(){
        return !this.subject.getNavigation().isDone();
    }
}

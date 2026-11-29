package com.potato.kingdoms.kingdom_wars.entity.goal;

// Our soldier class
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
// Minecraft: a block position
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import net.minecraft.core.BlockPos;
// Minecraft: the base class for goals
import net.minecraft.world.entity.ai.goal.Goal;
// Minecraft: ground height lookup
import net.minecraft.world.level.levelgen.Heightmap;
// Java: goal flags
import java.util.EnumSet;

public class MarchToTargetGoal extends Goal {
    private static final double ARRIVED_DISTANCE_SQR = 2.0 * 2.0;
    private static final double LEG_LENGTH = 16.0;

    private final KingdomSoldierEntity soldier;
    private final double speed;
    private int legTimer;

    public MarchToTargetGoal(KingdomSoldierEntity soldier, double speed){
        this.soldier = soldier;
        this.speed = speed;

        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse(){
        BlockPos target = this.soldier.getMarchTarget();
        return target != null
                && this.soldier.getTarget() == null
                && this.soldier.blockPosition().distSqr(target) > ARRIVED_DISTANCE_SQR;
    }

    @Override
    public void start(){
        this.legTimer = 0;
    }

    @Override
    public void stop(){
        this.soldier.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!this.soldier.getNavigation().isDone() && --this.legTimer > 0) {
            return;
        }

        this.legTimer = 60;

        BlockPos target = this.soldier.getMarchTarget();
        double dx = target.getX() + 0.5 - this.soldier.getX();
        double dz = target.getZ() + 0.5 - this.soldier.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);


        if (!this.walkLeg(dx, dz, distance, LEG_LENGTH)) {
            this.walkLeg(dx, dz, distance, 6.0);
        }
    }

    private boolean walkLeg(double dx, double dz, double distance, double length) {
        double step = Math.min(length, distance);
        int legX = (int) Math.floor(this.soldier.getX() + dx / distance * step);   // X, dx
        int legZ = (int) Math.floor(this.soldier.getZ() + dz / distance * step);   // Z, dz
        int legY = this.soldier.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, legX, legZ);
        return this.soldier.getNavigation().moveTo(legX + 0.5, legY, legZ + 0.5, this.speed);
    }
}

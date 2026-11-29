package com.potato.kingdoms.kingdom_wars.kingdom;

// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position
import net.minecraft.core.BlockPos;

public record WarParty(
        String id,
        String owner,
        String enemy,
        double x,
        double z,
        long target,
        int soldiers,
        int archers,
        int knights,
        boolean present
) {

    public static final Codec<WarParty> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(WarParty::id),
            Codec.STRING.fieldOf("owner").forGetter(WarParty::owner),
            Codec.STRING.fieldOf("enemy").forGetter(WarParty::enemy),
            Codec.DOUBLE.fieldOf("x").forGetter(WarParty::x),
            Codec.DOUBLE.fieldOf("z").forGetter(WarParty::z),
            Codec.LONG.fieldOf("target").forGetter(WarParty::target),
            Codec.INT.fieldOf("soldiers").forGetter(WarParty::soldiers),
            Codec.INT.fieldOf("archers").forGetter(WarParty::archers),
            Codec.INT.optionalFieldOf("knights", 0).forGetter(WarParty::knights),
            Codec.BOOL.fieldOf("present").forGetter(WarParty::present)
    ).apply(instance, WarParty::new));

    public Kingdom ownerKingdom(){
        return Kingdom.fromName(this.owner);
    }

    public Kingdom enemyKingdom(){
        return Kingdom.fromName(this.enemy);
    }

    public BlockPos targetPos(){
        return BlockPos.of(this.target);
    }

    public int size(){
        return this.soldiers + this.archers + this.knights;
    }

    public double strength(){
        return this.soldiers * 2.0 + this.archers * 1.5 + this.knights * 5.0;
    }

    //===== "WITH" METHODS

    public WarParty withPosition(double newX, double newZ){
        return new WarParty(this.id, this.owner, this.enemy, newX, newZ, this.target, this.soldiers, this.archers, this.knights,this.present);
    }

    public WarParty withTroops(int newSoldiers, int newArchers){
        return new WarParty(this.id, this.owner, this.enemy, this.x, this.z, this.target, newSoldiers, newArchers, this.knights,this.present);
    }

    public WarParty withKnights(int newKnights){
        return new WarParty(this.id, this.owner, this.enemy, this.x, this.z, this.target,
                this.soldiers, this.archers, newKnights, this.present);
    }

    public WarParty withPresent(boolean newPresent){
        return new WarParty(this.id, this.owner, this.enemy, this.x, this.z, this.target, this.soldiers, this.archers, this.knights,newPresent);
    }

    public WarParty withLosses(int losses){
        int lostSoldiers = Math.min(losses, this.soldiers);
        int lostArchers = Math.min(losses - lostSoldiers, this.archers);
        int lostKnights = Math.min(losses - lostSoldiers - lostArchers, this.knights);
        return new WarParty(this.id, this.owner, this.enemy, this.x, this.z, this.target,
                this.soldiers - lostSoldiers, this.archers - lostArchers, this.knights - lostKnights, this.present);
    }

    public WarParty withTarget(long newTarget){
        return new WarParty(this.id, this.owner, this.enemy, this.x, this.z, newTarget, this.soldiers, this.archers, this.knights ,this.present);
    }

}

package com.potato.kingdoms.kingdom_wars.kingdom.ruin;

// Our Kingdom enum
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Fort types, to tell fort ruins apart
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortType;
// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position
import net.minecraft.core.BlockPos;

public record Ruin(String kind, String owner, long pos, long pathTo, long burnedAt, boolean scorched, boolean repairing) {
    public static final String CAMP = "CAMP";

    public static final Codec<Ruin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("kind").forGetter(Ruin::kind),
            Codec.STRING.fieldOf("owner").forGetter(Ruin::owner),
            Codec.LONG.fieldOf("pos").forGetter(Ruin::pos),
            Codec.LONG.fieldOf("path_to").forGetter(Ruin::pathTo),
            Codec.LONG.fieldOf("burnedAt").forGetter(Ruin::burnedAt),
            Codec.BOOL.fieldOf("scorched").forGetter(Ruin::scorched),
            Codec.BOOL.fieldOf("repairing").forGetter(Ruin::repairing)
    ).apply(instance, Ruin::new));

    public Kingdom ownerKingdom(){
        return Kingdom.fromName(this.owner);
    }

    public BlockPos center(){
        return BlockPos.of(this.pos);
    }

    public boolean isCamp() {
        return CAMP.equals(this.kind);
    }

    public boolean isFort(){
        return this.kind.equals(FortType.WATCHTOWER.name()) || this.kind.equals(FortType.OUTPOST.name());
    }

    public Ruin asScorched(){
        return new Ruin(this.kind, this.owner, this.pos, this.pathTo, this.burnedAt, true, this.repairing);
    }

    public Ruin asRepairing(){
        return new Ruin(this.kind, this.owner, this.pos, this.pathTo, this.burnedAt, this.scorched, true);
    }

    public Ruin withOwner(Kingdom newOwner){
        return new Ruin(this.kind, newOwner.name(), this.pos, this.pathTo, this.burnedAt, this.scorched, this.repairing);
    }
}

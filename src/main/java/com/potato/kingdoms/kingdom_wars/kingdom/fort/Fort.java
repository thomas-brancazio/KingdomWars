package com.potato.kingdoms.kingdom_wars.kingdom.fort;

// Our Kingdom enum lives one package up, so it needs an import now
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position, and the four compass directions
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public record Fort(String owner, String type, long pos, long pathTo, boolean built, int soldiers, int archers) {
    public static final Codec<Fort> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("owner").forGetter(Fort::owner),
            Codec.STRING.fieldOf("type").forGetter(Fort::type),
            Codec.LONG.fieldOf("pos").forGetter(Fort::pos),
            Codec.LONG.fieldOf("pathTo").forGetter(Fort::pathTo),
            Codec.BOOL.fieldOf("built").forGetter(Fort::built),
            Codec.INT.fieldOf("soldiers").forGetter(Fort::soldiers),
            Codec.INT.fieldOf("archers").forGetter(Fort::archers)
    ).apply(instance, Fort::new));

    public Kingdom ownerKingdom(){
        return Kingdom.fromName(this.owner);
    }

    public FortType fortType(){
        return FortType.valueOf(this.type);
    }

    public BlockPos center(){
        return BlockPos.of(this.pos);
    }

    public BlockPos pathEnd(){
        return BlockPos.of(this.pathTo);
    }

    public Direction facing(){
        int dx = pathEnd().getX() - center().getX();
        int dz = pathEnd().getZ() - center().getZ();

        if(Math.abs(dx) > Math.abs(dz)){
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public Fort asBuilt(int y){
        long builtPos = new BlockPos(center().getX(), y, center().getZ()).asLong();
        return new Fort(this.owner, this.type, builtPos, this.pathTo, true, this.soldiers, this.archers);
    }

    public Fort withGuards(int newSoldiers, int newArchers){
        return new Fort(this.owner, this.type, this.pos, this.pathTo, this.built, newSoldiers, newArchers);
    }
}



package com.potato.kingdoms.kingdom_wars.kingdom;

// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position
import net.minecraft.core.BlockPos;

public record Camp(String owner, long pos, boolean built, Garrison guards) {
    public static final Codec<Camp> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("owner").forGetter(Camp::owner),
            Codec.LONG.fieldOf("pos").forGetter(Camp::pos),
            Codec.BOOL.fieldOf("built").forGetter(Camp::built),
            Garrison.CODEC.optionalFieldOf("guards", Garrison.EMPTY).forGetter(Camp::guards)
    ).apply(instance, Camp::new));

    public Kingdom ownerKingdom(){
        return Kingdom.fromName(this.owner);
    }

    public BlockPos center(){
        return BlockPos.of(this.pos);
    }

    public Camp withGuards(Garrison newGuards){
        return new Camp(this.owner, this.pos, this.built, newGuards);
    }
}

package com.potato.kingdoms.kingdom_wars.kingdom;

// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position
import net.minecraft.core.BlockPos;

public record Ruin(long pos, boolean burned) {
    public static final Codec<Ruin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("pos").forGetter(Ruin::pos),
            Codec.BOOL.fieldOf("burned").forGetter(Ruin::burned)
    ).apply(instance, Ruin::new));

    public BlockPos center(){
        return BlockPos.of(this.pos);
    }
}

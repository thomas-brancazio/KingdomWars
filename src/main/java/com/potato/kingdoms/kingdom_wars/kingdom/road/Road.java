package com.potato.kingdoms.kingdom_wars.kingdom.road;

// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import net.minecraft.core.BlockPos;

public record Road(String owner, long from, long to, long paved) {
    public static final Codec<Road> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("owner").forGetter(Road::owner),
            Codec.LONG.fieldOf("form").forGetter(Road::from),
            Codec.LONG.fieldOf("to").forGetter(Road::to),
            Codec.LONG.fieldOf("paved").forGetter(Road::paved)
    ).apply(instance, Road::new));

    public static final int SECTION_LENGTH = 16;
    public static final int MAX_SECTIONS = 64;

    public BlockPos fromPos(){
        return BlockPos.of(this.from);
    }

    public BlockPos toPos(){
        return BlockPos.of(this.to);
    }

    public boolean connects(BlockPos a, BlockPos b){
        long x = a.asLong();
        long y = b.asLong();
        return (this.from == x && this.to == y || this.from == y && this.to == x);
    }

    public boolean isPaved(int section){
        return((this.paved >> section) & 1L) == 1L;
    }

    public Road withPaved(int section){
        return new Road(this.owner, this.from, this.to, this.paved | (1L << section));
    }

    public Road withOwner(Kingdom newOwner){
        return new Road(newOwner.name(), this.from, this.to, this.paved);
    }
}

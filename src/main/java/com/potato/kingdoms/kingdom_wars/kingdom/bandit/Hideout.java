package com.potato.kingdoms.kingdom_wars.kingdom.bandit;

// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position
import net.minecraft.core.BlockPos;


public record Hideout(long pos, boolean built, int cutthroats, int archers, boolean chief) {

    public static final Codec<Hideout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("pos").forGetter(Hideout::pos),
            Codec.BOOL.fieldOf("built").forGetter(Hideout::built),
            Codec.INT.fieldOf("cutthroats").forGetter(Hideout::cutthroats),
            Codec.INT.fieldOf("archers").forGetter(Hideout::archers),
            Codec.BOOL.fieldOf("chief").forGetter(Hideout::chief)
    ).apply(instance, Hideout::new));

    public BlockPos center(){
        return BlockPos.of(this.pos);
    }

    public Hideout asBuilt(int y){
        long builtPos = new BlockPos(center().getX(), y, center().getZ()).asLong();
        return new Hideout(builtPos, true, this.cutthroats, this.archers, this.chief);
    }

    public Hideout withBand(int newCutthroats, int newArchers, boolean newChief){
        return new Hideout(this.pos, this.built, newCutthroats, newArchers, newChief);
    }

    public boolean isEmpty(){
        return this.cutthroats <= 0 && this.archers <= 0 && !this.chief;
    }

}

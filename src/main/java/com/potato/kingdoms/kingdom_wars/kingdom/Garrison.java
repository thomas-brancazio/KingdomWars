package com.potato.kingdoms.kingdom_wars.kingdom;

// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record Garrison(int soldiers, int archers) {
    public static final Codec<Garrison> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("soldiers").forGetter(Garrison::soldiers),
            Codec.INT.fieldOf("archers").forGetter(Garrison::archers)
    ).apply(instance, Garrison::new));

    public static final Garrison EMPTY = new Garrison(0, 0);

    public int size(){
        return this.soldiers + this.archers;
    }

    public double strength(){
        return this.soldiers * 2.0 + this.archers * 1.5;
    }

    public Garrison withTroops(int newSoldiers, int newArchers){
        return new Garrison(Math.max(0, newSoldiers), Math.max(0, newArchers));
    }
}

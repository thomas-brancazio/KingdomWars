package com.potato.kingdoms.kingdom_wars.kingdom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record UpgradeState(int level, int built, long site) {

    public static final Codec<UpgradeState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("level").forGetter(UpgradeState::level),
            Codec.INT.optionalFieldOf("built", 0).forGetter(UpgradeState::built),
            Codec.LONG.optionalFieldOf("state", 0L).forGetter(UpgradeState::site)
    ).apply(instance, UpgradeState::new));

    public static final UpgradeState NONE = new UpgradeState(0, 0, 0L);

    public UpgradeState withLevel(int newLevel) {
        return new UpgradeState(newLevel, this.built, this.site);
    }

    public UpgradeState withBuilt(int newBuilt) {
        return new UpgradeState(this.level, newBuilt, this.site);
    }

    public UpgradeState withSite(long newSite) {return new UpgradeState(this.level, this.built, newSite); };
}

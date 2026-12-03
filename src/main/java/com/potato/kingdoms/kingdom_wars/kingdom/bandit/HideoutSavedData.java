package com.potato.kingdoms.kingdom_wars.kingdom.bandit;

// Our main class
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
// Java collections
import java.util.*;

public class HideoutSavedData extends SavedData {
    private static final Codec<HideoutSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Hideout.CODEC.listOf()
                    .optionalFieldOf("hideouts", List.of())
                    .forGetter(data -> new ArrayList<>(data.hideouts.values()))
    ).apply(instance, HideoutSavedData::new));

    public static final SavedDataType<HideoutSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "hideouts"),
            HideoutSavedData::new,
            CODEC,
            null);

    private final Map<Long, Hideout> hideouts;

    public HideoutSavedData(){
        this.hideouts = new LinkedHashMap<>();
    }

    private HideoutSavedData(List<Hideout> loaded) {
        this.hideouts = new LinkedHashMap<>();
        for (Hideout hideout : loaded) {
            this.hideouts.put(hideout.pos(), hideout);
        }
    }

    public static HideoutSavedData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Hideout> getHideouts() {
        return new ArrayList<>(this.hideouts.values());
    }

    public Hideout getHideout(long pos){
        return this.hideouts.get(pos);
    }

    public void updateHideout(Hideout hideout){
        this.hideouts.put(hideout.pos(), hideout);
        this.setDirty();
    }

    public void removeHideout(Hideout hideout){
        if(this.hideouts.remove(hideout.pos()) != null){
            this.setDirty();
        }
    }
}

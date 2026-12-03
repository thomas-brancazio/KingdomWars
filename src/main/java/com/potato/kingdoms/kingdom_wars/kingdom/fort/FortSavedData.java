package com.potato.kingdoms.kingdom_wars.kingdom.fort;

// Our main class, for the mod ID
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our Kingdom enum (one package up)
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a "namespace:path" name
import net.minecraft.resources.Identifier;
// Minecraft: the server-side world
import net.minecraft.server.level.ServerLevel;
// Minecraft: saved data, and its description
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
// Java collections
import java.util.*;

public class FortSavedData extends SavedData {
    private static final Codec<FortSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Fort.CODEC.listOf()
                    .optionalFieldOf("forts", List.of())
                    .forGetter(data -> new ArrayList<>(data.forts.values()))
    ).apply(instance, FortSavedData::new));

    public static SavedDataType<FortSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "forts"),
            FortSavedData::new,
            CODEC,
            null);

    private final Map<Long, Fort> forts;

    public FortSavedData(){
        this.forts = new LinkedHashMap<>();
    }

    public FortSavedData(List<Fort> loaded){
        this.forts = new LinkedHashMap<>();
        for(Fort fort : loaded){
            this.forts.put(fort.pos(), fort);
        }
    }

    public static FortSavedData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Fort> getForts(){
        return new ArrayList<>(this.forts.values());
    }

    public List<Fort> getFortsOf(Kingdom kingdom){
        List<Fort> owned = new ArrayList<>();
        for(Fort fort : this.forts.values()){
            if(fort.owner().equals(kingdom.name())){
                owned.add(fort);
            }
        }
        return owned;
    }

    public int countOf(Kingdom kingdom, FortType type){
        int count = 0;
        for(Fort fort : getFortsOf(kingdom)){
            if(fort.fortType() == type){
                count++;
            }
        }
        return count;
    }

    public Fort getFort(long pos){
        return this.forts.get(pos);
    }

    public void updateFort(Fort fort){
        this.forts.put(fort.pos(), fort);
        this.setDirty();
    }

    public void removeFort(Fort fort){
        if(this.forts.remove(fort.pos()) != null){
            this.setDirty();
        }
    }

    public void transferForts(Kingdom from, Kingdom to) {
        for (Fort fort : getForts()) {
            if (fort.owner().equals(from.name())) {
                updateFort(new Fort(to.name(), fort.type(), fort.pos(), fort.pathTo(), fort.built(),
                        fort.soldiers(), fort.archers()));
            }
        }
    }
}

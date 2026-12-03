package com.potato.kingdoms.kingdom_wars.kingdom.ruin;

// Our main class, for the mod ID
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our Kingdom enum
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: names, the server-side world, saved data
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
// Java collections
import java.util.*;

public class RuinSavedData extends SavedData {
    private static final Codec<RuinSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Ruin.CODEC.listOf()
                    .optionalFieldOf("ruins", List.of())
                    .forGetter(data -> new ArrayList<>(data.ruins.values()))
    ).apply(instance, RuinSavedData::new));

    public static final SavedDataType<RuinSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "ruins"),
            RuinSavedData::new,
            CODEC,
            null);

    private final Map<Long, Ruin> ruins;

    public RuinSavedData(){
        this.ruins = new LinkedHashMap<>();
    }

    public RuinSavedData(List<Ruin> loaded){
        this.ruins = new LinkedHashMap<>();
        for(Ruin ruin : loaded){
            this.ruins.put(ruin.pos(), ruin);
        }
    }

    public static RuinSavedData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Ruin> getRuins(){
        return new ArrayList<>(this.ruins.values());
    }

    public Ruin findRuin(String kind, Kingdom owner){
        for(Ruin ruin : this.ruins.values()){
            if(ruin.kind().equals(kind) && ruin.owner().equals(owner.name())){
                return ruin;
            }
        }
        return null;
    }

    public void updateRuin(Ruin ruin){
        this.ruins.put(ruin.pos(), ruin);
        this.setDirty();
    }

    public void removeRuin(Ruin ruin){
        if(this.ruins.remove(ruin.pos()) != null){
            this.setDirty();
        }
    }

    public void transferFortRuins(Kingdom from, Kingdom to){
        for(Ruin ruin : getRuins()){
            if(ruin.owner().equals(from.name()) && ruin.isFort()){
                updateRuin(ruin.withOwner(to));
            }
        }
    }
}

package com.potato.kingdoms.kingdom_wars.kingdom.road;

import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Mojang's Codec system
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
// Java
import java.util.ArrayList;
import java.util.List;

public class RoadSavedData extends SavedData {
    private static final Codec<RoadSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Road.CODEC.listOf()
                    .optionalFieldOf("roads", List.of())
                    .forGetter(data -> new ArrayList<>(data.roads))
    ).apply(instance, RoadSavedData::new));

    public static final SavedDataType<RoadSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "roads"),
            RoadSavedData::new,
            CODEC,
            null);

    private final List<Road> roads;

    public RoadSavedData(){
        this.roads = new ArrayList<>();
    }

    public RoadSavedData(List<Road> loadedRoads){
        this.roads = new ArrayList<>(loadedRoads);
    }

    public static RoadSavedData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Road> getRoads(){
        return new ArrayList<>(this.roads);
    }

    public boolean hasRoad(BlockPos a, BlockPos b){
        for(Road road : this.roads){
            if(road.connects(a, b)){
                return true;
            }
        }
        return false;
    }

    public void addRoad(Road road){
        this.roads.add(road);
        this.setDirty();
    }

    public void updateRoad(Road road){
        for(int i = 0; i < this.roads.size(); i++){
            if(this.roads.get(i).connects(road.fromPos(), road.toPos())){
                this.roads.set(i, road);
                this.setDirty();
                return;
            }
        }
    }

    public void resetPaving(){
        for(int i = 0; i < this.roads.size(); i++){
            Road road = this.roads.get(i);
            this.roads.set(i, new Road(road.owner(), road.from(), road.to(), 0L));
        }
        this.setDirty();
    }

    public int transferRoads(Kingdom from, Kingdom to){
        int count = 0;
        for (Road road : getRoads()) {
            if (road.owner().equals(from.name())) {
                updateRoad(road.withOwner(to));
                count++;
            }
        }
        return count;
    }

}

package com.potato.kingdoms.kingdom_wars.kingdom;

public enum Upgrade {
    SMITHY("Smithy", "better armor, and diamond swords at level 3", 50, "smithy"),
    TRAINING("Training Grounds", "tougher, harder-hitting soldiers", 50, "training"),
    WALLS("Stone Walls", "the castle holds out longer in sieges", 60, null);

    public static final int MAX_LEVEL = 3;

    private final String displayName;
    private final String description;
    private final int baseCost;
    private final String building;

    Upgrade(String displayName, String description, int baseCost, String building){
        this.displayName = displayName;
        this.description = description;
        this.baseCost = baseCost;
        this.building = building;
    }

    public String getDisplayName(){
        return this.displayName;
    }

    public String getDescription(){
        return this.description;
    }

    public int costOf(int level){
        return this.baseCost * level;
    }

    public String buildingFor(int level){
        return this.building == null ? null : this.building + "_" + level;
    }

    public static Upgrade fromName(String name){
        for(Upgrade upgrade : values()){
            if(upgrade.name().equals(name)){
                return upgrade;
            }
        }
        return null;
    }
}

package com.potato.kingdoms.kingdom_wars.kingdom;

public enum TaxLevel {
    LOW("Low", 0.5, 15),
    NORMAL("Normal", 1.0, 0),
    HIGH("High", 1.5, -25);

    private final String displayName;
    private final double multiplier;
    private final int happinessChange;

    TaxLevel(String displayName, double multiplier, int happinessChange){
        this.displayName = displayName;
        this.multiplier = multiplier;
        this.happinessChange = happinessChange;
    }

    public String getDisplayName(){
        return this.displayName;
    }

    public double getMultiplier() {
        return multiplier;
    }

    public int getHappinessChange() {
        return happinessChange;
    }

    public static TaxLevel fromName(String name){
        for(TaxLevel level : values()){
            if(level.name().equals(name)){
                return level;
            }
        }
        return NORMAL;
    }
}

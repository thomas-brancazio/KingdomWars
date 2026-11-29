package com.potato.kingdoms.kingdom_wars.kingdom;

public enum LocalEvent {
    GOOD_HARVEST("Good harvest", 8, 3, false),
    MARKET_FAIR("Market fair", 5, 2, false),
    BAD_HARVEST("Bad harvest", -10, 3, false),
    SICKNESS("Sickness", -12, 3, false),
    BANDITS("Bandits on the roads", -15, 2, true),
    AGITATORS("Rebel agitators", -20, 2, true);

    private final String displayName;
    private final int mood;
    private final int days;
    private final boolean remoteOnly;

    LocalEvent(String displayName, int mood, int days, boolean remoteOnly){
        this.displayName = displayName;
        this.mood = mood;
        this.days = days;
        this.remoteOnly = remoteOnly;
    }

    public String getDisplayName(){
        return this.displayName;
    }

    public int getMood(){
        return this.mood;
    }

    public int getDays(){
        return this.days;
    }

    public boolean isRemoteOnly(){
        return this.remoteOnly;
    }

    public boolean isGood(){
        return this.mood > 0;
    }
}

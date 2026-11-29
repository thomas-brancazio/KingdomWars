package com.potato.kingdoms.kingdom_wars.kingdom.fort;

public enum FortType {
    WATCHTOWER("watchtower", 9, 40, 0, 2, 96),
    OUTPOST("outpost", 15, 80, 3, 1, 64);

    private final String file;
    private final int size;
    private final int cost;
    private final int soldiers;
    private final int archers;
    private final int sight;

    FortType(String file, int size, int cost, int soldiers, int archers, int sight){
        this.file = file;
        this.size = size;
        this.cost = cost;
        this.soldiers = soldiers;
        this.archers = archers;
        this.sight = sight;
    }

    public String file(){
        return this.file;
    }

    public int size(){
        return this.size();
    }

    public int cost(){
        return this.cost;
    }

    public int soldiers(){
        return this.soldiers;
    }

    public int archers(){
        return this.archers;
    }

    public int sight(){
        return this.sight;
    }
}

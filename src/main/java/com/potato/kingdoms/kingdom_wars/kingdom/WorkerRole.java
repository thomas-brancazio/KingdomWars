package com.potato.kingdoms.kingdom_wars.kingdom;

public enum WorkerRole {
    SMITH,
    GUARD,
    TRAINEE;

    public int countAt(Upgrade upgrade, int level){
        return switch (upgrade){
            case SMITHY -> switch (this) {
                case SMITH -> level;
                case GUARD -> level - 1;
                case TRAINEE -> 0;
            };
            case TRAINING -> switch (this){
                case TRAINEE -> level * 2;
                case GUARD -> level == 3 ? 1 : 0;
                case SMITH -> 0;
            };
            case WALLS -> 0;
        };
    }
}

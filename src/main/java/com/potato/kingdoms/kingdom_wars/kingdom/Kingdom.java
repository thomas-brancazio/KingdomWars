package com.potato.kingdoms.kingdom_wars.kingdom;

import net.minecraft.ChatFormatting;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

public enum Kingdom {
    VALORIA("Valoria", ChatFormatting.RED, "King"),
    ELDORIA("Eldoria", ChatFormatting.BLUE, "Queen"),
    THORNWALD("Thornwald", ChatFormatting.GREEN, "King"),

    REBELS("Rebel", ChatFormatting.DARK_GRAY, "Rebel Lord");

    private final String displayName;
    private final ChatFormatting color;
    private final String rulerTitle;

    Kingdom(String displayName, ChatFormatting color, String rulerTitle){
        this.displayName = displayName;
        this.color = color;
        this.rulerTitle = rulerTitle;
    }

    public String getDisplayName(){
        return this.displayName;
    }

    public ChatFormatting getColor(){
        return this.color;
    }

    public boolean isRebels(){
        return this == REBELS;
    }

    public static List<Kingdom> realms(){
        List<Kingdom> list = new ArrayList<>();
        for(Kingdom kingdom : values()){
            if(!kingdom.isRebels()){
                list.add(kingdom);
            }
        }
        return list;
    }

    public static Kingdom random(RandomSource random){
        List<Kingdom> all = realms();
        return all.get(random.nextInt(all.size()));
    }

    public static Kingdom fromName(String name){
        for(Kingdom kingdom : values()){
            if(kingdom.name().equals(name)){
                return kingdom;
            }
        }
        return VALORIA;
    }

    public static Kingdom byId(int id){
        Kingdom[] all = values();

        if(id >= 0 && id < all.length){
            return all[id];
        }

        return VALORIA;
    }

    public String getRulerTitle(){
        return this.rulerTitle;
    }
}

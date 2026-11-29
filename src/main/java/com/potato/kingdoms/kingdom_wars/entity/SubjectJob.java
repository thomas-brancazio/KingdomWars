package com.potato.kingdoms.kingdom_wars.entity;

// Minecraft: random numbers
import net.minecraft.util.RandomSource;
// Minecraft: an item in a slot
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
// Minecraft: all vanilla item types
import net.minecraft.world.item.Items;

public enum SubjectJob {
    FARMER("Farmer", 1),
    SMITH("Smith", 4),
    MERCHANT("Merchant", 3);

    private final String displayName;
    private final int price;

    SubjectJob(String displayName, int price){
        this.displayName = displayName;
        this.price = price;
    }

    public String getDisplayName(){
        return this.displayName;
    }

    public int getPrice(){
        return this.price;
    }

    public ItemStack createGoods(RandomSource random){
        return switch(this){
          case FARMER -> switch(random.nextInt(4)){
            case 0 -> new ItemStack(Items.BREAD, 4);
            case 1 -> new ItemStack(Items.BAKED_POTATO, 6);
            case 2 -> new ItemStack(Items.APPLE, 4);
            default -> new ItemStack(Items.CARROT, 8);
          };
          case SMITH -> switch(random.nextInt(4)){
            case 0 -> new ItemStack(Items.IRON_SWORD);
            case 1 -> new ItemStack(Items.IRON_CHESTPLATE);
            case 2 -> new ItemStack(Items.SHIELD);
            default -> new ItemStack(Items.IRON_INGOT, 4);
          };
          case MERCHANT -> switch(random.nextInt(4)){
            case 0 -> new ItemStack(Items.EMERALD, 2);
            case 1 -> new ItemStack(Items.ARROW, 16);
            case 2 -> new ItemStack(Items.LANTERN, 2);
            default -> new ItemStack(Items.ENDER_PEARL);
          };
        };
    }

    public ItemStack createTool(){
        return switch(this){
            case FARMER -> new ItemStack(Items.IRON_HOE);
            case SMITH -> new ItemStack(Items.IRON_AXE);
            case MERCHANT -> new ItemStack(Items.BOOK);
        };
    }

    public static SubjectJob random(RandomSource random){
        SubjectJob[] all = values();
        return all[random.nextInt(all.length)];
    }

    public static SubjectJob fromName(String name){
        for(SubjectJob job : values()){
            if(job.name().equals(name)){
                return job;
            }
        }

        return FARMER;
    }

    public static SubjectJob byId(int id){
        SubjectJob[] all = values();
        return (id >= 0 && id < all.length) ? all[id] : FARMER;
    }
}

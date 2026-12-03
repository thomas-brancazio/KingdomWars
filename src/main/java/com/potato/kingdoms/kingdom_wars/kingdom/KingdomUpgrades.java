package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class and entities
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
// Minecraft
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
// Java
import java.util.ArrayList;
import java.util.List;

public class KingdomUpgrades {
    private static final double ARMOR_PER_SMITHY = 2.0;
    private static final double HEALTH_PER_TRAINING = 6.0;
    private static final double DAMAGE_PER_TRAINING = 1.0;
    private static final double POWER_PER_LEVEL = 0.08;

    private static final double BASE_WALL_BONUS = 1.2;
    private static final double WALL_BONUS_PER_LEVEL = 0.2;

    private static final int SAVINGS = 80;

    private static final Identifier ARMOR_BONUS = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "smithy_armor");
    private static final Identifier HEALTH_BONUS = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "training_health");
    private static final Identifier DAMAGE_BONUS = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "training_damage");

    // ===== BUYING =====

    public static boolean buy(ServerLevel level, KingdomSavedData data, Kingdom kingdom, Upgrade upgrade){
        int next = data.getUpgradeLevel(kingdom, upgrade) + 1;
        if(next > Upgrade.MAX_LEVEL){
            return false;
        }
        if(!data.trySpendGold(kingdom, upgrade.costOf(next))){
            return false;
        }
        data.setUpgradeLevel(kingdom, upgrade, next);
        KingdomArmies.announce(level, Component.literal("🔨 " + kingdom.getDisplayName() + " has built "
                + upgrade.getDisplayName() + " (level " + next + ")!").withStyle(kingdom.getColor()));
        return true;
    }

    public static void buyUpgrades(ServerLevel level, KingdomSavedData data){
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null || data.isThroneEmpty(kingdom) || data.getPlayerRuler(kingdom) != null){
                continue;
            }
            Upgrade choice = chooseUpgrade(data, kingdom, level.getRandom());
            if(choice == null){
                continue;
            }
            int cost = choice.costOf(data.getUpgradeLevel(kingdom, choice) + 1);
            if(data.getGold(kingdom) < cost + SAVINGS){
                continue;
            }
            buy(level, data, kingdom, choice);
        }
    }

    private static Upgrade chooseUpgrade(KingdomSavedData data, Kingdom kingdom, RandomSource random){
        List<Upgrade> lowest = new ArrayList<>();
        int lowestLevel = Upgrade.MAX_LEVEL;
        for(Upgrade upgrade : Upgrade.values()){
            int current = data.getUpgradeLevel(kingdom, upgrade);
            if(current < lowestLevel){
                lowestLevel = current;
                lowest.clear();
            }
            if(current == lowestLevel && current < Upgrade.MAX_LEVEL){
                lowest.add(upgrade);
            }
        }
        if(lowest.isEmpty()){
            return null;
        }
        return lowest.get(random.nextInt(lowest.size()));
    }

    // ===== SOLDIERS IN PERSON =====

    public static void applyTo(KingdomSoldierEntity soldier, KingdomSavedData data){
        Kingdom kingdom = soldier.getKingdom();
        int smithy = workingLevel(data, kingdom, Upgrade.SMITHY);
        int training = workingLevel(data, kingdom, Upgrade.TRAINING);

        if(KingdomRuins.isRuined(kingdom, Upgrade.SMITHY)){
            smithy = 0;
        }
        if(KingdomRuins.isRuined(kingdom, Upgrade.TRAINING)){
            training = 0;
        }

        setBonus(soldier, Attributes.ARMOR, ARMOR_BONUS, smithy * ARMOR_PER_SMITHY);
        setBonus(soldier, Attributes.ATTACK_DAMAGE, DAMAGE_BONUS, training * DAMAGE_PER_TRAINING);

        float oldMax = soldier.getMaxHealth();
        setBonus(soldier, Attributes.MAX_HEALTH, HEALTH_BONUS, training * HEALTH_PER_TRAINING);
        float gained = soldier.getMaxHealth() - oldMax;
        if(gained > 0){
            soldier.heal(gained);
        }

        if(smithy >= Upgrade.MAX_LEVEL && soldier.getMainHandItem().is(Items.IRON_SWORD)){
            soldier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        }
    }

    private static void setBonus(LivingEntity mob, Holder<Attribute> attribute, Identifier id, double amount){
        AttributeInstance instance = mob.getAttribute(attribute);
        if(instance == null){
            return;
        }
        if(amount <= 0){
            instance.removeModifier(id);
            return;
        }
        instance.addOrReplacePermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    public static double power(KingdomSavedData data, Kingdom kingdom){
        int levels = workingLevel(data, kingdom, Upgrade.SMITHY) + workingLevel(data, kingdom, Upgrade.TRAINING);
        return 1.0 + levels * POWER_PER_LEVEL;
    }

    // ===== ARMIES ON PAPER =====

    public static double wallBonus(KingdomSavedData data, Kingdom kingdom){
        return BASE_WALL_BONUS + data.getUpgradeLevel(kingdom, Upgrade.WALLS) * WALL_BONUS_PER_LEVEL;
    }

    public static int workingLevel(KingdomSavedData data, Kingdom kingdom, Upgrade upgrade){
        if(KingdomRuins.isRuined(kingdom, upgrade)){
            return 0;
        }
        return data.getUpgradeLevel(kingdom, upgrade);
    }
}

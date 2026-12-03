package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class and entities
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
// Minecraft
import com.potato.kingdoms.kingdom_wars.kingdom.bandit.KingdomBandits;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
// NeoForge
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
// Java
import java.util.*;

import com.potato.kingdoms.kingdom_wars.kingdom.fort.KingdomForts;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomLoyalty {
    public static final int CALM_HAPPINESS = 60;
    private static final int WAR_MOOD = -20;
    private static final int EMPTY_THRONE_MOOD = -15;
    private static final double NEAR_CAPITAL = 200;
    private static final int MAX_REMOTE_PENALTY = 20;
    private static final int COMFORTABLE_VILLAGES = 6;
    private static final int MAX_STRETCH_PENALTY = 10;
    private static final double REBEL_INFLUENCE = 200;
    private static final int DRIFT_PER_DAY = 5;

    private static final int REBEL_THRESHOLD = 15;
    private static final float REBEL_CHANCE = 0.5f;
    private static final int RESTLESS_THRESHOLD = 30;
    private static final int REBEL_SOLDIERS = 6;
    private static final int REBEL_ARCHERS = 4;

    private static final int MAX_STRIKES = 3;
    private static final long STRIKE_MEMORY = 1200;
    private static final Map<UUID, Integer> STRIKES = new HashMap<>();
    private static final Map<UUID, Long> LAST_STRIKE = new HashMap<>();

    private static final float EVENT_CHANCE = 0.10f;
    private static final float REMOTE_EVENT_CHANCE = 0.20f;
    private static final double REMOTE_RANGE = 300;

    public record MoodFactor(String reason, int amount){}

    public static void dailyUpdate(ServerLevel level, KingdomSavedData data){
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null){
                continue;
            }
            for(BlockPos village : data.getVillagesOf(kingdom)){
                updateEvent(level, data, kingdom, village);
                int settle = restingPoint(data, kingdom, village);
                int before = data.getHappiness(village);
                int step = Math.clamp(settle - before, -DRIFT_PER_DAY, DRIFT_PER_DAY);
                data.changeHappiness(village, step);
                int after = data.getHappiness(village);

                if(before > RESTLESS_THRESHOLD && after <= RESTLESS_THRESHOLD){
                    tellKingdom(level, kingdom, Component.literal("The village at " + village.getX() + ", "
                                    + village.getZ() + " grows restless (" + after + " happiness).")
                            .withStyle(ChatFormatting.GOLD));
                }

                if(after <= REBEL_THRESHOLD && level.getRandom().nextFloat() < REBEL_CHANCE){
                    rebel(level, data, village, kingdom);
                }
            }
        }
    }

    public static void rebel(ServerLevel level, KingdomSavedData data, BlockPos village, Kingdom oldOwner){
        data.setVillageOwner(village, Kingdom.REBELS);
        data.setHappiness(village, KingdomSavedData.DEFAULT_HAPPINESS);
        WarParty garrison = new WarParty(UUID.randomUUID().toString(), Kingdom.REBELS.name(), oldOwner.name(),
                village.getX() + 0.5, village.getZ() + 0.5, village.asLong(),
                REBEL_SOLDIERS, REBEL_ARCHERS, 0,false);
        data.updateArmy(garrison);
        KingdomArmies.announce(level, Component.literal("🔥 The village at " + village.getX() + ", " + village.getZ()
                        + " has risen up against " + oldOwner.getDisplayName() + "!")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD));
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event){
        if(!(event.getEntity() instanceof KingdomSoldierEntity victim)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)){
            return;
        }

        Kingdom kingdom = PlayerKingdoms.getKingdom(player);
        if(kingdom == null || kingdom.isRebels() || victim.getKingdom() != kingdom){
            return;
        }

        UUID id = player.getUUID();
        long now = player.level().getGameTime();

        if(now - LAST_STRIKE.getOrDefault(id, 0L) > STRIKE_MEMORY){
            STRIKES.put(id, 0);
        }
        LAST_STRIKE.put(id, now);
        int strikes = STRIKES.merge(id, 1, Integer::sum);
        if(strikes >= MAX_STRIKES){
            brandTraitor(player, kingdom);
        }
        else{
            player.sendSystemMessage(Component.literal("You struck your own kingdom! (" + strikes + "/"
                    + MAX_STRIKES + " before treason)").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event){
        if(event.getEntity() instanceof KingdomSoldierEntity victim
                && event.getSource().getEntity() instanceof ServerPlayer player){
            Kingdom kingdom = PlayerKingdoms.getKingdom(player);
            if(kingdom != null && !kingdom.isRebels() && victim.getKingdom() == kingdom){
                brandTraitor(player, kingdom);
            }
        }
    }

    private static void brandTraitor(ServerPlayer player, Kingdom kingdom){
        KingdomSavedData data = KingdomSavedData.get(player.level());
        data.vacateIfRuler(kingdom, player.getUUID());
        PlayerKingdoms.setKingdom(player, Kingdom.REBELS);
        STRIKES.remove(player.getUUID());
        KingdomArmies.announce(player.level(), Component.literal("⚠ " + player.getName().getString()
                        + " has betrayed " + kingdom.getDisplayName() + " and joined the rebels!")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }

    public static void coup(ServerLevel level, KingdomSavedData data, Kingdom kingdom, ServerPlayer usurper){
        PlayerKingdoms.setKingdom(usurper, kingdom);
        data.setRuler(kingdom, usurper.getUUID().toString());
        data.changeKingdomHappiness(kingdom, -10);
        KingdomArmies.announce(level, Component.literal("👑 " + usurper.getName().getString()
                + " has seized the throne of " + kingdom.getDisplayName() + " in a coup, and now rules as "
                + kingdom.getRulerTitle() + "!").withStyle(kingdom.getColor(), ChatFormatting.BOLD));
    }


    private static void tellKingdom(ServerLevel level, Kingdom kingdom, Component message){
        for(ServerPlayer player : level.getServer().getPlayerList().getPlayers()){
            if(PlayerKingdoms.getKingdom(player) == kingdom){
                player.sendSystemMessage(message);
            }
        }
    }

    public static List<MoodFactor> moodFactors(KingdomSavedData data, Kingdom kingdom, BlockPos village){
        List<MoodFactor> factors = new ArrayList<>();

        TaxLevel tax = data.getTaxLevel(kingdom);
        if(tax.getHappinessChange() != 0){
            factors.add(new MoodFactor(tax.getDisplayName() + "taxes", tax.getHappinessChange()));
        }
        if(!data.getEnemiesOf(kingdom).isEmpty()){
            factors.add(new MoodFactor("At war", WAR_MOOD));
        }
        if(data.isThroneEmpty(kingdom)){
            factors.add(new MoodFactor("Empty throne", EMPTY_THRONE_MOOD));
        }

        BlockPos capital = data.getCapital(kingdom);
        if(capital != null){
            double distance = Math.sqrt(village.distSqr(capital));
            int penalty = (int) Math.min(MAX_REMOTE_PENALTY, (distance - NEAR_CAPITAL) / 20);
            if(penalty > 0){
                factors.add(new MoodFactor("Far from the capital", -penalty));
            }
        }
        int villages = data.getVillagesOf(kingdom).size();
        if(villages > COMFORTABLE_VILLAGES){
            int penalty = Math.min(MAX_STRETCH_PENALTY, (villages - COMFORTABLE_VILLAGES) * 2);
            factors.add(new MoodFactor("Kingdom stretched thin", -penalty));
        }
        Garrison garrison = data.getGarrison(kingdom);
        int fullGarrison = KingdomGarrisons.MAX_SOLDIERS + KingdomGarrisons.MAX_ARCHERS;
        if(garrison != null && garrison.size() >= fullGarrison){
            factors.add(new MoodFactor("Strong castle garrison", 2));
        }
        else if(garrison == null || garrison.size() == 0){
            factors.add(new MoodFactor("Undefended capital", - 5));
        }
        if(rebelsNear(data, village)){
            factors.add(new MoodFactor("Rebels nearby", -10));
        }
        ActiveEvent event = data.getEvent(village);
        if(event != null){
            factors.add(new MoodFactor(event.type().getDisplayName() + " (" + event.daysLeft() + " days)",
                    event.type().getMood()));
        }

        String fort = KingdomForts.guardedBy(kingdom, village);
        if(fort != null){
            factors.add(new MoodFactor("Guarded by a " + fort, KingdomForts.FORT_MOOD));
        }

        String ruin = KingdomRuins.ruinNear(kingdom, village);
        if(ruin != null){
            factors.add(new MoodFactor(capitalize(ruin) + " burned", KingdomRuins.RUIN_MOOD));
        }

        if(KingdomBandits.banditsNear(village)){
            factors.add(new MoodFactor("Bandits nearby", KingdomBandits.BANDIT_MOOD));
        }

        return factors;
    }

    public static int restingPoint(KingdomSavedData data, Kingdom kingdom, BlockPos village){
        int settle = CALM_HAPPINESS;
        for(MoodFactor factor : moodFactors(data, kingdom, village)){
            settle += factor.amount();
        }
        return settle;
    }

    private static boolean rebelsNear(KingdomSavedData data, BlockPos village){
        double range = REBEL_INFLUENCE * REBEL_INFLUENCE;
        for(BlockPos rebel : data.getVillagesOf(Kingdom.REBELS)){
            if(!rebel.equals(village) && rebel.distSqr(village) <= range){
                return true;
            }
        }
        return false;
    }

    // ===== LOCAL EVENTS =====

    private static double remoteness(KingdomSavedData data, Kingdom kingdom, BlockPos village){
        BlockPos capital = data.getCapital(kingdom);
        if(capital == null){
            return 0;
        }
        double distance = Math.sqrt(village.distSqr(capital));
        return Math.clamp((distance - NEAR_CAPITAL) / REMOTE_RANGE, 0.0, 1.0);
    }

    private static void updateEvent(ServerLevel level, KingdomSavedData data, Kingdom kingdom, BlockPos village){
        ActiveEvent current = data.getEvent(village);

        if(current != null){
            data.setEvent(village, current.daysLeft() <= 1 ? null : current.nextDay());
            return;
        }

        double remote = remoteness(data, kingdom, village);
        float chance = EVENT_CHANCE + REMOTE_EVENT_CHANCE * (float) remote;
        if(level.getRandom().nextFloat() >= chance){
            return;
        }

        List<LocalEvent> possible = new ArrayList<>();
        for(LocalEvent event : LocalEvent.values()){
            if(!event.isRemoteOnly() || remote > 0){
                possible.add(event);
            }
        }
        LocalEvent event = possible.get(level.getRandom().nextInt(possible.size()));

        data.setEvent(village, new ActiveEvent(event.name(), event.getDays()));

        KingdomArmies.announceTo(level, Component.literal((event.isGood() ? "✦ " : "⚠ ") + event.getDisplayName()
                        + " in " + kingdom.getDisplayName() + "'s village at " + village.getX() + ", " + village.getZ() + ".")
                .withStyle(event.isGood() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
    }

    private static String capitalize(String text){
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}

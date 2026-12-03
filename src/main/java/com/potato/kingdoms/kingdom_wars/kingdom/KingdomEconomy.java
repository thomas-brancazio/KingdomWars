package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class, for the mod ID
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our gold coin item
import com.potato.kingdoms.kingdom_wars.item.ModItems;
// Minecraft: text styles
import com.potato.kingdoms.kingdom_wars.kingdom.bandit.KingdomBandits;
import com.potato.kingdoms.kingdom_wars.kingdom.road.KingdomRoads;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import net.minecraft.ChatFormatting;
// Minecraft: chat text
import net.minecraft.network.chat.Component;
// Minecraft: the server-side world and players
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
// Minecraft: an item stack
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
// Minecraft: the world (for the Overworld ID)
import net.minecraft.world.level.Level;
// NeoForge: event tools
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.KingdomForts;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomEconomy {
    private static final int CAPITAL_TAX = 5;
    private static final int VILLAGE_TAX = 10;
    private static final int PLAYER_WAGE = 5;
    private static final int ROYAL_WAGE = 20;
    private static final long TICKS_PER_DAY = 1200L;
    private static final float CROWNING_CHANCE = 0.34f;

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 100 != 0){
            return;
        }

        long today = level.getGameTime() / TICKS_PER_DAY;

        KingdomSavedData data = KingdomSavedData.get(level);

        if(today <= data.getLastTaxDay()){
            return;
        }

        data.setLastTaxDay(today);
        collectTaxes(level, data);
    }

    private static void collectTaxes(ServerLevel level, KingdomSavedData data){
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null){
                continue;
            }

            int villages = data.getVillagesOf(kingdom).size();
            int income = CAPITAL_TAX + (int) Math.round(VILLAGE_TAX * villages * data.getTaxLevel(kingdom).getMultiplier());
            data.addGold(kingdom, income);

            for(ServerPlayer player : level.getServer().getPlayerList().getPlayers()){
                if(PlayerKingdoms.getKingdom(player) != kingdom){
                    continue;
                }

                player.sendSystemMessage(Component.literal(kingdom.getDisplayName() + " collected "
                                + income + " gold from " + villages + " villages. Treasury: " + data.getGold(kingdom))
                        .withStyle(kingdom.getColor()));

                boolean isRuler = player.getUUID().equals(data.getPlayerRuler(kingdom));
                int wage = isRuler ? ROYAL_WAGE : PLAYER_WAGE;

                if(data.trySpendGold(kingdom, wage)){
                    giveItem(player, new ItemStack(ModItems.GOLD_COIN.get(), wage));
                    player.sendSystemMessage(Component.literal("You received " + wage + " gold coins"
                                    + (isRuler ? " as " + kingdom.getRulerTitle() + "." : " for your service."))
                            .withStyle(ChatFormatting.GOLD));
                }
                else{
                    player.sendSystemMessage(Component.literal("The treasury cannot afford your wages today.")
                            .withStyle(ChatFormatting.GRAY));
                }
            }
        }

        KingdomLoyalty.dailyUpdate(level, data);
        KingdomGarrisons.hireGuards(level, data);
        KingdomUpgrades.buyUpgrades(level, data);
        KingdomRoads.planRoads(level, data);
        KingdomCamps.planCamps(level, data);
        KingdomRuins.planRepairs(level, data);
        KingdomForts.planForts(level, data);
        KingdomBandits.planHideouts(level, data);
        KingdomArmies.raiseArmies(level, data);

        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null || !data.isThroneEmpty(kingdom)){
                continue;
            }
            if(KingdomWarfare.isUnderAttack(level, data, kingdom, data.getCapital(kingdom),
                    KingdomWarfare.CASTLE_THREAT_RADIUS)){
                continue;
            }
            if(level.getRandom().nextFloat() < CROWNING_CHANCE){
                data.setRuler(kingdom, KingdomSavedData.NPC_RULER);
                KingdomArmies.announce(level, Component.literal("👑 A new " + kingdom.getRulerTitle()
                        + " has been crowned in " + kingdom.getDisplayName() + ".").withStyle(kingdom.getColor()));
            }
            else{
                KingdomArmies.announce(level, Component.literal("The succession crisis in " + kingdom.getDisplayName()
                        + " continues. Rival claimants fight over the empty throne.").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    public static void giveItem(ServerPlayer player, ItemStack stack){
        if(!player.getInventory().add(stack)){
            ItemEntity dropped = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
            player.level().addFreshEntity(dropped);
        }
    }
}

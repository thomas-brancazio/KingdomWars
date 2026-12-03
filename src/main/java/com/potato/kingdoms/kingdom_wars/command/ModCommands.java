package com.potato.kingdoms.kingdom_wars.command;

// Our main class, for the mod ID
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our Kingdom enum
import com.potato.kingdoms.kingdom_wars.entity.KingdomRulerEntity;
import com.potato.kingdoms.kingdom_wars.kingdom.*;
// Our world data
// Brigadier (Minecraft's command library): builds a command word like "kingdom"
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
// Minecraft: info about who ran the command, and where
import com.potato.kingdoms.kingdom_wars.kingdom.bandit.Hideout;
import com.potato.kingdoms.kingdom_wars.kingdom.bandit.HideoutSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.bandit.KingdomBandits;
import com.potato.kingdoms.kingdom_wars.kingdom.road.KingdomRoads;
import com.potato.kingdoms.kingdom_wars.kingdom.road.Road;
import com.potato.kingdoms.kingdom_wars.kingdom.road.RoadSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.RuinSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
// Minecraft: helpers for building commands
import net.minecraft.commands.Commands;
// Minecraft: a block position
import net.minecraft.core.BlockPos;
// Minecraft: text shown in chat
import net.minecraft.network.chat.Component;
// NeoForge: marks a method that listens for an event
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
// NeoForge: makes NeoForge find this class automatically
import net.neoforged.fml.common.EventBusSubscriber;
// NeoForge: the event fired when commands are being registered
import net.neoforged.neoforge.event.RegisterCommandsEvent;
// Java: lowercase rules that work in every language
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.potato.kingdoms.kingdom_wars.entity.ModEntities;

import com.potato.kingdoms.kingdom_wars.kingdom.fort.Fort;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortType;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.KingdomForts;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.Ruin;


@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class ModCommands {
    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event){
        LiteralArgumentBuilder<CommandSourceStack> setCapital = Commands.literal("setcapital");
        LiteralArgumentBuilder<CommandSourceStack> spawnRuler = Commands.literal("spawnruler");
        LiteralArgumentBuilder<CommandSourceStack> war = Commands.literal("war");
        LiteralArgumentBuilder<CommandSourceStack> peace = Commands.literal("peace");
        LiteralArgumentBuilder<CommandSourceStack> join = Commands.literal("join");
        LiteralArgumentBuilder<CommandSourceStack> raiseArmy = Commands.literal("raisearmy");
        LiteralArgumentBuilder<CommandSourceStack> taxes = Commands.literal("taxes");
        LiteralArgumentBuilder<CommandSourceStack> buildCamp = Commands.literal("buildcamp");
        LiteralArgumentBuilder<CommandSourceStack> upgradesInfo = Commands.literal("upgrades");
        LiteralArgumentBuilder<CommandSourceStack> setUpgrade = Commands.literal("setupgrade");
        LiteralArgumentBuilder<CommandSourceStack> buyUpgrade = Commands.literal("upgrade");
        LiteralArgumentBuilder<CommandSourceStack> buildRoads = Commands.literal("buildroads");
        LiteralArgumentBuilder<CommandSourceStack> buildFort = Commands.literal("buildfort");

        for(TaxLevel taxLevel : TaxLevel.values()){
            taxes.then(Commands.literal(taxLevel.name().toLowerCase(Locale.ROOT))
                    .executes(context -> setTaxes(context.getSource(), taxLevel)));
        }

        for(Kingdom kingdom : Kingdom.values()){
            String name = kingdom.name().toLowerCase(Locale.ROOT);
            setCapital.then(Commands.literal(name)
                    .executes(context -> setCapital(context.getSource(), kingdom)));
            spawnRuler.then(Commands.literal(name)
                    .executes(context -> spawnRuler(context.getSource(), kingdom)));
            join.then(Commands.literal(name)
                    .executes(context -> joinKingdom(context.getSource(), kingdom)));
            raiseArmy.then(Commands.literal(name)
                    .executes(context -> raiseArmyCommand(context.getSource(), kingdom)));
            buildCamp.then(Commands.literal(name)
                    .executes(context -> buildCampCommand(context.getSource(), kingdom)));
            upgradesInfo.then(Commands.literal(name)
                    .executes(context -> showUpgrades(context.getSource(), kingdom)));
            buildRoads.then(Commands.literal(name)
                    .executes(context -> buildRoadsCommand(context.getSource(), kingdom)));

            LiteralArgumentBuilder<CommandSourceStack> fortKingdom = Commands.literal(name);
            for (FortType type : FortType.values()) {
                fortKingdom.then(Commands.literal(type.file())
                        .executes(context -> buildFortCommand(context.getSource(), kingdom, type)));
            }
            buildFort.then(fortKingdom);

            LiteralArgumentBuilder<CommandSourceStack> setFor = Commands.literal(name);
            for (Upgrade upgrade : Upgrade.values()) {
                setFor.then(Commands.literal(upgrade.name().toLowerCase())
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, Upgrade.MAX_LEVEL))
                                .executes(context -> setUpgradeCommand(context.getSource(), kingdom, upgrade,
                                        IntegerArgumentType.getInteger(context, "level")))));
            }
            setUpgrade.then(setFor);
        }

        for (Upgrade upgrade : Upgrade.values()) {
            buyUpgrade.then(Commands.literal(upgrade.name().toLowerCase())
                    .executes(context -> buyUpgradeCommand(context.getSource(), upgrade)));
        }

        for(Kingdom first : Kingdom.realms()){
            LiteralArgumentBuilder<CommandSourceStack> warFirst = Commands.literal(lowerName(first));
            LiteralArgumentBuilder<CommandSourceStack> peaceFirst = Commands.literal(lowerName(first));

            for(Kingdom second : Kingdom.realms()){
                if(first == second){
                    continue;
                }

                warFirst.then(Commands.literal(lowerName(second))
                        .executes(context -> declareWar(context.getSource(), first, second)));

                peaceFirst.then(Commands.literal(lowerName(second))
                        .executes(context -> makePeace(context.getSource(), first, second)));
            }

            war.then(warFirst);
            peace.then(peaceFirst);
        }


        event.getDispatcher().register(Commands.literal("kingdom")
                .then(setCapital)
                .then(spawnRuler)
                .then(war)
                .then(peace)
                .then(join)
                .then(raiseArmy)
                .then(taxes)
                .then(buildCamp)
                .then(upgradesInfo)
                .then(setUpgrade)
                .then(buyUpgrade)
                .then(buildRoads)
                .then(buildFort)
                .then(Commands.literal("hideouts")
                        .executes(context -> showHideouts(context.getSource())))
                .then(Commands.literal("buildhideout")
                        .executes(context -> buildHideoutCommand(context.getSource())))
                .then(Commands.literal("ambush")
                        .executes(context -> ambushCommand(context.getSource())))
                .then(Commands.literal("ruins")
                        .executes(context -> showRuins(context.getSource())))
                // "/kingdom burn": burn the nearest fort or building (for testing)
                .then(Commands.literal("burn")
                        .executes(context -> burnNearestCommand(context.getSource())))
                .then(Commands.literal("forts")
                        .executes(context -> showForts(context.getSource())))
                .then(Commands.literal("roads").executes(context -> showRoads(context.getSource())))
                .then(Commands.literal("camps")
                        .executes(context -> showCamps(context.getSource())))
                .then(Commands.literal("village")
                        .executes(context -> showVillage(context.getSource())))
                .then(Commands.literal("sethappiness")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100))
                                .executes(context -> setHappiness(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "amount")))))
                .then(Commands.literal("armies")
                        .executes(context -> showArmies(context.getSource())))
                .then(Commands.literal("leave")
                        .executes(context -> leaveKingdom(context.getSource())))
                .then(Commands.literal("me")
                        .executes(context -> showMyKingdom(context.getSource())))
                .then(Commands.literal("relations")
                        .executes(context -> showRelations(context.getSource())))
                .then(Commands.literal("claimthrone")
                        .executes(context -> claimThrone(context.getSource())))
                .then(Commands.literal("repaveroads").executes(context -> {
                    RoadSavedData.get(context.getSource().getLevel()).resetPaving();
                    context.getSource().sendSuccess(() -> Component.literal(
                            "Every road will be laid again as its land loads."), true);
                    return 1;
                }))
                .then(Commands.literal("info")
                        .executes(context -> showInfo(context.getSource()))));
    }

    private static int setCapital(CommandSourceStack source, Kingdom kingdom){
        BlockPos position = BlockPos.containing(source.getPosition());

        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        data.setCapital(kingdom, position);
        data.claimVillagesNear(kingdom, position);

        source.sendSuccess(() -> Component.literal(kingdom.getDisplayName()
                + "'s capital is now at " + position.toShortString())
                .withStyle(kingdom.getColor()), true);

        return 1;
    }

    private static int showInfo(CommandSourceStack source){
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());

        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos capital = data.getCapital(kingdom);

            String where = (capital == null) ? "no capital yet" : capital.toShortString();

            int villageCount = data.getVillagesOf(kingdom).size();
            int gold = data.getGold(kingdom);
            Garrison garrison = data.getGarrison(kingdom);
            String guards = (garrison == null) ? "no garrison"
                    : garrison.soldiers() + " guards, " + garrison.archers() + " archers";

            source.sendSuccess(() -> Component.literal(kingdom.getDisplayName() + ": " + where
                            + " (" + villageCount + " villages, " + gold + " gold, " + guards + ", "
                            + describeRuler(source, data, kingdom) + ")")
                    .withStyle(kingdom.getColor()), false);
        }

        return 1;
    }

    private static int spawnRuler(CommandSourceStack source, Kingdom kingdom){
        ServerLevel level = source.getLevel();
        BlockPos capital = KingdomSavedData.get(level).getCapital(kingdom);

        if(capital == null){
            source.sendFailure(Component.literal(kingdom.getDisplayName() + " has no capital yet, Use /kingdom setcapital first"));
            return 0;
        }

        KingdomRulerEntity ruler = ModEntities.KINGDOM_RULER.get().create(level, EntitySpawnReason.COMMAND);

        if(ruler == null) {
            return 0;
        }

        ruler.setPos(capital.getX() + 0.5, capital.getY(), capital.getZ() + 0.5);

        ruler.setKingdom(kingdom);
        ruler.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        KingdomSavedData.get(level).setRuler(kingdom, KingdomSavedData.NPC_RULER);
        //SPAWN THEM IN
        level.addFreshEntity(ruler);

        source.sendSuccess(() -> Component.literal("A new " + kingdom.getRulerTitle()
                + " rules " + kingdom.getDisplayName() + "!").withStyle(kingdom.getColor()), true);

        return 1;
    }

    private static String lowerName(Kingdom kingdom){
        return kingdom.name().toLowerCase(Locale.ROOT);
    }

    private static void announce(CommandSourceStack source, Component message){
        source.getServer().getPlayerList().broadcastSystemMessage(message, true);
    }

    private static int declareWar(CommandSourceStack source, Kingdom first, Kingdom second){
        boolean isNewWar = KingdomSavedData.get(source.getLevel()).declareWar(first, second);

        if(!isNewWar){
            source.sendFailure(Component.literal(first.getDisplayName() + " is already at war with "
                    + second.getDisplayName() + "."));

            return 0;
        }

        announce(source, Component.literal("⚔ " + first.getDisplayName() + " has declared war on "
                + second.getDisplayName() + "!").withStyle(first.getColor(), ChatFormatting.BOLD));

        return 1;
    }

    private static int makePeace(CommandSourceStack source, Kingdom first, Kingdom second){
        boolean wasAtWar = KingdomSavedData.get(source.getLevel()).makePeace(first, second);

        if(!wasAtWar){
            source.sendFailure(Component.literal(first.getDisplayName() + " and "
                    + second.getDisplayName() + " are not at war."));

            return 0;
        }

        announce(source, Component.literal("🕊 " + first.getDisplayName() + " and "
                + second.getDisplayName() + " have made peace.").withStyle(ChatFormatting.WHITE));

        return 1;
    }

    private static int showRelations(CommandSourceStack source){
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());

        List<Kingdom> all = Kingdom.realms();
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                boolean atWar = data.isAtWar(all.get(i), all.get(j));
                String line = all.get(i).getDisplayName() + " - " + all.get(j).getDisplayName()
                        + ": " + (atWar ? "WAR" : "Peace");
                source.sendSuccess(() -> Component.literal(line)
                        .withStyle(atWar ? ChatFormatting.RED : ChatFormatting.GREEN), false);
            }
        }

        return 1;
    }

    private static int joinKingdom(CommandSourceStack source, Kingdom kingdom){
        ServerPlayer player = source.getPlayer();
        if(player == null){
            source.sendFailure(Component.literal("Only players can join a kingdom."));
            return 0;
        }
        Kingdom current = PlayerKingdoms.getKingdom(player);
        if(current != null && current.isRebels()){
            source.sendFailure(Component.literal("No kingdom will take a traitor. Seize a throne if you want one."));
            return 0;
        }

        if(PlayerKingdoms.getKingdom(player) == kingdom){
            source.sendFailure(Component.literal("You already serve " + kingdom.getDisplayName() + "."));
            return 0;
        }

        if(current != null){
            KingdomSavedData.get(source.getLevel()).vacateIfRuler(current, player.getUUID());
        }
        PlayerKingdoms.setKingdom(player, kingdom);

        announce(source, Component.literal(player.getName().getString()
                + " has pledged allegiance to " + kingdom.getDisplayName() + "!")
                .withStyle(kingdom.getColor()));

        return 1;
    }

    private static int leaveKingdom(CommandSourceStack source){
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.literal("Only players can leave a kingdom."));
            return 0;
        }

        Kingdom current = PlayerKingdoms.getKingdom(player);

        if(current == null){
            source.sendFailure(Component.literal("You don't serve any kingdom."));
            return 0;
        }

        PlayerKingdoms.setKingdom(player, null);
        KingdomSavedData.get(source.getLevel()).vacateIfRuler(current, player.getUUID());

        return 1;
    }

    private static int showMyKingdom(CommandSourceStack source){
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.literal("Only players have a kingdom."));
            return 0;
        }

        Kingdom current = PlayerKingdoms.getKingdom(player);

        if(current == null){
            source.sendSuccess(() -> Component.literal("You serve no kingdom. Use /kingdom join <name>."), false);
        }
        else{
            source.sendSuccess(() -> Component.literal("You serve " + current.getDisplayName() + ".")
                    .withStyle(current.getColor()), false);
        }

        return 1;
    }

    private static int raiseArmyCommand(CommandSourceStack source, Kingdom kingdom){
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());

        WarParty party = KingdomArmies.raiseArmy(source.getLevel(), data, kingdom);
        if(party == null){
            source.sendFailure(Component.literal(kingdom.getDisplayName()
                    + " needs a capital and a war to raise an army. Try /kingdom war first."));
            return 0;
        }
        return 1;
    }

    private static int showArmies(CommandSourceStack source){
        List<WarParty> armies = KingdomSavedData.get(source.getLevel()).getArmies();

        if(armies.isEmpty()){
            source.sendSuccess(() -> Component.literal("No armies are marching."), false);
            return 1;
        }

        for(WarParty party : armies){
            BlockPos target = party.targetPos();
            String line = party.ownerKingdom().getDisplayName() + " (" + party.soldiers() + " swords, "
                    + party.archers() + " archers) at " + (int) party.x() + ", " + (int) party.z()
                    + " → " + target.getX() + ", " + target.getZ()
                    + (party.present() ? " [in the field]" : " [on the map]");
            source.sendSuccess(() -> Component.literal(line).withStyle(party.ownerKingdom().getColor()), false);
        }

        return 1;
    }

    public static int claimThrone(CommandSourceStack source){
        ServerPlayer player = source.getPlayer();
        if(player == null){
            source.sendFailure(Component.literal("Only players can claim a throne."));
            return 0;
        }
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        Kingdom kingdom = PlayerKingdoms.getKingdom(player);

        if(kingdom == null || data.getCapital(kingdom) == null){
            source.sendFailure(Component.literal("You must serve a kingdom with a capital to claim its throne."));
            return 0;
        }

        if(player.blockPosition().distSqr(data.getCapital(kingdom)) > 8 * 8){
            source.sendFailure(Component.literal("Stand in " + kingdom.getDisplayName() + "'s throne room to claim it."));
            return 0;
        }

        String ruler = data.getRuler(kingdom);

        if(ruler.equals(KingdomSavedData.NPC_RULER)){
            source.sendFailure(Component.literal("The " + kingdom.getRulerTitle() + " of "
                    + kingdom.getDisplayName() + " still sits on the throne."));
            return 0;
        }

        if(!ruler.isEmpty()){
            source.sendFailure(Component.literal(ruler.equals(player.getUUID().toString())
                    ? "You already rule " + kingdom.getDisplayName() + "."
                    : "Another player already rules " + kingdom.getDisplayName() + "."));
            return 0;
        }

        data.setRuler(kingdom, player.getUUID().toString());
        announce(source, Component.literal("👑 " + player.getName().getString() + " has claimed the throne and is now "
                        + kingdom.getRulerTitle() + " of " + kingdom.getDisplayName() + "!")
                .withStyle(kingdom.getColor(), ChatFormatting.BOLD));
        return 1;
    }

    private static String describeRuler(CommandSourceStack source, KingdomSavedData data, Kingdom kingdom){
        if(data.getCapital(kingdom) == null){
            return "fallen";
        }
        String ruler = data.getRuler(kingdom);
        if(ruler.isEmpty()){
            return "the throne is empty";
        }
        if(ruler.equals(KingdomSavedData.NPC_RULER)){
            return "ruled by its " + kingdom.getRulerTitle();
        }
        ServerPlayer player = source.getServer().getPlayerList().getPlayer(UUID.fromString(ruler));
        String name = (player != null) ? player.getName().getString() : "an absent player";
        return "ruled by " + kingdom.getRulerTitle() + " " + name;
    }

    private static int setTaxes(CommandSourceStack source, TaxLevel taxLevel){
        ServerPlayer player = source.getPlayer();
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        Kingdom kingdom = (player == null) ? null : PlayerKingdoms.getKingdom(player);
        if(kingdom == null || !player.getUUID().equals(data.getPlayerRuler(kingdom))){
            source.sendFailure(Component.literal("Only a ruling king or queen can set taxes."));
            return 0;
        }
        data.setTaxLevel(kingdom, taxLevel);
        announce(source, Component.literal(kingdom.getDisplayName() + " sets its taxes to "
                + taxLevel.getDisplayName() + ".").withStyle(kingdom.getColor()));
        return 1;
    }

    private static int showVillage(CommandSourceStack source) {
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        BlockPos village = data.findNearestVillage(BlockPos.containing(source.getPosition()), 64);
        if (village == null) {
            source.sendFailure(Component.literal("No village within 64 blocks."));
            return 0;
        }
        Kingdom owner = data.getVillageOwner(village);
        String ownerName = (owner == null) ? "Independent" : owner.getDisplayName();
        int happiness = data.getHappiness(village);
        String mood = happiness > 70 ? "content" : happiness > 30 ? "uneasy" : "restless";
        source.sendSuccess(() -> Component.literal("Village at " + village.getX() + ", " + village.getZ()
                        + ": " + ownerName + ", happiness " + happiness + " (" + mood + ")")
                .withStyle(owner == null ? ChatFormatting.WHITE : owner.getColor()), false);

        // Independent and rebel villages don't follow a kingdom's rules
        if (owner == null || owner.isRebels()) {
            return 1;
        }
        // Where it's heading, and why
        int settle = KingdomLoyalty.restingPoint(data, owner, village);
        source.sendSuccess(() -> Component.literal("  Settling toward " + settle + ":")
                .withStyle(ChatFormatting.GRAY), false);
        for (KingdomLoyalty.MoodFactor factor : KingdomLoyalty.moodFactors(data, owner, village)) {
            // Green for good, red for bad, with a + sign on good ones
            String sign = factor.amount() > 0 ? "+" : "";
            source.sendSuccess(() -> Component.literal("    " + sign + factor.amount() + "  " + factor.reason())
                    .withStyle(factor.amount() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED), false);
        }
        return 1;
    }

    private static int setHappiness(CommandSourceStack source, int amount){
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        BlockPos village = data.findNearestVillage(BlockPos.containing(source.getPosition()), 64);
        if (village == null) {
            source.sendFailure(Component.literal("No village within 64 blocks."));
            return 0;
        }
        data.setHappiness(village, amount);
        source.sendSuccess(() -> Component.literal("Happiness set to " + amount + "."), false);
        return 1;
    }

    private static int buildCampCommand(CommandSourceStack source, Kingdom kingdom){
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        if (KingdomCamps.isRecovering(source.getLevel(), kingdom)) {
            source.sendFailure(Component.literal(kingdom.getDisplayName()
                    + " is still recovering from losing its last camp."));
            return 0;
        }
        if(data.getCapital(kingdom) == null || data.getEnemiesOf(kingdom).isEmpty()){
            source.sendFailure(Component.literal(kingdom.getDisplayName() + " needs a capital and a war to build a camp."));
            return 0;
        }
        if(data.getCampsOf(kingdom).size() >= KingdomCamps.MAX_CAMPS){
            source.sendFailure(Component.literal(kingdom.getDisplayName() + " already has "
                    + KingdomCamps.MAX_CAMPS + " camps."));
            return 0;
        }
        BlockPos site = KingdomCamps.chooseSite(data, kingdom, source.getLevel().getRandom());
        if(site == null){
            source.sendFailure(Component.literal("No good site found between " + kingdom.getDisplayName()
                    + " and its enemies (too close, or villages in the way)."));
            return 0;
        }
        data.updateCamp(KingdomCamps.newCamp(kingdom, site));
        source.sendSuccess(() -> Component.literal(kingdom.getDisplayName() + " has set up a war camp at "
                        + site.getX() + ", " + site.getZ() + ". It will be built once that area is loaded.")
                .withStyle(kingdom.getColor()), true);
        return 1;
    }

    private static int showCamps(CommandSourceStack source){
        List<Camp> camps = KingdomSavedData.get(source.getLevel()).getCamps();
        if(camps.isEmpty()){
            source.sendSuccess(() -> Component.literal("No war camps."), false);
            return 1;
        }
        for(Camp camp : camps){
            BlockPos center = camp.center();
            String line = camp.ownerKingdom().getDisplayName() + " camp at " + center.getX() + ", " + center.getZ()
                    + (camp.built() ? " [built]" : " [planned]")
                    + " (" + camp.guards().soldiers() + " swordsmen, " + camp.guards().archers() + " archers)";
            source.sendSuccess(() -> Component.literal(line).withStyle(camp.ownerKingdom().getColor()), false);
        }
        return 1;
    }

    private static int showUpgrades(CommandSourceStack source, Kingdom kingdom){
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        source.sendSuccess(() -> Component.literal(kingdom.getDisplayName() + "'s upgrades ("
                + data.getGold(kingdom) + " gold in the treasury):").withStyle(kingdom.getColor()), false);
        for (Upgrade upgrade : Upgrade.values()) {
            int current = data.getUpgradeLevel(kingdom, upgrade);
            String next = current >= Upgrade.MAX_LEVEL ? "complete" : "next: " + upgrade.costOf(current + 1) + " gold";
            String waiting = data.getUpgradeBuilt(kingdom, upgrade) < current ? " (not built yet)" : "";
            source.sendSuccess(() -> Component.literal("  " + upgrade.getDisplayName() + " " + current + "/"
                            + Upgrade.MAX_LEVEL + waiting + " (" + next + "): " + upgrade.getDescription())
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int setUpgradeCommand(CommandSourceStack source, Kingdom kingdom, Upgrade upgrade, int level) {
        KingdomSavedData.get(source.getLevel()).setUpgradeLevel(kingdom, upgrade, level);
        source.sendSuccess(() -> Component.literal(kingdom.getDisplayName() + "'s " + upgrade.getDisplayName()
                + " is now level " + level + ".").withStyle(kingdom.getColor()), true);
        return 1;
    }

    private static int buyUpgradeCommand(CommandSourceStack source, Upgrade upgrade){
        ServerPlayer player = source.getPlayer();
        if(player == null){
            source.sendFailure(Component.literal("Only a player ruler can choose upgrades."));
            return 0;
        }
        KingdomSavedData data = KingdomSavedData.get(source.getLevel());
        Kingdom kingdom = PlayerKingdoms.getKingdom(player);
        if (kingdom == null || !player.getUUID().equals(data.getPlayerRuler(kingdom))) {
            source.sendFailure(Component.literal("You must rule a kingdom to choose its upgrades."));
            return 0;
        }
        int current = data.getUpgradeLevel(kingdom, upgrade);
        if(current >= Upgrade.MAX_LEVEL){
            source.sendFailure(Component.literal(upgrade.getDisplayName() + " is already complete."));
            return 0;
        }
        if (!KingdomUpgrades.buy(source.getLevel(), data, kingdom, upgrade)) {
            source.sendFailure(Component.literal("The treasury can't afford it: " + upgrade.getDisplayName()
                    + " level " + (current + 1) + " costs " + upgrade.costOf(current + 1) + " gold, and "
                    + kingdom.getDisplayName() + " has " + data.getGold(kingdom) + "."));
            return 0;
        }
        return 1;
    }

    // Runs when someone types "/kingdom buildroads <name>"
    private static int buildRoadsCommand(CommandSourceStack source, Kingdom kingdom) {
        ServerLevel level = source.getLevel();
        KingdomSavedData data = KingdomSavedData.get(level);
        if (data.getCapital(kingdom) == null) {
            source.sendFailure(Component.literal(kingdom.getDisplayName() + " has no capital."));
            return 0;
        }
        RoadSavedData roads = RoadSavedData.get(level);
        // Keep planning until the network is complete
        int planned = 0;
        while (KingdomRoads.planNextRoad(level, data, roads, kingdom)) {
            planned++;
        }
        int count = planned;
        source.sendSuccess(() -> Component.literal("Planned " + count + " roads for " + kingdom.getDisplayName()
                + ". They'll be laid as the land around them loads.").withStyle(kingdom.getColor()), true);
        return 1;
    }

    // Runs when someone types "/kingdom roads"
    private static int showRoads(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        KingdomSavedData data = KingdomSavedData.get(level);
        List<Road> roads = RoadSavedData.get(level).getRoads();
        if (roads.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No roads yet."), false);
            return 1;
        }
        for (Road road : roads) {
            int sections = KingdomRoads.sectionsOf(data, road);
            // Count the laid sections (each one is a bit that's switched on)
            int laid = 0;
            for (int i = 0; i < sections; i++) {
                if (road.isPaved(i)) {
                    laid++;
                }
            }
            BlockPos from = road.fromPos();
            BlockPos to = road.toPos();
            Kingdom owner = Kingdom.fromName(road.owner());
            int done = laid;
            source.sendSuccess(() -> Component.literal(owner.getDisplayName() + " road: " + from.getX() + ", " + from.getZ()
                            + " → " + to.getX() + ", " + to.getZ() + " (" + done + "/" + sections + " sections laid)")
                    .withStyle(owner.getColor()), false);
        }
        return 1;
    }

    private static int buildFortCommand(CommandSourceStack source, Kingdom kingdom, FortType type) {
        ServerLevel level = source.getLevel();
        KingdomSavedData data = KingdomSavedData.get(level);
        FortSavedData forts = FortSavedData.get(level);
        if (data.getCapital(kingdom) == null) {
            source.sendFailure(Component.literal(kingdom.getDisplayName() + " has no capital."));
            return 0;
        }
        Fort fort = KingdomForts.chooseSite(level, data, forts, kingdom, type);
        if (fort == null) {
            source.sendFailure(Component.literal("No site found. Watchtowers need roads (/kingdom buildroads), "
                    + "outposts need villages, and both need open space."));
            return 0;
        }
        forts.updateFort(fort);
        source.sendSuccess(() -> Component.literal(kingdom.getDisplayName() + " will build a " + type.file() + " at "
                        + fort.center().getX() + ", " + fort.center().getZ() + " once that area is loaded.")
                .withStyle(kingdom.getColor()), true);
        return 1;
    }

    private static int showForts(CommandSourceStack source) {
        List<Fort> forts = FortSavedData.get(source.getLevel()).getForts();
        if (forts.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No forts."), false);
            return 1;
        }
        for (Fort fort : forts) {
            FortType type = fort.fortType();
            String line = fort.ownerKingdom().getDisplayName() + " " + type.file() + " at "
                    + fort.center().getX() + ", " + fort.center().getZ()
                    + (fort.built() ? " [built]" : " [planned]")
                    + " guards " + (fort.soldiers() + fort.archers()) + "/" + (type.soldiers() + type.archers());
            source.sendSuccess(() -> Component.literal(line).withStyle(fort.ownerKingdom().getColor()), false);
        }
        return 1;
    }

    private static int showRuins(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        List<Ruin> ruins = RuinSavedData.get(level).getRuins();
        if (ruins.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No ruins."), false);
            return 1;
        }
        for (Ruin ruin : ruins) {
            long days = (level.getGameTime() - ruin.burnedAt()) / 24000L;
            String line = ruin.ownerKingdom().getDisplayName() + " " + ruin.kind().toLowerCase() + " at "
                    + ruin.center().getX() + ", " + ruin.center().getZ() + ", burned " + days + " days ago"
                    + (ruin.repairing() ? " [rebuilding]" : ruin.scorched() ? "" : " [burned on paper]");
            source.sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int burnNearestCommand(CommandSourceStack source) {
        String burned = KingdomRuins.burnNearest(source.getLevel(), BlockPos.containing(source.getPosition()));
        if (burned == null) {
            source.sendFailure(Component.literal("No standing fort or building within 64 blocks."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Burned the " + burned + "."), true);
        return 1;
    }

    private static int showHideouts(CommandSourceStack source) {
        List<Hideout> hideouts = HideoutSavedData.get(source.getLevel()).getHideouts();
        if (hideouts.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No bandit hideouts."), false);
            return 1;
        }
        for (Hideout hideout : hideouts) {
            String line = "Hideout at " + hideout.center().getX() + ", " + hideout.center().getZ()
                    + (hideout.built() ? " [built]" : " [planned]") + ": " + hideout.cutthroats() + " cutthroats, "
                    + hideout.archers() + " archers" + (hideout.chief() ? ", the chief" : ", no chief");
            source.sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.DARK_RED), false);
        }
        return 1;
    }

    private static int buildHideoutCommand(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HideoutSavedData hideouts = HideoutSavedData.get(level);
        Hideout hideout = KingdomBandits.chooseSite(level, KingdomSavedData.get(level), hideouts);
        if (hideout == null) {
            source.sendFailure(Component.literal("No site found. Hideouts need roads (/kingdom buildroads) and open wilderness."));
            return 0;
        }
        hideouts.updateHideout(hideout);
        source.sendSuccess(() -> Component.literal("Bandits will settle at " + hideout.center().getX() + ", "
                + hideout.center().getZ() + " once that area is loaded.").withStyle(ChatFormatting.DARK_RED), true);
        return 1;
    }

    private static int ambushCommand(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Only players can be ambushed."));
            return 0;
        }
        int spawned = KingdomBandits.ambush(source.getLevel(), player);
        source.sendSuccess(() -> Component.literal(spawned + " bandits attack!"), false);
        return 1;
    }
}

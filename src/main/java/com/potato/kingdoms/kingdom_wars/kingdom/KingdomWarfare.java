package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class and entities
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSubjectEntity;
// Minecraft
import com.potato.kingdoms.kingdom_wars.entity.Outlaw;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.road.RoadSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.RuinSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
// Java
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.potato.kingdoms.kingdom_wars.kingdom.fort.KingdomForts;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomWarfare {
    private static final double CAPTURE_RADIUS = 24;
    private static final int CAPTURE_SECONDS = 30;
    private static final double VILLAGE_GARRISON = 6.0;

    private record CaptureProgress(Kingdom attacker, int seconds) {}
    private static final Map<BlockPos, CaptureProgress> PROGRESS = new HashMap<>();

    private static final int SIEGE_SECONDS = 30;
    private static final Map<String, Integer> SIEGE_TIME = new HashMap<>();

    private static final int[][] DIRECTIONS = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
    private static final int[][] RING = {{30, 0}, {32, 32}, {0, 32}, {-32, 32}, {-32, 0}, {-32, -32}, {0, -32}, {32, -32}};
    private static final Map<BlockPos, int[]> GATES = new HashMap<>();
    private static final int INSIDE_WALLS = 17;

    private static final double HOME_DISTANCE = 24;

    private static final double THRONE_RADIUS = 10;
    private static final Map<BlockPos, CaptureProgress> THRONE_PROGRESS = new HashMap<>();

    public static final double CASTLE_THREAT_RADIUS = 48;
    public static final double CAMP_THREAT_RADIUS = 32;

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);

        for(BlockPos center : data.getAllVillages()){
            if(!level.hasChunkAt(center)){
                PROGRESS.remove(center);
                continue;
            }
            checkCapture(level, data, center);
        }

        for(Kingdom kingdom : Kingdom.values()){
            BlockPos throne = data.getCapital(kingdom);
            if(throne == null || !level.hasChunkAt(throne)){
                continue;
            }
            checkThroneCapture(level, data, kingdom, throne);
        }
    }

    private static void checkCapture(ServerLevel level, KingdomSavedData data, BlockPos center){
        Kingdom owner = data.getVillageOwner(center);
        Map<Kingdom, Integer> forces = countForces(level, center);
        int defenders = (owner == null) ? 0 : forces.getOrDefault(owner, 0);

        Kingdom attacker = null;
        int most = 0;
        for(Map.Entry<Kingdom, Integer> entry : forces.entrySet()){
            Kingdom kingdom = entry.getKey();
            if(kingdom == owner || (owner != null && !data.isAtWar(kingdom, owner))){
                continue;
            }
            if(entry.getValue() > most){
                most = entry.getValue();
                attacker = kingdom;
            }
        }

        if(attacker == null || defenders > 0){
            PROGRESS.remove(center);
            return;
        }

        CaptureProgress old = PROGRESS.get(center);
        int seconds = (old != null && old.attacker() == attacker) ? old.seconds() + 1 : 1;

        if(seconds >= CAPTURE_SECONDS){
            PROGRESS.remove(center);
            captureVillage(level, data, center, attacker);
            return;
        }

        PROGRESS.put(center, new CaptureProgress(attacker, seconds));
        showProgress(level, center, attacker, seconds);
    }

    public static Map<Kingdom, Integer> countForces(ServerLevel level, BlockPos center){
        return countForces(level, center, CAPTURE_RADIUS, 16);
    }

    public static Map<Kingdom, Integer> countForces(ServerLevel level, BlockPos center, double radius, double height){
        AABB zone = new AABB(center).inflate(radius, height, radius);
        Map<Kingdom, Integer> forces = new EnumMap<>(Kingdom.class);

        for(KingdomSoldierEntity soldier : level.getEntitiesOfClass(KingdomSoldierEntity.class, zone,
                soldier -> soldier.isAlive() && !(soldier instanceof KingdomSubjectEntity) && !(soldier instanceof Outlaw))){
            forces.merge(soldier.getKingdom(), 1, Integer::sum);
        }
        for(ServerPlayer player : level.players()){
            if(player.isSpectator() || !player.isAlive() || !zone.contains(player.position())){
                continue;
            }
            Kingdom kingdom = PlayerKingdoms.getKingdom(player);
            if(kingdom != null){
                forces.merge(kingdom, 1, Integer::sum);
            }
        }
        return forces;
    }

    private static void showProgress(ServerLevel level, BlockPos center, Kingdom attacker, int seconds){
        AABB zone = new AABB(center).inflate(CAPTURE_RADIUS, 16, CAPTURE_RADIUS);
        for(ServerPlayer player : level.players()){
            if(zone.contains(player.position()) && PlayerKingdoms.getKingdom(player) == attacker){
                player.sendSystemMessage(Component.literal("Capturing village: " + seconds + "/" + CAPTURE_SECONDS)
                        .withStyle(attacker.getColor()), true);
            }
        }
    }

    // ===== CAPTURING =====
    public static void captureVillage(ServerLevel level, KingdomSavedData data, BlockPos center, Kingdom newOwner){
        Kingdom oldOwner = data.getVillageOwner(center);
        data.setVillageOwner(center, newOwner);
        if(!newOwner.isRebels()){
            data.changeKingdomHappiness(newOwner, 3);
        }
        if(oldOwner != null && !oldOwner.isRebels()){
            data.changeKingdomHappiness(oldOwner, -4);
        }
        if(oldOwner != null){
            data.setHappiness(center, oldOwner.isRebels() ? 35 : 25);
        }
        String where = center.getX() + ", " + center.getZ();
        KingdomArmies.announce(level, Component.literal(oldOwner == null
                        ? newOwner.getDisplayName() + " has claimed the village at " + where + "!"
                        : "The village at " + where + " has fallen to " + newOwner.getDisplayName() + "!")
                .withStyle(newOwner.getColor(), ChatFormatting.BOLD));

        for(WarParty party : data.getArmies()){
            if(party.owner().equals(newOwner.name()) && party.target() == center.asLong()){
                sendToNextTarget(level, data, party);
            }
        }
    }

    public static void sendToNextTarget(ServerLevel level, KingdomSavedData data, WarParty party){
        Kingdom enemy = party.enemyKingdom();
        if(enemy.isRebels()){
            sendHome(level, data, party);
            return;
        }

        BlockPos structure = KingdomRuins.chooseStructureTarget(level, data, party);
        if(structure != null){
            data.updateArmy(party.withTarget(structure.asLong()));
            return;
        }

        List<BlockPos> villages = data.getVillagesOf(enemy);
        if(!villages.isEmpty()){
            BlockPos next = villages.get(level.getRandom().nextInt(villages.size()));
            data.updateArmy(party.withTarget(next.asLong()));
            return;
        }
        BlockPos capital = data.getCapital(enemy);
        if(capital != null && capital.asLong() != party.target()){
            data.updateArmy(party.withTarget(capital.asLong()));
            return;
        }
        KingdomArmies.disband(level, data, party);
        KingdomArmies.announce(level, Component.literal(party.ownerKingdom().getDisplayName()
                + "'s war party returns home victorious.").withStyle(party.ownerKingdom().getColor()));
    }

    // ===== SIEGES ON PAPER =====

    public static void siegeOnPaper(ServerLevel level, KingdomSavedData data, WarParty party){
        SIEGE_TIME.keySet().removeIf(id -> data.getArmy(id) == null);
        if (KingdomRuins.siegeStructure(level, data, party)) {
            return;
        }
        if(handleOwnTarget(level, data, party)){
            return;
        }
        BlockPos target = party.targetPos();
        boolean isVillage = data.hasVillage(target);
        Kingdom holder = isVillage ? data.getVillageOwner(target) : data.getCapitalOwner(target);

        if(holder != party.enemyKingdom()){
            return;
        }

        if(enemyArmyNear(data, party)){
            return;
        }

        int besieged = SIEGE_TIME.merge(party.id(), 1, Integer::sum);
        if(besieged < SIEGE_SECONDS){
            return;
        }

        SIEGE_TIME.remove(party.id());

        double attack = party.strength() * (0.75 + level.getRandom().nextDouble() * 0.5)
                * KingdomUpgrades.power(data, party.ownerKingdom());
        double baseDefense = isVillage ? VILLAGE_GARRISON : KingdomGarrisons.capitalDefense(data, party.enemyKingdom());
        double defense = baseDefense * (0.75 + level.getRandom().nextDouble() * 0.5);

        defense += KingdomForts.defenseBonus(level, holder, target);

        if(attack < defense){
            data.removeArmy(party.id());
            KingdomArmies.announce(level, Component.literal(party.enemyKingdom().getDisplayName() + " repelled "
                    + party.ownerKingdom().getDisplayName() + "'s attack!").withStyle(party.enemyKingdom().getColor()));

            if(!isVillage){
                Garrison garrison = data.getGarrison(party.enemyKingdom());
                if(garrison != null){
                    data.setGarrison(party.enemyKingdom(), garrison.withTroops(garrison.soldiers() - 2, garrison.archers() - 1));
                }
            }
            return;
        }

        WarParty survivor = party.withLosses(isVillage ? 3 : 6);
        if(survivor.size() <= 0){
            data.removeArmy(party.id());
        }
        else{
            data.updateArmy(survivor);
        }

        if(isVillage){
            captureVillage(level, data, target, party.ownerKingdom());
        }
        else if(survivor.size() > 0){
            Kingdom enemy = party.enemyKingdom();
            if(KingdomSavedData.NPC_RULER.equals(data.getRuler(enemy))){
                data.setRuler(enemy, "");
                data.setGarrison(enemy, Garrison.EMPTY);
                data.changeKingdomHappiness(enemy, -15);
                plunder(level, data, survivor);
            }
            else{
                fallCapital(level, data, enemy, party.ownerKingdom());
            }
        }
    }

    private static boolean isThreatened(KingdomSavedData data, WarParty party){
        for(WarParty other : data.getArmies()){
            // An army raised by our enemy, aimed at the same place we're guarding
            if(other.owner().equals(party.enemy()) && other.target() == party.target()){
                return true;
            }
        }

        return false;
    }

    private static void plunder(ServerLevel level, KingdomSavedData data, WarParty party){
        Kingdom enemy = party.enemyKingdom();
        Kingdom owner = party.ownerKingdom();
        int loot = data.getGold(enemy) / 2;

        if(data.trySpendGold(enemy, loot)){
            data.addGold(owner, loot);
        }
        KingdomArmies.announce(level, Component.literal(owner.getDisplayName() + " plundered the capital of "
                        + enemy.getDisplayName() + " and carried off " + loot + " gold!")
                .withStyle(owner.getColor(), ChatFormatting.BOLD));
        KingdomArmies.disband(level, data, party);
    }

    private static boolean enemyArmyNear(KingdomSavedData data, WarParty party){
        for(WarParty other : data.getArmies()){
            if(!other.owner().equals(party.enemy())){
                continue;
            }
            double dx = other.x() - party.x();
            double dz = other.z() - party.z();
            if(dx * dx + dz * dz <= KingdomArmies.BATTLE_DISTANCE * KingdomArmies.BATTLE_DISTANCE){
                return true;
            }
        }

        return false;
    }

    public static BlockPos approachPoint(ServerLevel level, KingdomSavedData data, BlockPos target, BlockPos soldierPos){
        // Not a capital (a village)? Walk straight there
        if(data.getCapitalOwner(target) == null){
            return target;
        }
        // Find the gate. Couldn't find one? Walk straight
        int[] gate = findGate(level, target);
        if(gate == null){
            return target;
        }
        // Where the soldier is, compared to the throne
        int offX = soldierPos.getX() - target.getX();
        int offZ = soldierPos.getZ() - target.getZ();
        // Already inside the walls? Head for the throne
        if(Math.max(Math.abs(offX), Math.abs(offZ)) <= INSIDE_WALLS){
            return target;
        }

        // The gate's direction (gx, gz), and the direction 90 degrees to its side (px, pz)
        int gx = gate[0];
        int gz = gate[1];
        int px = -gz;
        int pz = gx;
        // The soldier's position measured "forward" (toward the gate side) and "sideways"
        int forward = offX * gx + offZ * gz;
        int side = offX * px + offZ * pz;

        // Which of the 8 slices around the castle is he in? 0 = in front of the gate
        double angle = Math.toDegrees(Math.atan2(side, forward));
        int slice = Math.floorMod((int) Math.round(angle / 45.0), 8);

        // In front of the gate: go to the gate, then through it
        if(slice == 0){
            BlockPos outside = target.offset(gx * 25, 0, gz * 25);
            BlockPos inside = target.offset(gx * 12, 0, gz * 12);
            double dx = soldierPos.getX() - outside.getX();
            double dz = soldierPos.getZ() - outside.getZ();
            return (dx * dx + dz * dz <= 4 * 4) ? inside : outside;
        }

        // Anywhere else: walk to the next slice toward the front, going around the shorter way
        // (slices 1 to 4 count down toward 0; slices 5 to 7 count up, and 7 + 1 wraps around to 0)
        int next = Math.floorMod(slice <= 4 ? slice - 1 : slice + 1, 8);
        int[] point = RING[next];
        // Turn {forward, sideways} back into real x and z steps from the throne
        return target.offset(gx * point[0] + px * point[1], 0, gz * point[0] + pz * point[1]);
    }

    public static int[] findGate(ServerLevel level, BlockPos throne){
        if(GATES.containsKey(throne)){
            return GATES.get(throne);
        }

        for(int[] dir : DIRECTIONS){
            BlockPos spot = throne.offset(dir[0] * 18, 0, dir[1] * 18);
            if(level.hasChunkAt(spot) && level.getBlockState(spot).isAir()){
                GATES.put(throne, dir);
                return dir;
            }
        }

        return null;
    }

    public static boolean handleOwnTarget(ServerLevel level, KingdomSavedData data, WarParty party){
        BlockPos target = party.targetPos();
        boolean isVillage = data.hasVillage(target);
        Kingdom holder = isVillage ? data.getVillageOwner(target) : data.getCapitalOwner(target);
        // Not ours? This isn't a relief force or a march home
        if(holder != party.ownerKingdom()){
            return false;
        }
        if(party.ownerKingdom().isRebels()){
            return true;
        }
        // Our own capital: we're marching home. Arrived? Disband
        if(!isVillage){
            double dx = target.getX() - party.x();
            double dz = target.getZ() - party.z();
            if(dx * dx + dz * dz <= HOME_DISTANCE * HOME_DISTANCE){
                KingdomArmies.disband(level, data, party);
            }
            return true;
        }
        // Our own village: we're a relief force. Safe now? March home
        if(!isThreatened(data, party)){
            KingdomRuins.defendOrGoHome(level, data, party);
        }
        return true;
    }

    public static void sendHome(ServerLevel level, KingdomSavedData data, WarParty party){
        BlockPos home = data.getCapital(party.ownerKingdom());
        if(home == null){
            KingdomArmies.disband(level, data, party);
            return;
        }
        data.updateArmy(party.withTarget(home.asLong()));
        KingdomArmies.announce(level, Component.literal(party.ownerKingdom().getDisplayName()
                + "'s soldiers march home. The village at " + party.targetPos().getX() + ", "
                + party.targetPos().getZ() + " is safe.").withStyle(party.ownerKingdom().getColor()));
    }

    public static Kingdom strongestAttacker(KingdomSavedData data, Map<Kingdom, Integer> forces, Kingdom owner){
        Kingdom attacker = null;
        int most = 0;
        for(Map.Entry<Kingdom, Integer> entry : forces.entrySet()){
            Kingdom kingdom = entry.getKey();
            if(kingdom == owner || !data.isAtWar(kingdom, owner)){
                continue;
            }
            if(entry.getValue() > most){
                most = entry.getValue();
                attacker = kingdom;
            }
        }
        return attacker;
    }

    public static void showToAttackers(ServerLevel level, BlockPos center, double radius, Kingdom attacker, String text){
        AABB zone = new AABB(center).inflate(radius, 6, radius);
        for(ServerPlayer player : level.players()){
            if(zone.contains(player.position()) && PlayerKingdoms.getKingdom(player) == attacker){
                player.sendSystemMessage(Component.literal(text).withStyle(attacker.getColor()), true);
            }
        }
    }

    private static void checkThroneCapture(ServerLevel level, KingdomSavedData data, Kingdom owner, BlockPos throne){
        Map<Kingdom, Integer> forces = countForces(level, throne, THRONE_RADIUS, 6);
        Kingdom attacker = strongestAttacker(data, forces, owner);

        if(attacker == null){
            THRONE_PROGRESS.remove(throne);
            return;
        }
        if(KingdomSavedData.NPC_RULER.equals(data.getRuler(owner))){
            THRONE_PROGRESS.remove(throne);
            showToAttackers(level, throne, THRONE_RADIUS, attacker,
                    "The " + owner.getRulerTitle() + " of " + owner.getDisplayName() + " still lives!");
            return;
        }
        if(forces.getOrDefault(owner, 0) > 0){
            THRONE_PROGRESS.remove(throne);
            return;
        }

        CaptureProgress old = THRONE_PROGRESS.get(throne);
        int seconds = (old != null && old.attacker() == attacker) ? old.seconds() + 1 : 1;
        if(seconds >= CAPTURE_SECONDS){
            THRONE_PROGRESS.remove(throne);
            ServerPlayer usurper = attacker.isRebels() ? findPlayerOf(level, throne, THRONE_RADIUS, attacker) : null;
            if(usurper != null){
                KingdomLoyalty.coup(level, data, owner, usurper);
            }
            else{
                fallCapital(level, data, owner, attacker);
            }
            return;
        }
        THRONE_PROGRESS.put(throne, new CaptureProgress(attacker, seconds));
        showToAttackers(level, throne, THRONE_RADIUS, attacker, "Taking the throne: " + seconds + "/" + CAPTURE_SECONDS);
    }

    public static void fallCapital(ServerLevel level, KingdomSavedData data, Kingdom loser, Kingdom conqueror){
        int loot = data.getGold(loser);
        if(data.trySpendGold(loser, loot)){
            data.addGold(conqueror, loot);
        }

        int freed = 0;
        for(BlockPos village : data.getVillagesOf(loser)){
            data.setVillageOwner(village, null);
            freed++;
        }

        if(conqueror != null && !conqueror.isRebels()){
            RoadSavedData.get(level).transferRoads(loser, conqueror);
            FortSavedData.get(level).transferForts(loser, conqueror);
            RuinSavedData.get(level).transferFortRuins(loser, conqueror);
        }

        data.removeCapital(loser);
        data.makePeaceWithAll(loser);

        KingdomArmies.announce(level, Component.literal("👑 The capital of " + loser.getDisplayName()
                + " has fallen to " + conqueror.getDisplayName() + "! " + freed + " villages break free, and "
                + loot + " gold is seized.").withStyle(conqueror.getColor(), ChatFormatting.BOLD));
    }

    //HELPER

    private static ServerPlayer findPlayerOf(ServerLevel level, BlockPos center, double radius, Kingdom kingdom){
        AABB zone = new AABB(center).inflate(radius, 6, radius);
        for(ServerPlayer player : level.players()){
            if(zone.contains(player.position()) && PlayerKingdoms.getKingdom(player) == kingdom){
                return player;
            }
        }
        return null;
    }

    public static BlockPos guardPost(BlockPos center, KingdomSoldierEntity soldier){
        int hash = soldier.getUUID().hashCode();
        double angle = Math.toRadians(Math.floorMod(hash, 360));
        int radius = 5 + Math.floorMod(hash / 360, 8);
        int x = (int) Math.round(Math.cos(angle) * radius);
        int z = (int) Math.round(Math.sin(angle) * radius);
        return center.offset(x, 0, z);
    }

    //FIXING THE FUCKING GLITCHES

    public static BlockPos outsideGate(ServerLevel level, BlockPos throne){
        int[] gate = findGate(level, throne);
        if(gate == null){
            return null;
        }
        return throne.offset(gate[0] * 25, 0,gate[1] * 25);
    }

    public static boolean isUnderAttack(ServerLevel level, KingdomSavedData data, Kingdom owner,
                                        BlockPos place, double radius){
        for(WarParty party : data.getArmies()){
            if(!data.isAtWar(party.ownerKingdom(), owner)){
                continue;
            }
            double dx = party.x() - place.getX();
            double dz = party.z() - place.getZ();
            if(dx * dx + dz * dz <= radius * radius){
                return true;
            }
        }

        if(level.hasChunkAt(place)){
            Map<Kingdom, Integer> forces = countForces(level, place, radius, 16);
            for(Kingdom kingdom : forces.keySet()){
                if(kingdom != owner && data.isAtWar(kingdom, owner)){
                    return true;
                }
            }
        }
        return false;
    }

}

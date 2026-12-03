package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class and entities
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.KingdomArcherEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomKnightEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
// Minecraft
import com.potato.kingdoms.kingdom_wars.kingdom.road.KingdomRoads;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
// Java
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomArmies {
    public static final int ARMY_COST = 40;
    private static final int MAX_ARMIES = 5;
    private static final int BASE_SOLDIERS = 3;
    private static final int BASE_ARCHER = 1;
    private static final int MAX_ARMY_SOLDIERS = 12;
    private static final int MAX_ARMY_ARCHERS = 6;
    private static final int MAX_ARMY_KNIGHTS = 3;
    private static final double MARCH_SPEED = 1.5;
    private static final double MATERIALIZE_DISTANCE = 64;
    private static final double DEMATERIALIZE_DISTANCE = 96;
    private static final double ARRIVE_DISTANCE = 16;
    public static final double BATTLE_DISTANCE = 64;
    private static final double CASTLE_SPAWN_CLEARANCE = 30;

    private static final double ROAD_MARCH_SPEED = 2.5;

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0){
            return;
        }

        KingdomSavedData data = KingdomSavedData.get(level);

        for(WarParty party : data.getArmies()){
            if(isObsolete(data, party)){
                disband(level, data, party);
            }
            else if(party.present()){
                updatePresent(level, data, party);
            }
            else{
                updateOnPaper(level, data, party);
            }

        }

        resolveBattles(level, data);
    }

    // ===== ARMIES ON PAPER =====
    private static void updateOnPaper(ServerLevel level, KingdomSavedData data, WarParty party){
        BlockPos here = BlockPos.containing(party.x(), 64, party.z());
        if(isPlayerNear(level, party.x(), party.z(), MATERIALIZE_DISTANCE) && level.hasChunkAt(here)){
            materialize(level, data, party);
            return;
        }

        party = KingdomCamps.reinforce(level, data, party);

        party = KingdomCamps.checkCampTarget(level, data, party);
        if(party == null){
            return;
        }

        BlockPos target = party.targetPos();
        double dx = target.getX() - party.x();
        double dz = target.getZ() - party.z();
        double distance = Math.sqrt(dx * dx + dz * dz);

        if(distance <= ARRIVE_DISTANCE){
            if(data.getCamp(party.target()) != null){
                KingdomCamps.attackOnPaper(level, data, party);
            }
            else{
                KingdomWarfare.siegeOnPaper(level, data, party);
            }
            return;
        }

        double speed = KingdomRoads.isOnRoad(level, party.x(), party.z()) ? ROAD_MARCH_SPEED : MARCH_SPEED;
        double newX = party.x() + dx / distance * speed;
        double newZ = party.z() + dz / distance * speed;
        data.updateArmy(party.withPosition(newX, newZ));
    }

    private static void materialize(ServerLevel level, KingdomSavedData data, WarParty party){
        Kingdom kingdom = party.ownerKingdom();
        BlockPos center = spawnCenter(level, data, party);

        for(int i = 0; i < party.size(); i++){
            BlockPos spot = CastleKingdoms.findStandingSpot(level, center, 4);

            EntityType<? extends KingdomSoldierEntity> type;
            if(i < party.soldiers()){
                type = ModEntities.KINGDOM_SOLDIER.get();
            }
            else if(i < party.soldiers() + party.archers()){
                type = ModEntities.KINGDOM_ARCHER.get();
            }
            else{
                type = ModEntities.KINGDOM_KNIGHT.get();
            }

            KingdomSoldierEntity unit = CastleKingdoms.spawnUnit(level, type, kingdom,
                    spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);

            if(unit != null){
                unit.setArmyId(party.id());
                unit.setMarchTarget(party.targetPos());
            }
        }

        data.updateArmy(party.withPresent(true));
    }

    // ===== PRESENT ARMIES =====

    private static void updatePresent(ServerLevel level, KingdomSavedData data, WarParty party){
        if(!level.hasChunkAt(BlockPos.containing(party.x(), 64, party.z()))){
            data.updateArmy(party.withPresent(false));
            return;
        }

        List<KingdomSoldierEntity> members = findMembers(level, party);

        if(members.isEmpty()){
            data.removeArmy(party.id());
            announceTo(level, Component.literal(party.ownerKingdom().getDisplayName()
                            + "'s war party has been destroyed!").withStyle(ChatFormatting.GRAY),
                    party.ownerKingdom(), party.enemyKingdom());
            return;
        }

        int soldiers = 0;
        int archers = 0;
        int knights = 0;
        double sumX = 0;
        double sumZ = 0;
        List<KingdomSoldierEntity> kept = new ArrayList<>();
        for(KingdomSoldierEntity member : members){
            if(member instanceof KingdomKnightEntity){
                if(knights >= party.knights()){
                    member.discard();
                    continue;
                }
                knights++;
            }
            else if(member instanceof KingdomArcherEntity){
                if(archers >= party.archers()){
                    member.discard();
                    continue;
                }
                archers++;
            }
            else{
                if(soldiers >= party.soldiers()){
                    member.discard();
                    continue;
                }
                soldiers++;
            }
            kept.add(member);
            sumX += member.getX();
            sumZ += member.getZ();
        }

        double centerX = sumX / kept.size();
        double centerZ = sumZ / kept.size();
        WarParty updated = party.withTroops(soldiers, archers).withKnights(knights).withPosition(centerX, centerZ);

        if(!isPlayerNear(level, centerX, centerZ, DEMATERIALIZE_DISTANCE)){
            for(KingdomSoldierEntity member : kept){
                member.discard();
            }
            data.updateArmy(updated.withPresent(false));
            return;
        }

        data.updateArmy(updated);

        KingdomWarfare.handleOwnTarget(level, data, updated);

        WarParty current = data.getArmy(party.id());
        if(current == null){
            return;
        }

        current = KingdomCamps.checkCampTarget(level, data, current);
        if(current == null){
            return;
        }

        BlockPos target = current.targetPos();
        int spread = KingdomRuins.spreadRadius(level, data, current);

        for(KingdomSoldierEntity member : kept){
            BlockPos waypoint;
            if(data.hasVillage(target)){
                // Villages: each soldier takes his own post around the square
                waypoint = KingdomWarfare.guardPost(target, member);
            } else if(spread > 0){
                // Camps and structures: surround it
                waypoint = spreadPost(level, target, member, spread);
            } else {
                // Castles: gate, courtyard, throne
                waypoint = KingdomWarfare.approachPoint(level, data, target, member.blockPosition());
            }
            member.setMarchTarget(waypoint);
        }
    }

    private static List<KingdomSoldierEntity> findMembers(ServerLevel level, WarParty party){
        AABB area = new AABB(party.x() - 96, -64, party.z() - 96, party.x() + 96, 320, party.z() + 96);
        return level.getEntitiesOfClass(KingdomSoldierEntity.class, area,
                soldier -> party.id().equals(soldier.getArmyId()));
    }

    // ===== BATTLES ON PAPER =====

    private static void resolveBattles(ServerLevel level, KingdomSavedData data){
        List<WarParty> parties = data.getArmies();

        for(int i = 0; i < parties.size(); i++){
            for(int j = i + 1; j < parties.size(); j++){
                WarParty a = data.getArmy(parties.get(i).id());
                WarParty b = data.getArmy(parties.get(j).id());

                if(a == null || b == null || a.present() || b.present()
                        || !data.isAtWar(a.ownerKingdom(), b.ownerKingdom())){
                    continue;
                }

                double dx = a.x() - b.x();
                double dz = a.z() - b.z();
                if(dx * dx + dz* dz > BATTLE_DISTANCE * BATTLE_DISTANCE){
                    continue;
                }
                double luckA = 0.75 + level.getRandom().nextDouble() * 0.5;
                double luckB = 0.75 + level.getRandom().nextDouble() * 0.5;

                double powerA = a.strength() * luckA * KingdomUpgrades.power(data, a.ownerKingdom());
                double powerB = b.strength() * luckB * KingdomUpgrades.power(data, b.ownerKingdom());

                WarParty winner = (powerA >= powerB) ? a : b;
                WarParty loser = (winner == a) ? b : a;

                data.removeArmy(loser.id());
                WarParty survivor = winner.withLosses((loser.size() + 1) / 2);

                if(survivor.size() > 0){
                    data.updateArmy(survivor);
                }
                else{
                    data.removeArmy(winner.id());
                }

                announceTo(level, Component.literal("⚔ Battle near " + (int) winner.x() + ", " + (int) winner.z()
                                + ": " + winner.ownerKingdom().getDisplayName() + " defeated "
                                + loser.ownerKingdom().getDisplayName() + "'s war party!")
                        .withStyle(winner.ownerKingdom().getColor()), winner.ownerKingdom(), loser.ownerKingdom());
            }
        }
    }

    // ===== RAISING ARMIES =====

    public static void raiseArmies(ServerLevel level, KingdomSavedData data){
        List<Kingdom> order = new ArrayList<>(List.of(Kingdom.values()));
        Util.shuffle(order, level.getRandom());

        for(Kingdom kingdom : order){
            if(data.getCapital(kingdom) == null || data.isThroneEmpty(kingdom)
                    || (data.getEnemiesOf(kingdom).isEmpty() && data.getRebelVillagesNear(kingdom).isEmpty())
                    || data.countArmiesOf(kingdom) >= MAX_ARMIES || !data.trySpendGold(kingdom, ARMY_COST)){
                continue;
            }
            raiseArmy(level, data, kingdom);
        }
    }

    public static WarParty raiseArmy(ServerLevel level, KingdomSavedData data, Kingdom kingdom){
        if(data.getCapital(kingdom) == null){
            return null;
        }

        List<BlockPos> uprisings = data.getRebelVillagesNear(kingdom);
        List<Kingdom> enemies = data.getEnemiesOf(kingdom);
        boolean hasUprisings = !uprisings.isEmpty();
        boolean hasEnemies = !enemies.isEmpty();

        if(!hasUprisings && !hasEnemies){
            return null;
        }

        boolean crushRebels = hasUprisings && (!hasEnemies || level.getRandom().nextBoolean());

        if(crushRebels){
            BlockPos target = uprisings.get(level.getRandom().nextInt(uprisings.size()));
            WarParty party = createParty(data, kingdom, Kingdom.REBELS, target);
            announceTo(level, Component.literal("⚑ " + kingdom.getDisplayName() + " marches to crush the rebellion at "
                            + target.getX() + ", " + target.getZ() + "!").withStyle(kingdom.getColor(), ChatFormatting.BOLD),
                    kingdom, Kingdom.REBELS);
            return party;
        }

        Kingdom enemy = enemies.get(level.getRandom().nextInt(enemies.size()));
        List<BlockPos> villages = data.getVillagesOf(enemy);
        BlockPos target = villages.isEmpty()
                ? data.getCapital(enemy)
                : villages.get(level.getRandom().nextInt(villages.size()));

        WarParty party = createParty(data, kingdom, enemy, target);
        String knightText = party.knights() > 0 ? ", " + party.knights() + " knights" : "";
        announceTo(level, Component.literal("⚑ " + kingdom.getDisplayName() + " raises a war party ("
                        + party.soldiers() + " swordsmen, " + party.archers() + " archers" + knightText
                        + ") and marches on " + enemy.getDisplayName() + "!").withStyle(kingdom.getColor(), ChatFormatting.BOLD),
                kingdom, enemy);

        if(data.hasVillage(target) && data.countArmiesOf(enemy) < MAX_ARMIES && data.trySpendGold(enemy, ARMY_COST)){
            createParty(data, enemy, kingdom, target);
            announceTo(level, Component.literal("⛨ " + enemy.getDisplayName() + " sends soldiers to defend the village at "
                    + target.getX() + ", " + target.getZ() + "!").withStyle(enemy.getColor()), enemy, kingdom);
        }
        return party;
    }

    private static WarParty createParty(KingdomSavedData data, Kingdom owner, Kingdom enemy, BlockPos target){
        BlockPos capital = data.getCapital(owner);
        double startX;
        double startZ;

        BlockPos camp = KingdomCamps.nearestCamp(data, owner, target);
        if(camp != null && camp.distSqr(target) < capital.distSqr(target)){
            startX = camp.getX() + 0.5;
            startZ = camp.getZ() + 0.5;
        }
        else{
            double dx = target.getX() - capital.getX();
            double dz = target.getZ() - capital.getZ();
            double distance = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
            startX = capital.getX() + 0.5 + dx / distance * 40.0;
            startZ = capital.getZ() + 0.5 + dz / distance * 40.0;
        }

        WarParty party = new WarParty(UUID.randomUUID().toString(), owner.name(), enemy.name(),
                startX, startZ, target.asLong(), fullSoldiers(data, owner), fullArchers(data, owner),
                fullKnights(data, owner), false);
        data.updateArmy(party);
        return party;
    }

    // ===== HELPERS =====

    public static void disband(ServerLevel level, KingdomSavedData data, WarParty party){
        if(party.present()){
            for(KingdomSoldierEntity member : findMembers(level, party)){
                member.discard();
            }
        }
        data.removeArmy(party.id());
    }

    public static boolean isPlayerNear(ServerLevel level, double x, double z, double range){
        for(ServerPlayer player : level.players()){
            double dx = player.getX() - x;
            double dz = player.getZ() - z;
            if(dx * dx + dz * dz <= range * range){
                return true;
            }
        }

        return false;
    }

    public static void announce(ServerLevel level, Component message){
        level.getServer().getPlayerList().broadcastSystemMessage(message, false);
    }

    // Sends a message only to players who serve one of these kingdoms
    public static void announceTo(ServerLevel level, Component message, Kingdom... kingdoms){
        for(ServerPlayer player : level.getServer().getPlayerList().getPlayers()){
            Kingdom theirs = PlayerKingdoms.getKingdom(player);
            for(Kingdom kingdom : kingdoms){
                if(theirs == kingdom){
                    player.sendSystemMessage(message);
                    break;
                }
            }
        }
    }

    private static boolean isObsolete(KingdomSavedData data, WarParty party){
        Kingdom owner = party.ownerKingdom();
        Kingdom enemy = party.enemyKingdom();

        if(!data.isAtWar(owner, enemy)){
            return true;
        }
        if(!owner.isRebels() && data.getCapital(owner) == null){
            return true;
        }
        if(!owner.isRebels() && !enemy.isRebels() && data.getCapital(enemy) == null){
            return true;
        }
        return false;
    }

    public static int fullSoldiers(KingdomSavedData data, Kingdom kingdom){
        return Math.min(MAX_ARMY_SOLDIERS, BASE_SOLDIERS + data.getVillagesOf(kingdom).size());
    }

    public static int fullArchers(KingdomSavedData data, Kingdom kingdom){
        return Math.min(MAX_ARMY_ARCHERS, BASE_ARCHER + data.getVillagesOf(kingdom).size());
    }

    private static BlockPos spawnCenter(ServerLevel level, KingdomSavedData data, WarParty party){
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos throne = data.getCapital(kingdom);
            if(throne == null){
                continue;
            }
            double dx = throne.getX() - party.x();
            double dz = throne.getZ() - party.z();
            if(dx * dx + dz * dz <= CASTLE_SPAWN_CLEARANCE * CASTLE_SPAWN_CLEARANCE){
                BlockPos gate = KingdomWarfare.outsideGate(level, throne);
                if(gate != null){
                    return gate;
                }
            }
        }
        return BlockPos.containing(party.x(), 64, party.z());
    }

    public static int fullKnights(KingdomSavedData data, Kingdom kingdom){
        if(KingdomUpgrades.workingLevel(data, kingdom, Upgrade.SMITHY) < Upgrade.MAX_LEVEL
                || KingdomUpgrades.workingLevel(data, kingdom, Upgrade.TRAINING) < Upgrade.MAX_LEVEL){
            return 0;
        }
        return Math.min(MAX_ARMY_KNIGHTS, 1 + data.getVillagesOf(kingdom).size() / 3);
    }

    public static void retarget(ServerLevel level, KingdomSavedData data, WarParty party, BlockPos target){
        // The army's record
        WarParty moved = party.withTarget(target.asLong());
        data.updateArmy(moved);
        // Its soldiers, if it's in the world right now
        if(moved.present()){
            for(KingdomSoldierEntity soldier : findMembers(level, moved)){
                soldier.setMarchTarget(target);
            }
        }
    }

    public static BlockPos spreadPost(ServerLevel level, BlockPos target, KingdomSoldierEntity member, int radius){
        double angle = member.getId() * 2.39996;
        int distance = radius + (member.getId() % 3) - 1;
        int x = target.getX() + (int) Math.round(Math.cos(angle) * distance);
        int z = target.getZ() + (int) Math.round(Math.sin(angle) * distance);

        return new BlockPos(x, KingdomCamps.findGround(level, x, z) + 1, z);
    }

}

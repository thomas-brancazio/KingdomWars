package com.potato.kingdoms.kingdom_wars.kingdom.fort;

// Our main class
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our soldiers, archers, and entity types (the "entity" package)
import com.potato.kingdoms.kingdom_wars.entity.KingdomArcherEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
// Kingdom classes one package up
import com.potato.kingdoms.kingdom_wars.kingdom.Camp;
import com.potato.kingdoms.kingdom_wars.kingdom.CastleKingdoms;
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomArmies;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomCamps;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.WarParty;
// Road classes from the "road" package
import com.potato.kingdoms.kingdom_wars.kingdom.road.KingdomRoads;
import com.potato.kingdoms.kingdom_wars.kingdom.road.Road;
import com.potato.kingdoms.kingdom_wars.kingdom.road.RoadSavedData;
// Minecraft: text colors and formatting
import net.minecraft.ChatFormatting;
// Minecraft: positions and directions
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
// Minecraft: chat messages
import net.minecraft.network.chat.Component;
// Minecraft: "namespace:path" names
import net.minecraft.resources.Identifier;
// Minecraft: the server, and the server-side world
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
// Minecraft: groups of blocks (logs, leaves, planks, wool)
import net.minecraft.tags.BlockTags;
// Minecraft: random numbers
import net.minecraft.util.RandomSource;
// Minecraft: entities, and their types
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
// Minecraft: dye colors
import net.minecraft.world.item.DyeColor;
// Minecraft: the world, blocks, and block states
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
// Minecraft: structure files
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
// Minecraft: boxes and points in space
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
// NeoForge: events
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
// NeoForge: find the running server from anywhere
import net.neoforged.neoforge.server.ServerLifecycleHooks;
// Java collections
import java.util.*;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomForts {
    private static final int MAX_WATCHTOWERS = 3;
    private static final int MAX_OUTPOSTS = 2;

    private static final int GOLD_RESERVE = 100;

    private static final int PLAN_CHANCE = 2;

    private static final int GUARD_COST = 5;

    private static final int ROAD_OFFSET = 12;

    private static final int FRONTIER_DISTANCE = 64;

    private static final int VILLAGE_EDGE = 32;

    private static final int SITE_TRIES = 10;

    private static final double MIN_FROM_VILLAGE = 40;
    private static final double MIN_FROM_CAPITAL = 80;
    private static final double MIN_FROM_FORT = 48;
    private static final double MIN_FROM_CAMP = 40;

    private static final int FOUNDATION = 3;

    private static final int MAX_UNEVEN = 4;

    private static final double PROTECT_RANGE = 80;

    public static final int FORT_MOOD = 5;

    private static final double LEASH = 8;

    private static final String GUARD_TAG = "kingdom_wars.fort_guard";

    private static final String FORT_TAG_PREFIX = "kingdom_wars.fort:";

    private static final int[][] WATCHTOWER_ARCHER_SPOTS = {{2, 12, 2}, {-2, 12, -2}};
    private static final int[][] OUTPOST_SOLDIER_SPOTS = {{0, 0, 0}, {1, 0, 3}, {-2, 0, 4}};
    private static final int[][] OUTPOST_ARCHER_SPOTS = {{4, 4, -4}};

    private static final Set<String> SPOTTED = new HashSet<>();

    public static void planForts(ServerLevel level, KingdomSavedData data){
        FortSavedData forts = FortSavedData.get(level);
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null || data.isThroneEmpty(kingdom)){
                continue;
            }
            //rehireGuards(data, forts, kingdom);

            if(!data.getEnemiesOf(kingdom).isEmpty()){
                continue;
            }

            if(level.getRandom().nextInt(PLAN_CHANCE) != 0){
                continue;
            }
            FortType type = chooseType(level.getRandom(), forts, kingdom);

            if(type == null || data.getGold(kingdom) < type.cost() + GOLD_RESERVE){
                continue;
            }

            Fort fort = chooseSite(level, data, forts, kingdom, type);
            if(fort == null || !data.trySpendGold(kingdom, type.cost())){
                continue;
            }

            forts.updateFort(fort);

            KingdomArmies.announce(level, Component.literal("🏰 " + kingdom.getDisplayName() + " is building a "
                            + type.file() + " near " + fort.center().getX() + ", " + fort.center().getZ() + ".")
                    .withStyle(kingdom.getColor()));
        }
    }

    private static FortType chooseType(RandomSource random, FortSavedData forts, Kingdom kingdom){
        List<FortType> wanted = new ArrayList<>();
        if(forts.countOf(kingdom, FortType.WATCHTOWER) < MAX_WATCHTOWERS){
            wanted.add(FortType.WATCHTOWER);
        }
        if(forts.countOf(kingdom, FortType.OUTPOST) < MAX_OUTPOSTS){
            wanted.add(FortType.OUTPOST);
        }
        if(wanted.isEmpty()){
            return null;
        }
        return wanted.get(random.nextInt(wanted.size()));
    }

    public static Fort chooseSite(ServerLevel level, KingdomSavedData data, FortSavedData forts, Kingdom kingdom, FortType type){
        return type == FortType.WATCHTOWER
                ? chooseRoadsideSite(level, data, forts, kingdom)
                : chooseFrontierSite(level, data, forts, kingdom);
    }

    private static Fort chooseRoadsideSite(ServerLevel level, KingdomSavedData data, FortSavedData forts, Kingdom kingdom){
        RandomSource random = level.getRandom();
        List<Road> roads = new ArrayList<>();
        for(Road road : RoadSavedData.get(level).getRoads()){
            if(road.owner().equals(kingdom.name())){
                roads.add(road);
            }
        }
        if(roads.isEmpty()){
            return null;
        }
        for(int i = 0; i < SITE_TRIES; i++){
            Road road = roads.get(random.nextInt(roads.size()));
            BlockPos from = BlockPos.of(road.from());
            BlockPos to = BlockPos.of(road.to());

            double along = 0.3 + random.nextDouble() * 0.4;
            double x = from.getX() + (to.getX() - from.getX()) * along;
            double z = from.getZ() + (to.getZ() - from.getZ()) * along;

            double dx = to.getX() - from.getX();
            double dz = to.getZ() - from.getZ();
            double length = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));

            int side = random.nextBoolean() ? 1 : -1;

            double sideX = -dz / length * side;
            double sideZ = dx / length * side;

            BlockPos site = BlockPos.containing(x + sideX * ROAD_OFFSET, from.getY(), z + sideZ * ROAD_OFFSET);
            BlockPos roadPoint = BlockPos.containing(x, from.getY(), z);

            if(isClear(data, forts, site)){
                return new Fort(kingdom.name(), FortType.WATCHTOWER.name(), site.asLong(), roadPoint.asLong(),
                        false, FortType.WATCHTOWER.soldiers(), FortType.WATCHTOWER.archers());
            }
        }
        return null;
    }

    public static Fort chooseFrontierSite(ServerLevel level, KingdomSavedData data, FortSavedData forts, Kingdom kingdom){
        RandomSource random = level.getRandom();
        BlockPos capital = data.getCapital(kingdom);
        List<BlockPos> villages = new ArrayList<>(data.getVillagesOf(kingdom));
        villages.sort(Comparator.comparingDouble(village -> -flatDistance(village, capital)));

        for(int i = 0; i < Math.min(SITE_TRIES, villages.size()); i++){
            BlockPos village = villages.get(i);
            double angle = Math.atan2(village.getZ() - capital.getZ(), village.getX() - capital.getX());
            angle += (random.nextDouble() - 0.5) * 0.8;

            double dirX = Math.cos(angle);
            double dirZ = Math.sin(angle);

            BlockPos site = BlockPos.containing(village.getX() + dirX * FRONTIER_DISTANCE, village.getY(),
                    village.getZ() + dirZ * FRONTIER_DISTANCE);
            BlockPos edge = BlockPos.containing(village.getX() + dirX * VILLAGE_EDGE, village.getY(),
                    village.getZ() + dirZ * VILLAGE_EDGE);

            if(isClear(data, forts, site)){
                return new Fort(kingdom.name(), FortType.OUTPOST.name(), site.asLong(), edge.asLong(),
                        false, FortType.OUTPOST.soldiers(), FortType.OUTPOST.archers());
            }
        }
        return null;
    }

    private static boolean isClear(KingdomSavedData data, FortSavedData forts, BlockPos site){
        if(data.findNearestVillage(site, MIN_FROM_VILLAGE) != null){
            return false;
        }
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos capital = data.getCapital(kingdom);
            if(capital != null && flatDistance(capital, site) < MIN_FROM_CAPITAL){
                return false;
            }
        }
        for(Camp camp : data.getCamps()){
            if(flatDistance(camp.center(), site) < MIN_FROM_CAMP){
                return false;
            }
        }
        for(Fort other : forts.getForts()){
            if(flatDistance(other.center(), site) < MIN_FROM_FORT){
                return false;
            }
        }

        return true;
    }

    private static double flatDistance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }


}

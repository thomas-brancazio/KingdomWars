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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
// Minecraft: structure files
import net.minecraft.world.level.levelgen.structure.Structure;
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
    private static final int MAX_OUTPOSTS = 3;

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
    private static final int[][] OUTPOST_SOLDIER_SPOTS = {{0, 0, 0}, {1, 0, 3}, {-2, 0, 4}, {2, 0, -1}};
    private static final int[][] OUTPOST_ARCHER_SPOTS = {{4, 4, -4}, {3, 4, -5}, {5, 4, -5}};

    private static final Set<Long> BAD_SITES = new HashSet<>();
    private static final Set<String> SPOTTED = new HashSet<>();

    private static final int TOWN_GUARDS = 4;
    private static final double TOWN_RANGE = 48;
    private static final String TOWN_TAG_PREFIX = "kingdom_wars.town:";
    private static final int[][] TOWN_SPOTS = {{5, 5}, {-5, -5}, {5, -5}, {-5, 5}};

    public static void planForts(ServerLevel level, KingdomSavedData data){
        FortSavedData forts = FortSavedData.get(level);
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null || data.isThroneEmpty(kingdom)){
                continue;
            }
            rehireGuards(data, forts, kingdom);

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

            if (fort == null) {
                FortType other = (type == FortType.WATCHTOWER) ? FortType.OUTPOST : FortType.WATCHTOWER;
                int max = (other == FortType.WATCHTOWER) ? MAX_WATCHTOWERS : MAX_OUTPOSTS;
                if (forts.countOf(kingdom, other) < max && data.getGold(kingdom) >= other.cost() + GOLD_RESERVE) {
                    type = other;
                    fort = chooseSite(level, data, forts, kingdom, type);
                }
            }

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
            BlockPos from = road.fromPos();
            BlockPos to = road.toPos();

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

    private static Fort chooseFrontierSite(ServerLevel level, KingdomSavedData data, FortSavedData forts, Kingdom kingdom) {
        RandomSource random = level.getRandom();
        BlockPos capital = data.getCapital(kingdom);
        List<BlockPos> villages = new ArrayList<>(data.getVillagesOf(kingdom));
        villages.sort(Comparator.comparingDouble(village -> -flatDistance(village, capital)));
        List<BlockPos> frontier = new ArrayList<>(villages.subList(0, Math.max(1, (villages.size() + 1) / 2)));
        Collections.shuffle(frontier, new Random(random.nextLong()));

        for (BlockPos village : frontier) {
            double outward = Math.atan2(village.getZ() - capital.getZ(), village.getX() - capital.getX());
            for (int attempt = 0; attempt < 4; attempt++) {
                double angle = outward + (random.nextDouble() - 0.5) * 1.8;
                double distance = FRONTIER_DISTANCE - 8 + random.nextInt(25);
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                BlockPos site = BlockPos.containing(village.getX() + dirX * distance, village.getY(),
                        village.getZ() + dirZ * distance);
                BlockPos edge = BlockPos.containing(village.getX() + dirX * VILLAGE_EDGE, village.getY(),
                        village.getZ() + dirZ * VILLAGE_EDGE);
                if (isClear(data, forts, site)) {
                    return new Fort(kingdom.name(), FortType.OUTPOST.name(), site.asLong(), edge.asLong(),
                            false, FortType.OUTPOST.soldiers(), FortType.OUTPOST.archers());
                }
            }
        }
        return null;
    }

    private static boolean isClear(KingdomSavedData data, FortSavedData forts, BlockPos site){
        if (BAD_SITES.contains(chunkKey(site))) {
            return false;
        }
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

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0) {
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        FortSavedData forts = FortSavedData.get(level);
        SPOTTED.removeIf(key -> data.getArmy(key.substring(key.indexOf('/') + 1)) == null);

        for (Fort fort : forts.getForts()) {
            if (data.getCapital(fort.ownerKingdom()) == null) {
                forts.removeFort(fort);
                continue;
            }

            spotArmies(level, data, fort);

            BlockPos center = fort.center();
            int reach = fort.fortType().size() / 2 + 8;
            if (!level.hasChunksAt(center.getX() - reach, center.getZ() - reach, center.getX() + reach, center.getZ() + reach)) {
                continue;
            }
            if (!fort.built()) {
                build(level, data, forts, fort);
            } else {
                postGuards(level, data, fort);
            }
        }
    }

    // ===== BUILDING =====

    private static void build(ServerLevel level, KingdomSavedData data, FortSavedData forts, Fort fort){
        FortType type = fort.fortType();
        BlockPos center = fort.center();

        int half = type.size() / 2;

        if(!level.hasChunkAt(fort.pathEnd())){
            return;
        }

        int groundY = checkSite(level, center, half);
        if(groundY == Integer.MIN_VALUE){
            data.addGold(fort.ownerKingdom(), type.cost());
            forts.removeFort(fort);
            BAD_SITES.add(chunkKey(center));
            Kingdom_wars.LOGGER.info("Fort site at " + center.getX() + ", " + center.getZ() + " was unsuitable, cancelled.");
            return;
        }

        Identifier id = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "fort/" + type.file());
        Optional<StructureTemplate> template = level.getStructureTemplateManager().get(id);
        if(template.isEmpty()){
            Kingdom_wars.LOGGER.error("Could not find the fort structure: " + id);
            return;
        }

        clearTree(level, center, half, groundY);

        Direction facing = fort.facing();
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotationFor(facing))
                .setRotationPivot(new BlockPos(half, 0 , half));


        BlockPos corner = new BlockPos(center.getX() - half, groundY - FOUNDATION, center.getZ() - half);
        template.get().placeInWorld(level, corner, corner, settings, level.getRandom(), Block.UPDATE_ALL);

        paint(level, corner, type.size(), dyeOf(fort.ownerKingdom()));

        BlockPos door = center.relative(facing, half + 1);
        KingdomRoads.layPath(level, door, fort.pathEnd());

        forts.removeFort(fort);
        forts.updateFort(fort.asBuilt(groundY + 1));
    }

    private static int checkSite(ServerLevel level, BlockPos center, int half){
        int[][] samples = {{0, 0}, {-half, -half}, {half, -half}, {-half, half}, {half, half}};
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        for(int[] sample : samples){
            int x = center.getX() + sample[0];
            int z = center.getZ() + sample[1];
            int y = KingdomCamps.findGround(level, x, z);
            BlockState ground = level.getBlockState(new BlockPos(x, y, z));
            if(!ground.getFluidState().isEmpty()){
                return Integer.MIN_VALUE;
            }
            if(isBuiltBlock(ground)){
                return Integer.MIN_VALUE;
            }
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }

        int allowed = MAX_UNEVEN + (half - 4);
        if(highest - lowest > allowed){
            return Integer.MIN_VALUE;
        }

        return KingdomCamps.findGround(level, center.getX(), center.getZ());
    }

    private static boolean isBuiltBlock(BlockState state) {
        return state.is(BlockTags.PLANKS) || state.is(BlockTags.WOOL) || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.COBBLESTONE) || state.is(Blocks.STONE_BRICKS);
    }

    private static void clearTree(ServerLevel level, BlockPos center, int half, int groundY){
        BlockPos from = new BlockPos(center.getX() - half, groundY + 1, center.getZ() - half);
        BlockPos to = new BlockPos(center.getX() + half, groundY + 30, center.getZ() + half);
        for(BlockPos pos : BlockPos.betweenClosed(from, to)){
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static Rotation rotationFor(Direction facing){
        return switch (facing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static void paint(ServerLevel level, BlockPos corner, int size, DyeColor color){
        for(BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(size - 1, 25, size - 1))){
            BlockState state = level.getBlockState(pos);
            if(state.is(Blocks.WOOL.red())){
                level.setBlock(pos, Blocks.WOOL.pick(color).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            else if(state.is(Blocks.WALL_BANNER.red())){
                BlockState banner = Blocks.WALL_BANNER.pick(color).defaultBlockState().setValue(WallBannerBlock.FACING, state.getValue(WallBannerBlock.FACING));
                level.setBlock(pos, banner, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static DyeColor dyeOf(Kingdom kingdom) {
        return switch (kingdom.getColor()) {
            case BLUE, DARK_BLUE, AQUA, DARK_AQUA -> DyeColor.BLUE;
            case GREEN, DARK_GREEN -> DyeColor.GREEN;
            case GOLD, YELLOW -> DyeColor.YELLOW;
            case DARK_PURPLE, LIGHT_PURPLE -> DyeColor.PURPLE;
            case GRAY, DARK_GRAY, BLACK -> DyeColor.GRAY;
            case WHITE -> DyeColor.WHITE;
            default -> DyeColor.RED;
        };
    }

    // ===== GUARDS =====

    private static void postGuards(ServerLevel level, KingdomSavedData data, Fort fort){
        String tag = FORT_TAG_PREFIX + fort.pos();
        AABB area = new AABB(fort.center()).inflate(32, 24, 32);
        List<KingdomSoldierEntity> swordsmen = new ArrayList<>();
        List<KingdomSoldierEntity> archers = new ArrayList<>();
        for(KingdomSoldierEntity guard : level.getEntitiesOfClass(KingdomSoldierEntity.class, area,
                soldier -> soldier.isAlive() && soldier.entityTags().contains(tag))){
            if(guard.getKingdom() != fort.ownerKingdom()){
                guard.discard();
                continue;
            }
            if(guard instanceof KingdomArcherEntity){
                archers.add(guard);
            } else {
                swordsmen.add(guard);
            }
        }

        boolean tower = fort.fortType() == FortType.WATCHTOWER;
        int[][] soldierSpots = tower ? new int[0][] : OUTPOST_SOLDIER_SPOTS;
        int[][] archerSpots = tower ? WATCHTOWER_ARCHER_SPOTS : OUTPOST_ARCHER_SPOTS;

        // An outpost sends some swordsmen to stand by in its village; the rest stay home
        BlockPos town = townOf(data, fort);
        int inTown = (town == null) ? 0 : Math.min(TOWN_GUARDS, fort.soldiers());

        match(level, fort, tag, swordsmen, fort.soldiers() - inTown, ModEntities.KINGDOM_SOLDIER.get(), soldierSpots);
        match(level, fort, tag, archers, fort.archers(), ModEntities.KINGDOM_ARCHER.get(), archerSpots);
        // And the ones in town
        postTownGuards(level, fort, town, inTown);
    }

    private static void match(ServerLevel level, Fort fort, String tag, List<KingdomSoldierEntity> present,
                              int wanted, EntityType<? extends KingdomSoldierEntity> type, int[][] spots){
        for(int i = wanted; i < present.size(); i++){
            present.get(i).discard();
        }

        for(int i = 0; i < Math.min(wanted, present.size()); i++){
            keepAtPost(present.get(i), spotFor(fort, spots, i));
        }

        for(int i = present.size(); i < wanted; i++){
            BlockPos spot = spotFor(fort, spots, i);
            KingdomSoldierEntity guard = CastleKingdoms.spawnUnit(level, type, fort.ownerKingdom(),
                    spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            if(guard != null){
                guard.addTag(GUARD_TAG);
                guard.addTag(tag);
                guard.setPersistenceRequired();
            }
        }
    }

    private static BlockPos spotFor(Fort fort, int[][] spots, int i) {
        int[] spot = spots[i % spots.length];
        BlockPos offset = new BlockPos(spot[0], spot[1], spot[2]).rotate(rotationFor(fort.facing()));
        return fort.center().offset(offset);
    }

    private static void keepAtPost(KingdomSoldierEntity guard, BlockPos spot){
        if(guard.getTarget() != null){
            return;
        }

        Vec3 post = Vec3.atBottomCenterOf(spot);
        if(guard.position().distanceToSqr(post) <= LEASH * LEASH){
            return;
        }

        if(guard instanceof KingdomArcherEntity && guard.getY() < spot.getY() - 3){
            guard.teleportTo(post.x, post.y, post.z);
            return;
        }

        guard.getNavigation().moveTo(post.x, post.y, post.z, 1.0);
    }

    private static Fort fortOf(ServerLevel level, Entity guard){
        for(String tag : guard.entityTags()){
            String number = null;
            if(tag.startsWith(FORT_TAG_PREFIX)){
                number = tag.substring(FORT_TAG_PREFIX.length());
            } else if(tag.startsWith(TOWN_TAG_PREFIX)){
                number = tag.substring(TOWN_TAG_PREFIX.length());
            }
            if(number != null){
                return FortSavedData.get(level).getFort(Long.parseLong(number));
            }
        }
        return null;
    }

    public static boolean isOrphanGuard(ServerLevel level, Entity guard){
        return guard.entityTags().contains(GUARD_TAG) && fortOf(level, guard) == null;
    }

    public static void onGuardDied(ServerLevel level, KingdomSoldierEntity guard){
        Fort fort = fortOf(level, guard);
        if(fort == null){
            return;
        }
        Fort fewer = (guard instanceof KingdomArcherEntity)
                ? fort.withGuards(fort.soldiers(), Math.max(0, fort.archers() - 1))
                : fort.withGuards(Math.max(0, fort.soldiers() - 1), fort.archers());
        FortSavedData.get(level).updateFort(fewer);
    }

    private static void rehireGuards(KingdomSavedData data, FortSavedData forts, Kingdom kingdom){
        for(Fort fort : forts.getFortsOf(kingdom)){
            FortType type = fort.fortType();
            int missing = (type.soldiers() - fort.soldiers()) + (type.archers() - fort.archers());
            if(missing <= 0 || !data.trySpendGold(kingdom, missing * GUARD_COST)){
                continue;
            }
            forts.updateFort(fort.withGuards(type.soldiers(), type.archers()));
        }
    }

    private static void spotArmies(ServerLevel level, KingdomSavedData data, Fort fort){
        Kingdom owner = fort.ownerKingdom();
        BlockPos center = fort.center();
        double sight = fort.fortType().sight();
        for(WarParty party : data.getArmies()){
            Kingdom marcher = party.ownerKingdom();
            if(marcher == owner || !(data.getEnemiesOf(owner).contains(marcher) || marcher.isRebels())){
                continue;
            }
            double dx = party.x() - center.getX();
            double dz = party.z() - center.getZ();
            if (dx * dx + dz * dz > sight * sight) {
                continue;
            }
            if(!SPOTTED.add(fort.pathTo() + "/" + party.id())){
                continue;
            }

            BlockPos target = party.targetPos();
            KingdomArmies.announce(level, Component.literal("👁 " + owner.getDisplayName() + "'s " + fort.fortType().file()
                            + " spots " + marcher.getDisplayName() + "'s army of " + party.size() + " near "
                            + (int) party.x() + ", " + (int) party.z() + ", marching on " + target.getX() + ", " + target.getZ() + "!")
                    .withStyle(owner.getColor(), ChatFormatting.BOLD));
        }
    }

    public static double defenseBonus(ServerLevel level, Kingdom holder, BlockPos target){
        double bonus = 0;
        for(Fort fort : FortSavedData.get(level).getFortsOf(holder)){
            if(flatDistance(fort.center(), target) <= PROTECT_RANGE){
                bonus += fort.soldiers() + fort.archers();
            }
        }
        return bonus;
    }

    public static String guardedBy(Kingdom kingdom, BlockPos village){
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if(server == null){
            return null;
        }
        for (Fort fort : FortSavedData.get(server.overworld()).getFortsOf(kingdom)) {
            if (flatDistance(fort.center(), village) <= PROTECT_RANGE) {
                return fort.fortType().file();
            }
        }
        return null;
    }

    private static long chunkKey(BlockPos pos) {
        long chunkX = pos.getX() >> 4;
        long chunkZ = pos.getZ() >> 4;
        return (chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public static int maxOf(FortType type) {
        return type == FortType.WATCHTOWER ? MAX_WATCHTOWERS : MAX_OUTPOSTS;
    }

    public static BlockPos townOf(KingdomSavedData data, Fort fort){
        if(fort.fortType() != FortType.OUTPOST){
            return null;
        }
        BlockPos best = null;
        double bestDistance = TOWN_RANGE;
        for(BlockPos village : data.getVillagesOf(fort.ownerKingdom())){
            double distance = flatDistance(village, fort.pathEnd());
            if(distance < bestDistance){
                bestDistance = distance;
                best = village;
            }
        }
        return best;
    }

    private static void postTownGuards(ServerLevel level, Fort fort, BlockPos town, int wanted){
        String tag = TOWN_TAG_PREFIX + fort.pos();
        AABB area = new AABB(fort.pathEnd()).inflate(TOWN_RANGE + 32, 32, TOWN_RANGE + 32);
        List<KingdomSoldierEntity> present = new ArrayList<>(level.getEntitiesOfClass(KingdomSoldierEntity.class, area,
                soldier -> soldier.isAlive() && soldier.entityTags().contains(tag)));
        present.removeIf(guard -> {
            if(guard.getKingdom() != fort.ownerKingdom()){
                guard.discard();
                return true;
            }
            return false;
        });
        for(int i = wanted; i < present.size(); i++){
            present.get(i).discard();
        }
        if(town == null || !level.hasChunkAt(town)){
            return;
        }

        for(int i = present.size(); i < wanted; i++){
            BlockPos spot = townSpot(level, town, i);
            KingdomSoldierEntity guard = CastleKingdoms.spawnUnit(level, ModEntities.KINGDOM_SOLDIER.get(),
                    fort.ownerKingdom(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            if(guard != null){
                guard.addTag(GUARD_TAG);
                guard.addTag(tag);
                guard.setPersistenceRequired();
            }
        }
    }

    private static BlockPos townSpot(ServerLevel level, BlockPos town, int i){
        int[] spot = TOWN_SPOTS[i % TOWN_SPOTS.length];
        int x = town.getX() + spot[0];
        int z = town.getZ() + spot[1];
        return new BlockPos(x, KingdomCamps.findGround(level, x, z) + 1, z);
    }
}

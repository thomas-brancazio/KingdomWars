package com.potato.kingdoms.kingdom_wars.kingdom.road;

// Our main class
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Minecraft
import com.potato.kingdoms.kingdom_wars.kingdom.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
// Java
import java.util.Comparator;
import java.util.List;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomRoads {
    private static final int ROAD_COST = 15;
    private static final int ROAD_SAVING = 40;

    private static final int VILLAGE_EDGE = 25;
    private static final int CASTLE_EDGE = 24;

    private static final int SECTIONS_PER_SECOND = 10;

    private static final int LANTERN_SPACING = 24;

    private static final double ROAD_WIDTH = 4;

    private static final int CLEAR_HEIGHT = 12;

    private static final int HOLE_DEPTH = 3;
    private static final int PILLAR_SPACING = 4;

    private static final int MAX_BRIDGE = 40;

    private static final int VALLEY_DEPTH = 8;
    private static final int PIT_LENGTH = 8;
    private static final int NO_VALLEY = -1;
    private static final int NOT_LOADED = -2;

    public static void planRoads(ServerLevel level, KingdomSavedData data){
        RoadSavedData roads = RoadSavedData.get(level);
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null || data.isThroneEmpty(kingdom)){
                continue;
            }
            if(data.getGold(kingdom) < ROAD_COST + ROAD_SAVING){
                continue;
            }
            if(planNextRoad(level, data, roads, kingdom)){
                data.trySpendGold(kingdom, ROAD_COST);
            }
        }
    }

    public static boolean planNextRoad(ServerLevel level, KingdomSavedData data, RoadSavedData roads, Kingdom kingdom){
        if (!data.getEnemiesOf(kingdom).isEmpty()) {
            return false;
        }

        BlockPos capital = data.getCapital(kingdom);
        List<BlockPos> villages = data.getVillagesOf(kingdom);
        villages.sort(Comparator.comparingDouble(village -> village.distSqr(capital)));

        for(int i = 0; i < villages.size(); i++){
            BlockPos village = villages.get(i);
            BlockPos nearest = capital;
            for(int j = 0; j < i; j++){
                if(villages.get(j).distSqr(village) < nearest.distSqr(village)){
                    nearest = villages.get(j);
                }
            }
            if(roads.hasRoad(nearest, village)){
                continue;
            }
            roads.addRoad(new Road(kingdom.name(), nearest.asLong(), village.asLong(), 0L));
            KingdomArmies.announce(level, Component.literal("🛤 " + kingdom.getDisplayName()
                            + " begins a road to the village at " + village.getX() + ", " + village.getZ() + ".")
                    .withStyle(kingdom.getColor()));
            return true;
        }
        return false;
    }

    // ===== THE ROAD'S PATH =====

    private static int edgeOf(KingdomSavedData data, BlockPos place){
        return data.getCapitalOwner(place) != null ? CASTLE_EDGE : VILLAGE_EDGE;
    }

    private static BlockPos[] endsOf(KingdomSavedData data, Road road){
        BlockPos a = road.fromPos();
        BlockPos b = road.toPos();
        double dx = b.getX() - a.getX();
        double dz = b.getZ() - a.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        int edgeA = edgeOf(data, a);
        int edgeB = edgeOf(data, b);

        if(length <= edgeA + edgeB){
            return null;
        }

        BlockPos start = BlockPos.containing(a.getX() + dx / length * edgeA, a.getY(), a.getZ() + dz / length * edgeA);
        BlockPos end = BlockPos.containing(b.getX() - dx / length * edgeB, b.getY(), b.getZ() - dz / length * edgeB);

        return new BlockPos[]{start, end};
    }

    public static int stepsOf(BlockPos start, BlockPos end){
        return Math.max(Math.abs(end.getX() - start.getX()), Math.abs(end.getZ() - start.getZ()));
    }

    public static BlockPos pointAt(BlockPos start, BlockPos end, int steps, int step){
        int x = start.getX() + Math.round((float) (end.getX() - start.getX()) * step / steps);
        int z = start.getZ() + Math.round((float) (end.getZ() - start.getZ()) * step / steps);
        return new BlockPos(x, start.getY(), z);
    }

    public static int sectionsOf(KingdomSavedData data, Road road){
        BlockPos[] ends = endsOf(data, road);
        if(ends == null){
            return 0;
        }
        int blocks = stepsOf(ends[0], ends[1]) + 1;
        int sections = (blocks + Road.SECTION_LENGTH - 1) / Road.SECTION_LENGTH;
        return Math.min(sections, Road.MAX_SECTIONS);
    }

    // ===== EVERY SECOND: lay any section whose land is loaded =====

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        RoadSavedData roads = RoadSavedData.get(level);
        int budget = SECTIONS_PER_SECOND;

        for(Road road : roads.getRoads()){
            BlockPos[] ends = endsOf(data, road);
            if(ends == null){
                continue;
            }
            int steps = stepsOf(ends[0], ends[1]);
            int sections = sectionsOf(data, road);

            for(int section = 0; section < sections; section++){
                if(road.isPaved(section)){
                    continue;
                }
                int first = section * Road.SECTION_LENGTH;
                int last = Math.min(steps, first + Road.SECTION_LENGTH - 1);
                BlockPos p0 = pointAt(ends[0], ends[1], steps, first);
                BlockPos p1 = pointAt(ends[0], ends[1], steps, last);

                if(!level.hasChunksAt(Math.min(p0.getX(), p1.getX()) - 3, Math.min(p0.getZ(), p1.getZ()) - 3,
                        Math.max(p0.getX(), p1.getX()) + 3, Math.max(p0.getZ(), p1.getZ()) + 3)){
                    continue;
                }

                if(!paveSection(level, data, ends[0], ends[1], steps, first, last)){
                    continue;
                }
                road = road.withPaved(section);
                roads.updateRoad(road);
                budget--;
                if(budget == 0){
                    return;
                }
            }
        }
    }

    // Lays one section of road. Returns false if it must wait for the land ahead to load
    private static boolean paveSection(ServerLevel level, KingdomSavedData data, BlockPos start, BlockPos end,
                                       int steps, int first, int last){
        boolean alongX = Math.abs(end.getX() - start.getX()) >= Math.abs(end.getZ() - start.getZ());
        BlockPos before = pointAt(start, end, steps, Math.max(0, first - 1));
        int beforeY = KingdomCamps.findGround(level, before.getX(), before.getZ());
        boolean beforeIsBuilding = isBuilding(level.getBlockState(new BlockPos(before.getX(), beforeY, before.getZ())));
        int roadY = beforeIsBuilding ? Integer.MIN_VALUE : beforeY;

        int step = first;
        while(step <= last){
            BlockPos point = pointAt(start, end, steps, step);
            int groundY = KingdomCamps.findGround(level, point.getX(), point.getZ());
            BlockPos ground = new BlockPos(point.getX(), groundY, point.getZ());
            BlockState groundState = level.getBlockState(ground);

            if(isBuilding(groundState)){
                step++;
                continue;
            }

            boolean water = !groundState.getFluidState().isEmpty();

            if(isNearSettlement(data, point) && !water){
                step++;
                continue;
            }

            if(roadY == Integer.MIN_VALUE){
                roadY = groundY;
            }

            if(groundY < roadY || water){
                int far = findValleyEnd(level, start, end, steps, step, roadY);
                if(far == NOT_LOADED){
                    return false;
                }
                if(far != NO_VALLEY){
                    BlockPos farPoint = pointAt(start, end, steps, far);
                    int farY = KingdomCamps.findGround(level, farPoint.getX(), farPoint.getZ());
                    int span = far - step + 1;
                    for(int b = step; b < far; b++){
                        int deckY = roadY + Math.round((float) (farY - roadY) * (b - step + 1) / span);
                        BlockPos p = pointAt(start, end, steps, b);
                        buildBridge(level, new BlockPos(p.getX(), deckY, p.getZ()), alongX, b, true);
                    }
                    roadY = farY;
                    step = far;
                    continue;
                }
            }

            if(water){
                buildBridge(level, ground, alongX, step, false);
                roadY = groundY;
                step++;
                continue;
            }

            roadY = paveStep(level, point, alongX, step);
            step++;
        }
        return true;
    }

    private static boolean isNearSettlement(KingdomSavedData data, BlockPos point){
        BlockPos village = data.findNearestVillage(point, VILLAGE_EDGE + 200);
        if(village != null){
            double dx = village.getX() - point.getX();
            double dz = village.getZ() - point.getZ();
            if(dx * dx + dz * dz < VILLAGE_EDGE * VILLAGE_EDGE){
                return true;
            }
        }
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos capital = data.getCapital(kingdom);
            if(capital != null && Math.abs(capital.getX() - point.getX()) <= CASTLE_EDGE
                    && Math.abs(capital.getZ() - point.getZ()) <= CASTLE_EDGE){
                return true;
            }
        }
        return false;
    }

    public static int paveStep(ServerLevel level, BlockPos point, boolean alongX, int step){
        int middleY = KingdomCamps.findGround(level, point.getX(), point.getZ());
        BlockPos middle = new BlockPos(point.getX(), middleY, point.getZ());

        for(int side = -2; side <= 2; side++){
            BlockPos column = sideways(point, alongX, side);
            int y = KingdomCamps.findGround(level, column.getX(), column.getZ());
            clearAbove(level, new BlockPos(column.getX(), y, column.getZ()));
        }

        for(int side = -1; side <= 1; side++){
            BlockPos column = sideways(point, alongX, side);
            int y = KingdomCamps.findGround(level, column.getX(), column.getZ());
            BlockPos ground = new BlockPos(column.getX(), y, column.getZ());

            clearAbove(level, ground);
            BlockState state = level.getBlockState(ground);

            if(isEarth(state)){
                level.setBlock(ground, Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_ALL);
            }
            else if(isSand(state)){
                level.setBlock(ground, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL);
            }
            else if(isRock(state)){
                level.setBlock(ground, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        if(step % LANTERN_SPACING == 0){
            BlockPos column = sideways(point, alongX, 2);
            int y = KingdomCamps.findGround(level, column.getX(), column.getZ());
            BlockPos ground = new BlockPos(column.getX(), y, column.getZ());
            BlockState below = level.getBlockState(ground);
            // Any solid ground (not water), with two free blocks above for the post and the lantern
            if(below.isSolid() && below.getFluidState().isEmpty()
                    && level.getBlockState(ground.above()).canBeReplaced()
                    && level.getBlockState(ground.above(2)).canBeReplaced()){
                level.setBlock(ground.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(ground.above(2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        return middleY;
    }

    private static BlockPos sideways(BlockPos point, boolean alongX, int side){
        return alongX ? point.offset(0, 0, side) : point.offset(side, 0, 0);
    }

    private static void clearAbove(ServerLevel level, BlockPos ground){
        for(int up = 1; up <= CLEAR_HEIGHT; up++){
            BlockPos pos = ground.above(up);
            BlockState state = level.getBlockState(pos);
            if(!state.getFluidState().isEmpty() || state.isAir()){
                continue;
            }
            boolean plant = up <= 2 && state.canBeReplaced();
            if(plant || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)){
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    // ===== ARMIES ON ROADS =====

    public static boolean isOnRoad(ServerLevel level, double x, double z){
        for(Road road : RoadSavedData.get(level).getRoads()){
            if(distanceToRoad(road, x, z) <= ROAD_WIDTH){
                return true;
            }
        }
        return false;
    }

    private static double[] closestOnRoad(Road road, double x, double z){
        BlockPos a = road.fromPos();
        BlockPos b = road.toPos();
        double abX = b.getX() - a.getX();
        double abZ = b.getZ() - a.getZ();
        double lengthSqr = abX * abX + abZ * abZ;
        double along = lengthSqr == 0 ? 0 : ((x - a.getX()) * abX + (z - a.getZ()) * abZ) / lengthSqr;
        along = Math.clamp(along, 0.0, 1.0);
        return new double[]{a.getX() + abX * along, a.getZ() + abZ * along};
    }

    private static double distanceToRoad(Road road, double x, double z){
        double[] closest = closestOnRoad(road, x, z);
        double dx = x - closest[0];
        double dz = z - closest[1];
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static BlockPos closestRoadPoint(ServerLevel level, double x, double z, double maxDistance){
        BlockPos best = null;
        double bestDistance = maxDistance;
        for(Road road : RoadSavedData.get(level).getRoads()){
            double[] closest = closestOnRoad(road, x, z);
            double dx = x - closest[0];
            double dz = z - closest[1];
            double distance = Math.sqrt(dx * dx + dz * dz);
            if(distance < bestDistance) {
                bestDistance = distance;
                best = BlockPos.containing(closest[0], 64, closest[1]);
            }
        }
        return best;
    }

    private static boolean isEarth(BlockState state){
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.MYCELIUM);
    }

    private static boolean isSand(BlockState state){
        return state.is(BlockTags.SAND) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND);
    }

    private static boolean isRock(BlockState state){
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.STONE) || state.is(Blocks.GRANITE)
                || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE) || state.is(Blocks.TUFF)
                || state.is(Blocks.DEEPSLATE) || state.is(Blocks.CALCITE);
    }

    private static void buildBridge(ServerLevel level, BlockPos deckCenter, boolean alongX, int step, boolean overHole){
        for(int side = -2; side <= 2; side++){
            BlockPos deck = sideways(deckCenter, alongX, side);
            level.setBlock(deck, Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            if(Math.abs(side) == 2){
                level.setBlock(deck.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        if(overHole && step % PILLAR_SPACING == 0){
            for(int side : new int[]{-2, 2}){
                BlockPos pos = sideways(deckCenter, alongX, side).below();
                for(int down = 0; down < 24 && level.getBlockState(pos).canBeReplaced(); down++){
                    level.setBlock(pos, Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                    pos = pos.below();
                }
            }
        }
    }

    public static void layPath(ServerLevel level, BlockPos from, BlockPos to){
        int steps = stepsOf(from, to);
        if(steps == 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        boolean alongX = Math.abs(to.getX() - from.getX()) >= Math.abs(to.getZ() - from.getZ());
        for(int step = 0; step <= steps; step++){
            BlockPos point = pointAt(from, to, steps, step);
            if(isNearSettlement(data, point)){
                continue;
            }
            paveStep(level, point, alongX, step + 1);
        }
    }

    private static boolean isBuilding(BlockState state){
        return state.is(BlockTags.PLANKS) || state.is(BlockTags.WOOL) || state.is(BlockTags.STAIRS)
                || state.is(BlockTags.SLABS) || state.is(BlockTags.WALLS) || state.is(BlockTags.FENCES)
                || state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.IMPERMEABLE)
                || state.is(Blocks.BRICKS) || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.HAY_BLOCK);
    }

    private static int findValleyEnd(ServerLevel level, BlockPos start, BlockPos end, int steps, int from, int roadY){
        int lowest = roadY;
        boolean wet = false;
        for(int ahead = from; ahead <= Math.min(steps, from + MAX_BRIDGE); ahead++){
            BlockPos p = pointAt(start, end, steps, ahead);
            if(!level.hasChunkAt(p)){
                return NOT_LOADED;
            }
            int y = KingdomCamps.findGround(level, p.getX(), p.getZ());
            BlockState state = level.getBlockState(new BlockPos(p.getX(), y, p.getZ()));
            if(isBuilding(state)){
                continue;
            }
            if(!state.getFluidState().isEmpty()){
                wet = true;
                lowest = Math.min(lowest, y);
                continue;
            }
            if(ahead > from && y >= roadY - 1){
                int depth = roadY - lowest;
                if(depth >= VALLEY_DEPTH || (wet && depth > HOLE_DEPTH)
                        || (depth > HOLE_DEPTH && ahead - from <= PIT_LENGTH)) {
                    return ahead;
                }
                return NO_VALLEY;
            }
            lowest = Math.min(lowest, y);
        }
        return NO_VALLEY;
    }
}


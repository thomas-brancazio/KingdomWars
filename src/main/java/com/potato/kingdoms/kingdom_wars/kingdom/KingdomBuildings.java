package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Minecraft
import com.potato.kingdoms.kingdom_wars.entity.SubjectJob;
import com.potato.kingdoms.kingdom_wars.kingdom.road.KingdomRoads;
import com.potato.kingdoms.kingdom_wars.kingdom.road.Road;
import com.potato.kingdoms.kingdom_wars.kingdom.road.RoadSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.ruin.KingdomRuins;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
// Java
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSubjectEntity;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import java.util.List;

import static com.potato.kingdoms.kingdom_wars.kingdom.KingdomCamps.flatDistanceSqr;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomBuildings {
    private static final int BUILDING_SIZE = 15;
    private static final int BUILDING_HEIGHT = 18;
    private static final int FOUNDATION = 3;

    private static final int BUILDING_DISTANCE = 38;

    private static final int LOADED_RANGE = 48;

    private static final int WALL_INNER = 15;
    private static final int WALL_OUTER = 23;

    private static final int BANNER_DISTANCE = 20;
    private static final int BANNER_HEIGHT = 4;
    private static final int BANNER_SPACING = 6;

    private static final int SITE_OFFSET = 14;

    private static final double MIN_FROM_VILLAGE = 32;
    private static final double MIN_FROM_CASTLE = 48;
    private static final double MIN_FROM_BUILDING = 32;
    private static final double MIN_FROM_CAMP = 40;

    private static final int SITE_TRIES = 12;

    private static final int MAX_UNEVEN = 5;

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    // ===== EVERY 5 SECONDS: catch the world up with what's been bought =====
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 100 != 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos throne = data.getCapital(kingdom);
            if(throne == null) {
                continue;
            }

            tendBuilding(level, data, kingdom, throne, Upgrade.SMITHY, 1);
            tendBuilding(level, data, kingdom, throne, Upgrade.TRAINING, -1);

            if(level.hasChunksAt(throne.getX() - LOADED_RANGE, throne.getZ() - LOADED_RANGE,
                    throne.getX() + LOADED_RANGE, throne.getZ() + LOADED_RANGE)){
                updateWalls(level, data, kingdom, throne);
            }
        }
    }

    private static void updateBuilding(ServerLevel level, KingdomSavedData data, Kingdom kingdom, BlockPos throne,
                                       Upgrade upgrade, BlockPos site){
        int wanted = data.getUpgradeLevel(kingdom, upgrade);
        int built = data.getUpgradeBuilt(kingdom, upgrade);

        if(wanted == built){
            return;
        }

        if(wanted == 0){
            data.setUpgradeBuilt(kingdom, upgrade, 0);
            return;
        }

        if(built == 0 && !isFlatEnough(level, site)){
            data.setUpgradeSite(kingdom, upgrade, null);
            return;
        }

        BlockPos roadPoint = KingdomRoads.closestRoadPoint(level, site.getX(), site.getZ(), SITE_OFFSET + 4);
        BlockPos target = roadPoint != null ? roadPoint : throne;
        int dx = target.getX() - site.getX();
        int dz = target.getZ() - site.getZ();

        int faceX = Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) : 0;
        int faceZ = Math.abs(dx) >= Math.abs(dz) ? 0 : Integer.signum(dz);

        if(place(level, kingdom, upgrade.buildingFor(wanted), site, faceX, faceZ, built > 0)){
            data.setUpgradeBuilt(kingdom, upgrade, wanted);
            if(roadPoint != null){
                int standY = KingdomCamps.findGround(level, site.getX() - BUILDING_SIZE / 2, site.getZ() - BUILDING_SIZE / 2);
                BlockPos door = new BlockPos(site.getX() + faceX * (BUILDING_SIZE / 2 + 1), standY, site.getZ() + faceZ * (BUILDING_SIZE / 2 + 1));
                KingdomRoads.layPath(level, door, roadPoint);
            }
        }

    }

    private static boolean place(ServerLevel level, Kingdom kingdom, String name, BlockPos site,
                                 int faceX, int faceZ, boolean rebuilding){
        Identifier id = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, name);
        Optional<StructureTemplate> template = level.getStructureTemplateManager().get(id);
        if(template.isEmpty()){
            Kingdom_wars.LOGGER.error("Could not find the building structure: " + id);
            return false;
        }
        int topY = rebuilding
                ? KingdomCamps.findGround(level, site.getX() - BUILDING_SIZE / 2, site.getZ() - BUILDING_SIZE / 2)
                : KingdomCamps.findGround(level, site.getX(), site.getZ());
        BlockPos corner = new BlockPos(site.getX() - BUILDING_SIZE / 2, topY - FOUNDATION, site.getZ() - BUILDING_SIZE / 2);

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotationFacing(faceX, faceZ))
                .setRotationPivot(new BlockPos(BUILDING_SIZE / 2, 0, BUILDING_SIZE / 2));
        template.get().placeInWorld(level, corner, corner, settings, level.getRandom(), Block.UPDATE_ALL);

        BlockPos far = corner.offset(BUILDING_SIZE - 1, BUILDING_HEIGHT - 1, BUILDING_SIZE - 1);
        for(BlockPos pos : BlockPos.betweenClosed(corner.offset(0, BUILDING_HEIGHT, 0), far.offset(0, 15, 0))){
            BlockState state = level.getBlockState(pos);
            if(state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)){
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        KingdomCamps.paintArea(level, corner, far, kingdom);
        return true;
    }

    private static Rotation rotationFacing(int faceX, int faceZ){
        if(faceZ > 0){
            return Rotation.NONE;
        }
        if(faceX < 0){
            return Rotation.CLOCKWISE_90;
        }
        if(faceZ < 0){
            return Rotation.CLOCKWISE_180;
        }
        return Rotation.COUNTERCLOCKWISE_90;
    }

    public static void updateWalls(ServerLevel level, KingdomSavedData data, Kingdom kingdom, BlockPos throne){
        int wanted = data.getUpgradeLevel(kingdom, Upgrade.WALLS);
        int built = data.getUpgradeBuilt(kingdom, Upgrade.WALLS);

        if(wanted <= built){
            if(wanted < built){
                data.setUpgradeBuilt(kingdom, Upgrade.WALLS, wanted);
            }
            return;
        }

        for(int step = built + 1; step <= wanted; step++){
            switch(step){
                case 1 -> changeWalls(level, throne, KingdomBuildings::repaired);
                case 2 -> hangBanners(level, throne, kingdom);
                case 3 -> changeWalls(level, throne, KingdomBuildings::fortified);
            }
        }
        data.setUpgradeBuilt(kingdom, Upgrade.WALLS, wanted);
    }

    private static void changeWalls(ServerLevel level, BlockPos throne, UnaryOperator<BlockState> change){
        BlockPos from = throne.offset(-WALL_OUTER, -2, -WALL_OUTER);
        BlockPos to = throne.offset(WALL_OUTER, 33, WALL_OUTER);
        for(BlockPos pos : BlockPos.betweenClosed(from, to)){
            int ring = Math.max(Math.abs(pos.getX() - throne.getX()), Math.abs(pos.getZ() - throne.getZ()));
            if(ring < WALL_INNER){
                continue;
            }
            BlockState state = level.getBlockState(pos);
            BlockState after = change.apply(state);
            if(after != state){
                level.setBlock(pos, after, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockState repaired(BlockState state){
        if(state.is(Blocks.CRACKED_STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS)){
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        return state;
    }

    private static BlockState fortified(BlockState state){
        if(state.is(Blocks.STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS)){
            return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        }
        if(state.is(Blocks.CHISELED_STONE_BRICKS)){
            return Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        }
        // Stairs and slabs keep their shape and direction
        if(state.is(Blocks.STONE_BRICK_STAIRS)){
            return Blocks.DEEPSLATE_BRICK_STAIRS.withPropertiesOf(state);
        }
        if(state.is(Blocks.STONE_BRICK_SLAB)){
            return Blocks.DEEPSLATE_BRICK_SLAB.withPropertiesOf(state);
        }
        return state;
    }

    private static void hangBanners(ServerLevel level, BlockPos throne, Kingdom kingdom){
        BlockState banner = Blocks.WALL_BANNER.pick(KingdomCamps.colorOf(kingdom)).defaultBlockState();
        for(Direction side : SIDES){
            for(int along = -15; along <= 15; along += BANNER_SPACING){
                BlockPos spot = throne.relative(side, BANNER_DISTANCE)
                        .relative(side.getClockWise(), along)
                        .above(BANNER_HEIGHT);
                BlockPos wall = spot.relative(side.getOpposite());
                if(level.getBlockState(spot).isAir() && level.getBlockState(wall).isSolid()){
                    level.setBlock(spot, banner.setValue(WallBannerBlock.FACING, side), Block.UPDATE_ALL);
                }
            }
        }
    }

    public static BlockPos castleSide(ServerLevel level, BlockPos throne, int side){
        int [] gate = KingdomWarfare.findGate(level, throne);
        if(gate == null){
            return null;
        }
        int dirX = -gate[1] * side;
        int dirZ = gate[0] * side;
        return throne.offset(dirX * BUILDING_DISTANCE, 0, dirZ * BUILDING_DISTANCE);
    }

    // ===== WORKERS =====

    private static String workplaceKey(Kingdom kingdom, Upgrade upgrade, WorkerRole role){
        return kingdom.name() + ":" + upgrade.name() + ":" + role.name();
    }

    public static boolean isOpen(KingdomSavedData data, String workplace){
        String[] parts = workplace.split(":");
        Kingdom kingdom = Kingdom.fromName(parts[0]);
        Upgrade upgrade = Upgrade.fromName(parts[1]);
        return upgrade != null && data.getCapital(kingdom) != null && data.getUpgradeBuilt(kingdom, upgrade) > 0
                && !KingdomRuins.isRuined(kingdom, upgrade);
    }

    private static void staffBuilding(ServerLevel level, KingdomSavedData data, Kingdom kingdom,
                                      Upgrade upgrade, BlockPos site){
        int built = data.getUpgradeBuilt(kingdom, upgrade);

        // Nothing built, or nobody near enough for mobs to move? No staffing
        if(built == 0 || !level.isPositionEntityTicking(site)){
            return;
        }

        int standY = KingdomCamps.findGround(level, site.getX() - BUILDING_SIZE / 2, site.getZ() - BUILDING_SIZE / 2) + 1;
        BlockPos post = new BlockPos(site.getX(), standY, site.getZ());
        boolean underAttack = KingdomWarfare.isUnderAttack(level, data, kingdom, post, 24);
        boolean hiredOne = false;

        for(WorkerRole role : WorkerRole.values()){
            String key = workplaceKey(kingdom, upgrade, role);
            int wanted = role.countAt(upgrade, built);
            List<KingdomSoldierEntity> present = level.getEntitiesOfClass(KingdomSoldierEntity.class,
                    new AABB(post).inflate(24, 16, 24),
                    worker -> worker.isAlive() && key.equals(worker.getWorkplace()));

            for(int i = wanted; i < present.size(); i++){
                present.get(i).discard();
            }

            // Too few, and it's safe? Hire one (one per check, so they arrive a few at a time)
            if(present.size() < wanted && !underAttack && !hiredOne){
                hire(level, kingdom, role, key, post);
                hiredOne = true;
            }
        }
    }

    private static void hire(ServerLevel level, Kingdom kingdom, WorkerRole role, String key, BlockPos post){
        BlockPos spot = freeSpotNear(level, post);
        double x = spot.getX() + 0.5;
        double z = spot.getZ() + 0.5;
        KingdomSoldierEntity worker;

        if(role == WorkerRole.SMITH){
            KingdomSubjectEntity smith = CastleKingdoms.spawnUnit(level, ModEntities.KINGDOM_SUBJECT.get(), kingdom, x, spot.getY(), z);
            if(smith != null){
                smith.setJob(SubjectJob.SMITH);
                smith.setHome(post);
            }
            worker = smith;
        }
        else{
            worker = CastleKingdoms.spawnUnit(level, ModEntities.KINGDOM_SOLDIER.get(), kingdom, x, spot.getY(), z);
        }
        if(worker != null){
            worker.joinWorkplace(key, post);
        }
    }

    private static BlockPos freeSpotNear(ServerLevel level, BlockPos post){
        RandomSource random = level.getRandom();
        for(int i = 0; i < 10; i++){
            BlockPos spot = post.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);

            if(level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()
                    && level.getBlockState(spot.above()).getCollisionShape(level, spot.above()).isEmpty()
                    && level.getBlockState(spot.below()).isSolid()){
                return spot;
            }
        }
        return post;
    }

    public static void doWork(ServerLevel level, KingdomSoldierEntity worker){
        if(worker.getTarget() != null){
            return;
        }
        RandomSource random = level.getRandom();
        String role = worker.getWorkplace().substring(worker.getWorkplace().lastIndexOf(":") + 1);

        if(role.equals(WorkerRole.SMITH.name())){
            if(random.nextInt(3) != 0){
                return;
            }
            level.playSound(null, worker.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS,
                    0.25f, 0.8f + random.nextFloat() * 0.4f);
            level.sendParticles(ParticleTypes.CRIT, worker.getX(), worker.getY() + 1.0, worker.getZ(),
                    6, 0.3, 0.2, 0.3, 0.1);
        }
        else if(role.equals(WorkerRole.TRAINEE.name())){
            // Half the recruits like the dummies best, the other half like sparring
            boolean likesDummies = worker.getId() % 2 == 0;
            BlockPos dummy = likesDummies ? findNearby(level, worker, state -> state.is(Blocks.CARVED_PUMPKIN)) : null;

            if(dummy != null){
                if(!walkUpTo(worker, dummy.getX() + 0.5, dummy.getZ() + 0.5)){
                    return;
                }
                worker.getLookControl().setLookAt(dummy.getX() + 0.5, dummy.getY() + 0.5, dummy.getZ() + 0.5);
            }
            else{
                List<KingdomSoldierEntity> partners = level.getEntitiesOfClass(KingdomSoldierEntity.class,
                        worker.getBoundingBox().inflate(8),
                        other -> other != worker && worker.getWorkplace().equals(other.getWorkplace()));
                if(partners.isEmpty()){
                    return;
                }
                KingdomSoldierEntity partner = partners.getFirst();
                if(!walkUpTo(worker, partner.getX(), partner.getZ())){
                    return;
                }
                worker.getLookControl().setLookAt(partner);
            }
            if(random.nextInt(2) == 0){
                worker.swingForAttack(InteractionHand.MAIN_HAND);
                level.playSound(null, worker.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL,
                        0.3f, 1.0f + random.nextFloat() * 0.3f);
            }
        }
        else if(role.equals(WorkerRole.GUARD.name())){
            if(worker.getNavigation().isDone() && random.nextInt(4) == 0){
                BlockPos post = worker.getWorkPost();
                worker.getNavigation().moveTo(post.getX() + random.nextInt(13) - 6 + 0.5, post.getY(),
                        post.getZ() + random.nextInt(13) - 6 + 0.5, 0.7);
            }
        }
    }

    private static boolean walkUpTo(KingdomSoldierEntity worker, double x, double z){
        double dx = x - worker.getX();
        double dz = z - worker.getZ();
        if(dx * dx + dz * dz <= 2.5 * 2.5){
            worker.getNavigation().stop();
            return true;
        }
        worker.getNavigation().moveTo(x, worker.getY(), z, 0.8);
        return false;
    }

    private static BlockPos findNearby(ServerLevel level, KingdomSoldierEntity worker, Predicate<BlockState> matches){
        BlockPos post = worker.getWorkPost();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for(BlockPos pos : BlockPos.betweenClosed(post.offset(-7, -1, -7), post.offset(7, 3, 7))){
            if(!matches.test(level.getBlockState(pos))){
                continue;
            }
            double distance = pos.distSqr(worker.blockPosition());
            if(distance < bestDistance){
                bestDistance = distance;
                best = pos.immutable();
            }
        }
        return best;
    }

    public static BlockPos siteFor(ServerLevel level, KingdomSavedData data, Kingdom kingdom, BlockPos throne,
                                   Upgrade upgrade, int side){
        BlockPos site = data.getUpgradeSite(kingdom, upgrade);
        if(site != null){
            return site;
        }
        if(data.getUpgradeBuilt(kingdom, upgrade) > 0){
            site = castleSide(level, throne, side);
        }
        else if(data.getVillagesOf(kingdom).isEmpty()){
            site = castleSide(level, throne, side);
        }
        else{
            site = chooseRoadsideSite(level, data, kingdom);
        }
        if(site != null){
            data.setUpgradeSite(kingdom, upgrade, site);
        }
        return site;
    }

    private static BlockPos chooseRoadsideSite(ServerLevel level, KingdomSavedData data, Kingdom kingdom){
        List<Road> roads = new ArrayList<>();
        for(Road road : RoadSavedData.get(level).getRoads()){
            if(road.owner().equals(kingdom.name())){
                roads.add(road);
            }
        }
        if(roads.isEmpty()){
            return null;
        }
        RandomSource random = level.getRandom();
        for(int i = 0; i < SITE_TRIES; i++){
            Road road = roads.get(random.nextInt(roads.size()));
            BlockPos a = road.fromPos();
            BlockPos b = road.toPos();
            double dx = b.getX() - a.getX();
            double dz = b.getZ() - a.getZ();
            double length = Math.sqrt(dx * dx + dz * dz);
            if(length < 1){
                continue;
            }
            double along = 0.25 + random.nextDouble() * 0.5;
            double roadX = a.getX() + dx * along;
            double roadZ = a.getZ() + dz * along;
            double side = random.nextBoolean() ? 1 : -1;
            double x = roadX + (-dz / length) * SITE_OFFSET * side;
            double z = roadZ + (dx / length) * SITE_OFFSET * side;
            BlockPos site = BlockPos.containing(x, 64, z);
            if(isClearSite(level, data, site)){
                return site;
            }
        }
        return null;
    }

    private static boolean isClearSite(ServerLevel level, KingdomSavedData data, BlockPos site){
        if(data.findNearestVillage(site, MIN_FROM_VILLAGE) != null){
            return false;
        }
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos capital = data.getCapital(kingdom);
            if(capital != null && flatDistanceSqr(capital, site) < MIN_FROM_CASTLE * MIN_FROM_CASTLE){
                return false;
            }
            for(Upgrade upgrade : new Upgrade[]{Upgrade.SMITHY, Upgrade.TRAINING}){
                BlockPos other = data.getUpgradeSite(kingdom, upgrade);
                if(other != null && flatDistanceSqr(other, site) < MIN_FROM_BUILDING * MIN_FROM_BUILDING){
                    return false;
                }
            }
        }
        for(Camp camp : data.getCamps()){
            if(flatDistanceSqr(camp.center(), site) < MIN_FROM_CAMP * MIN_FROM_CAMP){
                return false;
            }
        }

        return KingdomRoads.closestRoadPoint(level, site.getX(), site.getZ(), BUILDING_SIZE / 2 + 2) == null;
    }

    private static boolean isFlatEnough(ServerLevel level, BlockPos site){
        int half = BUILDING_SIZE / 2;
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        for(int[] spot : new int[][]{{0, 0}, {-half, -half}, {half, -half}, {-half, half}, {half, half}}){
            int x = site.getX() + spot[0];
            int z = site.getZ() + spot[1];
            int y = KingdomCamps.findGround(level, x, z);
            if(!level.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty()){
                return false;
            }
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }
        return highest - lowest < MAX_UNEVEN;
    }

    private static void tendBuilding(ServerLevel level, KingdomSavedData data, Kingdom kingdom, BlockPos throne,
                                     Upgrade upgrade, int side){
        if (KingdomRuins.isRuined(kingdom, upgrade)) {
            return;
        }
        if(data.getUpgradeLevel(kingdom, upgrade) == 0 && data.getUpgradeBuilt(kingdom, upgrade) == 0){
            return;
        }
        BlockPos site = siteFor(level, data, kingdom, throne, upgrade, side);
        if(site == null){
            return;
        }
        if(!level.hasChunksAt(site.getX() - 24, site.getZ() - 24, site.getX() + 24, site.getZ() + 24)){
            return;
        }
        updateBuilding(level, data, kingdom, throne, upgrade, site);
        staffBuilding(level, data, kingdom, upgrade, site);

    }

}

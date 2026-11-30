package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class and entities
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.KingdomArcherEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
// Minecraft
import com.potato.kingdoms.kingdom_wars.kingdom.fort.Fort;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
// Java
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomCamps {
    private static final Identifier CAMP_ID = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "war_camp");

    private static final int CAMP_SIZE = 21;
    private static final int FOUNDATION = 3;
    private static final int CAMP_HEIGHT = 13;

    private static final int GROUND_FIRES = 50;
    private static final int COBWEBS = 10;

    private static final int CAMP_COST = 60;
    public static final int MAX_CAMPS = 2;

    private static final double MIN_SITE_FRACTION = 0.3;
    private static final double MAX_SITE_FRACTION = 0.5;
    private static final int SIDE_SPREAD = 96;
    private static final int SITE_TRIES = 12;

    private static final double VILLAGE_CLEARANCE = 48;
    private static final double CAMP_CLEARANCE = 64;
    private static final double CASTLE_CLEARANCE = 64;

    private static final double REINFORCE_DISTANCE = 24;
    private static final int REINFORCE_COST = 5;
    private static final int REINFORCE_CHANCE = 5;

    private static final double CAMP_RADIUS = 12;
    private static final int BURN_SECONDS = 20;
    private static final Map<Long, Integer> BURNING = new HashMap<>();

    public static final int CAMP_SOLDIERS = 3;
    public static final int CAMP_ARCHERS = 2;
    private static final int GUARD_COST = 5;
    private static final double PALISADE_BONUS = 1.2;
    private static final int[][] SWORD_SPOTS = {{5, 0}, {-5, 0}, {0, 5}, {0, -5}};
    private static final int[][] BOW_SPOTS = {{0, -7}, {0, 7}};

    private static final double CAMP_SPOT_DISTANCE = 64;

    private static final long CAMP_COOLDOWN = 2 * 24000L;
    private static final Map<String, Long> LAST_BURNED = new HashMap<>();

    // ===== PLANNING CAMPS (on tax day) =====

    public static Camp newCamp(Kingdom kingdom, BlockPos site){
        return new Camp(kingdom.name(), site.asLong(), false, new Garrison(CAMP_SOLDIERS, CAMP_ARCHERS));
    }

    public static void planCamps(ServerLevel level, KingdomSavedData data){
        for(Kingdom kingdom : Kingdom.realms()){
            hireCampGuards(level, data, kingdom);

            if(data.getCapital(kingdom) == null || data.isThroneEmpty(kingdom) || data.getEnemiesOf(kingdom).isEmpty()
                    || data.getCampsOf(kingdom).size() >= MAX_CAMPS){
                continue;
            }

            BlockPos site = chooseSite(data, kingdom, level.getRandom());
            if(site == null || !data.trySpendGold(kingdom, CAMP_COST)){
                continue;
            }

            if(isRecovering(level, kingdom)){
                continue;
            }

            data.updateCamp(newCamp(kingdom, site));
            KingdomArmies.announce(level, Component.literal("⛺ " + kingdom.getDisplayName()
                            + " has set up a war camp near " + site.getX() + ", " + site.getZ() + ".")
                    .withStyle(kingdom.getColor()));
        }
    }

    public static void hireCampGuards(ServerLevel level,KingdomSavedData data, Kingdom kingdom){
        for(Camp camp : data.getCampsOf(kingdom)){
            if(KingdomWarfare.isUnderAttack(level, data, kingdom, camp.center(), KingdomWarfare.CAMP_THREAT_RADIUS)){
                continue;
            }
            int soldiers = camp.guards().soldiers();
            int archers = camp.guards().archers();

            while((soldiers < CAMP_SOLDIERS || archers < CAMP_ARCHERS) && data.trySpendGold(kingdom, GUARD_COST)){
                if(soldiers < CAMP_SOLDIERS){
                    soldiers++;
                }
                else{
                    archers++;
                }
            }
            data.updateCamp(camp.withGuards(camp.guards().withTroops(soldiers, archers)));
        }
    }

    public static BlockPos chooseSite(KingdomSavedData data, Kingdom kingdom, RandomSource random){
        BlockPos capital = data.getCapital(kingdom);

        List<BlockPos> fronts = new ArrayList<>();
        for(Kingdom enemy : data.getEnemiesOf(kingdom)){
            BlockPos enemyCapital = data.getCapital(enemy);
            if(enemyCapital != null){
                fronts.add(enemyCapital);
            }
        }

        if(fronts.isEmpty()){
            return null;
        }

        BlockPos front = fronts.get(random.nextInt(fronts.size()));

        double dx = front.getX() - capital.getX();
        double dz = front.getZ() - capital.getZ();
        double length = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
        double forwardX = dx / length;
        double forwardZ = dz / length;
        double sideX = -forwardZ;
        double sideZ = forwardX;
        double minDistance = length * MIN_SITE_FRACTION;
        double maxDistance = length * MAX_SITE_FRACTION;


        for(int i = 0; i < SITE_TRIES; i++){
            double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
            double side = (random.nextDouble() * 2 - 1) * SIDE_SPREAD;
            double x = capital.getX() + forwardX * distance + sideX * side;
            double z = capital.getZ() + forwardZ * distance + sideZ * side;
            BlockPos site = BlockPos.containing(x, capital.getY(), z);
            if(isClearSite(data, site)){
                return site;
            }
        }
        return null;
    }

    // ===== EVERY SECOND: build planned camps, and check for raids =====

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        for(Ruin ruin : data.getRuins()){
            BlockPos center = ruin.center();
            if(level.hasChunksAt(center.getX() - 12, center.getZ() - 12, center.getX() + 12, center.getZ() + 12)){
                wreakCamp(level, center, ruin.burned());
                data.removeRuin(ruin);
            }
        }
        for(Camp camp : data.getCamps()){
            if(!atWarWithAKingdom(data, camp.ownerKingdom())){
                breakCamp(level, data, camp);
                continue;
            }

            BlockPos center = camp.center();
            if(!level.hasChunksAt(center.getX() - 12, center.getZ() - 12, center.getX() + 12, center.getZ() + 12)){
                BURNING.remove(camp.pos());
                continue;
            }
            if(!camp.built()){
                build(level, data, camp);
                continue;
            }
            checkRaid(level, data, camp);

            Camp current = data.getCamp(camp.pos());
            if(current != null && level.getGameTime() % 100 == 0 && level.isPositionEntityTicking(center)){
                postGuards(level, current);
            }
        }
    }

    private static void build(ServerLevel level, KingdomSavedData data, Camp camp){
        BlockPos center = camp.center();

        int topY = findGround(level, center.getX(), center.getZ());
        BlockPos ground = new BlockPos(center.getX(), topY, center.getZ());

        if(!level.getFluidState(ground).isEmpty()){
            data.addGold(camp.ownerKingdom(), CAMP_COST);
            data.removeCamp(camp);
            return;
        }
        Optional<StructureTemplate> template = level.getStructureTemplateManager().get(CAMP_ID);
        if(template.isEmpty()){
            Kingdom_wars.LOGGER.error("Could not find the war camp structure: " + CAMP_ID);
            return;
        }

        BlockPos corner = new BlockPos(center.getX() - CAMP_SIZE / 2, topY - FOUNDATION, center.getZ() - CAMP_SIZE / 2);
        template.get().placeInWorld(level, corner, corner, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_ALL);

        BlockPos above = corner.offset(0, CAMP_HEIGHT, 0);
        BlockPos sky = corner.offset(CAMP_SIZE - 1, CAMP_HEIGHT + 15, CAMP_SIZE - 1);

        for(BlockPos pos : BlockPos.betweenClosed(above, sky)){
            BlockState state = level.getBlockState(pos);
            if(state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)){
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        paintArea(level, corner, corner.offset(CAMP_SIZE - 1, CAMP_HEIGHT - 1, CAMP_SIZE - 1), camp.ownerKingdom());

        long newPos = new BlockPos(center.getX(), topY + 1, center.getZ()).asLong();
        data.removeCamp(camp);
        data.updateCamp(new Camp(camp.owner(), newPos, true, camp.guards()));

        for(WarParty party : data.getArmies()){
            if(party.target() == camp.pos()){
                data.updateArmy(party.withTarget(newPos));
            }
        }
    }

    // ===== KINGDOM COLORS =====

    public static DyeColor colorOf(Kingdom kingdom){
        return switch(kingdom){
            case ELDORIA -> DyeColor.BLUE;
            case THORNWALD -> DyeColor.GREEN;
            default -> DyeColor.RED;
        };
    }

    public static void paintArea(ServerLevel level, BlockPos from, BlockPos to, Kingdom kingdom){
        DyeColor color = colorOf(kingdom);
        if(color == DyeColor.RED){
            return;
        }

        Block redWool = Blocks.WOOL.pick(DyeColor.RED);
        Block redCarpet = Blocks.CARPET.pick(DyeColor.RED);
        Block redBanner = Blocks.WALL_BANNER.pick(DyeColor.RED);

        for(BlockPos pos : BlockPos.betweenClosed(from, to)){
            BlockState state = level.getBlockState(pos);
            if(state.is(redWool)){
                level.setBlock(pos, Blocks.WOOL.pick(color).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            else if(state.is(redCarpet)){
                level.setBlock(pos, Blocks.CARPET.pick(color).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            else if(state.is(redBanner)){
                level.setBlock(pos, Blocks.WALL_BANNER.pick(color).withPropertiesOf(state), Block.UPDATE_CLIENTS);
            }
        }
    }

    // ===== GUARDS =====

    private static void postGuards(ServerLevel level, Camp camp){
        AABB area = new AABB(camp.center()).inflate(48, 16, 48);
        List<KingdomSoldierEntity> swordsmen = new ArrayList<>();
        List<KingdomSoldierEntity> archers = new ArrayList<>();
        for(KingdomSoldierEntity guard : level.getEntitiesOfClass(KingdomSoldierEntity.class, area,
                soldier -> soldier.isAlive() && soldier.isGuardOfCamp(camp.pos()))){
            if(guard instanceof KingdomArcherEntity){
                archers.add(guard);
            }
            else{
                swordsmen.add(guard);
            }
        }
        match(level, camp, swordsmen, camp.guards().soldiers(), ModEntities.KINGDOM_SOLDIER.get(), SWORD_SPOTS);
        match(level, camp, archers, camp.guards().archers(), ModEntities.KINGDOM_ARCHER.get(), BOW_SPOTS);
    }

    private static void match(ServerLevel level, Camp camp, List<KingdomSoldierEntity> present, int wanted,
                              EntityType<? extends KingdomSoldierEntity> type, int[][] spots){
        for(int i = wanted; i < present.size(); i++){
            present.get(i).discard();
        }

        BlockPos center = camp.center();
        for(int i = present.size(); i < wanted; i++){
            int[] spot = spots[i % spots.length];
            KingdomSoldierEntity guard = CastleKingdoms.spawnUnit(level, type, camp.ownerKingdom(),
                    center.getX() + spot[0] + 0.5, center.getY(), center.getZ() + spot[1] + 0.5);
            if(guard != null){
                guard.joinCamp(camp.pos());
            }
        }
    }

    // ===== RAIDS =====
    private static void checkRaid(ServerLevel level, KingdomSavedData data, Camp camp){
        Kingdom owner = camp.ownerKingdom();
        BlockPos center = camp.center();
        Map<Kingdom, Integer> forces = KingdomWarfare.countForces(level, center, CAMP_RADIUS, 8);
        Kingdom attacker = KingdomWarfare.strongestAttacker(data, forces, owner);

        if(attacker == null || forces.getOrDefault(owner, 0) > 0){
            BURNING.remove(camp.pos());
            return;
        }

        int seconds = BURNING.merge(camp.pos(), 1, Integer::sum);
        if(seconds >= BURN_SECONDS){
            BURNING.remove(camp.pos());
            burn(level, data, camp, attacker);
            return;
        }
        KingdomWarfare.showToAttackers(level, center, CAMP_RADIUS, attacker,
                "Burning the camp: " + seconds + "/" + BURN_SECONDS);
    }

    private static void burn(ServerLevel level, KingdomSavedData data, Camp camp, Kingdom attacker){
        data.addRuin(camp, true);
        data.removeCamp(camp);
        LAST_BURNED.put(camp.owner(), level.getGameTime());
        KingdomArmies.announce(level, Component.literal("🔥 " + attacker.getDisplayName() + " has burned "
                + camp.ownerKingdom().getDisplayName() + "'s war camp!").withStyle(attacker.getColor(), ChatFormatting.BOLD));
    }

    // ===== RAIDS ON PAPER =====

    public static void attackOnPaper(ServerLevel level, KingdomSavedData data, WarParty party){
        Camp camp = data.getCamp(party.target());
        if(camp == null){
            return;
        }

        double attack = party.strength() * (0.75 + level.getRandom().nextDouble() * 0.5)
                * KingdomUpgrades.power(data, party.ownerKingdom());
        double defense = camp.guards().strength() * PALISADE_BONUS * (0.75 + level.getRandom().nextDouble() * 0.5)
                * KingdomUpgrades.power(data, camp.ownerKingdom());

        if(attack < defense){
            data.removeArmy(party.id());
            Garrison guards = camp.guards();
            data.updateCamp(camp.withGuards(guards.withTroops(guards.soldiers() - 1, guards.archers())));
            KingdomArmies.announce(level, Component.literal(camp.ownerKingdom().getDisplayName()
                            + "'s camp guards drove off " + party.ownerKingdom().getDisplayName() + "'s war party!")
                    .withStyle(camp.ownerKingdom().getColor()));
            return;
        }

        WarParty survivor = party.withLosses((camp.guards().size() + 1) / 2);
        burn(level, data, camp, party.ownerKingdom());
        if(survivor.size() <= 0){
            data.removeArmy(party.id());
            return;
        }
        data.updateArmy(survivor);
        KingdomWarfare.sendToNextTarget(level, data, survivor);
    }

    // ===== ARMIES AND CAMPS (every second, for every army) =====

    public static WarParty checkCampTarget(ServerLevel level, KingdomSavedData data, WarParty party){
        BlockPos target = party.targetPos();
        boolean isVillage = data.hasVillage(target);
        boolean isCapital = data.getCapitalOwner(target) != null;
        boolean isCamp = data.getCamp(party.target()) != null;

        if(!isVillage && !isCapital && !isCamp){
            KingdomWarfare.sendToNextTarget(level, data, party);
            return data.getArmy(party.id());
        }

        Kingdom holder = isVillage ? data.getVillageOwner(target) : data.getCapitalOwner(target);
        if(isCamp || holder != party.enemyKingdom()){
            return party;
        }

        for(Camp camp : data.getCampsOf(party.enemyKingdom())){
            double dx = camp.center().getX() - party.x();
            double dz = camp.center().getZ() - party.z();
            if(dx * dx + dz * dz <= CAMP_SPOT_DISTANCE * CAMP_SPOT_DISTANCE){
                WarParty diverted = party.withTarget(camp.pos());
                data.updateArmy(diverted);
                KingdomArmies.announce(level, Component.literal("⚔ " + party.ownerKingdom().getDisplayName()
                                + "'s war party turns to attack " + camp.ownerKingdom().getDisplayName() + "'s camp at "
                                + camp.center().getX() + ", " + camp.center().getZ() + "!")
                        .withStyle(party.ownerKingdom().getColor()));
                return diverted;
            }
        }
        return party;
    }

    // ===== HELPING ARMIES =====

    public static BlockPos nearestCamp(KingdomSavedData data, Kingdom kingdom, BlockPos target){
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for(Camp camp : data.getCampsOf(kingdom)){
            double distance = camp.center().distSqr(target);
            if(distance < bestDistance){
                bestDistance = distance;
                best = camp.center();
            }
        }
        return best;
    }

    public static WarParty reinforce(ServerLevel level, KingdomSavedData data, WarParty party){
        Kingdom owner = party.ownerKingdom();
        if(owner.isRebels()){
            return party;
        }
        BlockPos camp = nearestCamp(data, owner, BlockPos.containing(party.x(), 64, party.z()));
        if(camp == null){
            return party;
        }
        double dx = camp.getX() - party.x();
        double dz = camp.getZ() - party.z();
        if(dx * dx + dz * dz > REINFORCE_DISTANCE * REINFORCE_DISTANCE){
            return party;
        }
        int fullSoldiers = KingdomArmies.fullSoldiers(data, owner);
        int fullArchers = KingdomArmies.fullArchers(data, owner);
        if(party.soldiers() >= fullSoldiers && party.archers() >= fullArchers){
            return party;
        }
        if(level.getRandom().nextInt(REINFORCE_CHANCE) != 0 || !data.trySpendGold(owner, REINFORCE_COST)){
            return party;
        }

        WarParty reinforced = (party.soldiers() < fullSoldiers)
                ? party.withTroops(party.soldiers() + 1, party.archers())
                : party.withTroops(party.soldiers(), party.archers() + 1);

        data.updateArmy(reinforced);
        return reinforced;
    }

    public static boolean isClearSite(KingdomSavedData data, BlockPos site){
        if(data.findNearestVillage(site, VILLAGE_CLEARANCE) != null && !nearOtherBuildings(data, site)){
            return false;
        }
        for(Camp camp : data.getCamps()){
            if(flatDistanceSqr(camp.center(), site) < CAMP_CLEARANCE * CAMP_CLEARANCE){
                return false;
            }
        }
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos capital = data.getCapital(kingdom);
            if(capital != null && flatDistanceSqr(capital, site) < CASTLE_CLEARANCE * CASTLE_CLEARANCE){
                return false;
            }
        }

        return true;
    }

    public static double flatDistanceSqr(BlockPos a, BlockPos b){
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static boolean atWarWithAKingdom(KingdomSavedData data, Kingdom kingdom){
        for(Kingdom enemy : data.getEnemiesOf(kingdom)){
            if(!enemy.isRebels()){
                return true;
            }
        }
        return false;
    }

    private static void breakCamp(ServerLevel level, KingdomSavedData data, Camp camp){
        BURNING.remove(camp.pos());
        data.addRuin(camp, false);
        data.removeCamp(camp);
        KingdomArmies.announce(level, Component.literal("⛺ With the war over, " + camp.ownerKingdom().getDisplayName()
                        + " breaks camp at " + camp.center().getX() + ", " + camp.center().getZ() + ".")
                .withStyle(camp.ownerKingdom().getColor()));
    }

    // ===== RUINS =====

    private static void wreakCamp(ServerLevel level, BlockPos center, boolean burned){
        RandomSource random = level.getRandom();
        BlockPos from = center.offset(-CAMP_SIZE / 2, 0, -CAMP_SIZE / 2);
        BlockPos to = center.offset(CAMP_SIZE / 2, CAMP_HEIGHT - FOUNDATION - 2, CAMP_SIZE / 2);

        for(BlockPos pos : BlockPos.betweenClosed(from, to)){
            BlockState state = level.getBlockState(pos);
            if(state.isAir()){
                continue;
            }
            boolean flag = pos.getY() >= center.getY() + 6;
            BlockState after = burned ? burnedVersion(state, random) : abandonedVersion(state, random, flag);
            if(after != state){
                level.setBlock(pos, after, Block.UPDATE_CLIENTS);
            }
        }

        for(int i = 0; i < (burned ? GROUND_FIRES : COBWEBS); i++){
            BlockPos spot = center.offset(random.nextInt(17) - 8, random.nextInt(3), random.nextInt(17) - 8);
            if(!level.getBlockState(spot).isAir()){
                continue;
            }
            if(burned && level.getBlockState(spot.below()).isSolid()){
                level.setBlockAndUpdate(spot, Blocks.FIRE.defaultBlockState());
            }
            else if(!burned){
                level.setBlock(spot, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockState burnedVersion(BlockState state, RandomSource random){
        BlockState air = Blocks.AIR.defaultBlockState();
        if(state.is(BlockTags.BANNERS) || state.is(Blocks.HAY_BLOCK) || state.is(Blocks.BARREL)
                || state.is(Blocks.CHEST) || state.is(Blocks.TARGET) || state.is(Blocks.CARVED_PUMPKIN)
                || state.is(Blocks.LANTERN) || state.is(Blocks.CARTOGRAPHY_TABLE) || state.is(Blocks.SMITHING_TABLE)){
            return air;
        }
        // Canvas, rugs, fences, and seats: half already burned away, the other half still burning
        if(state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS)
                || state.is(BlockTags.WOODEN_FENCES) || state.is(BlockTags.WOODEN_STAIRS)){
            return random.nextInt(2) == 0 ? air : state;
        }
        // Thick logs: many burned through, the rest charred black
        if(state.is(BlockTags.LOGS)){
            if(random.nextInt(10) < 6){
                return air;
            }
            return Blocks.DARK_OAK_LOG.withPropertiesOf(state);
        }
        // The heat cracks the anvil
        if(state.is(Blocks.ANVIL)){
            return Blocks.DAMAGED_ANVIL.withPropertiesOf(state);
        }
        // The campfire is out
        if(state.is(Blocks.CAMPFIRE)){
            return state.setValue(CampfireBlock.LIT, false);
        }
        return state;
    }

    private static BlockState abandonedVersion(BlockState state, RandomSource random, boolean flag){
        BlockState air = Blocks.AIR.defaultBlockState();
        if(state.is(BlockTags.BANNERS) || state.is(Blocks.LANTERN) || (flag && state.is(BlockTags.WOOL))){
            return air;
        }
        if(state.is(Blocks.BARREL) || state.is(Blocks.CHEST) || state.is(Blocks.CARTOGRAPHY_TABLE)){
            return air;
        }
        if(state.is(BlockTags.WOOL)){
            return random.nextInt(4) == 0 ? air : state;
        }
        if(state.is(BlockTags.WOOL_CARPETS)){
            return random.nextInt(2) == 0 ? air : state;
        }
        if(state.is(BlockTags.LOGS) && random.nextInt(8) == 0){
            return air;
        }
        if(state.is(Blocks.CAMPFIRE)){
            return state.setValue(CampfireBlock.LIT, false);
        }
        return state;
    }

    public static int findGround(ServerLevel level, int x, int z){
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        while(y > level.getMinY()){
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            if(!state.getFluidState().isEmpty()){
                break;
            }
            if(state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.canBeReplaced()){
                y--;
                continue;
            }
            break;
        }
        return y;
    }

    private static final double MIN_FROM_BUILDING = 40;

    private static boolean nearOtherBuildings(KingdomSavedData data, BlockPos site){
        for(Kingdom kingdom : Kingdom.realms()){
            for(Upgrade upgrade : Upgrade.values()){
                BlockPos building = data.getUpgradeSite(kingdom, upgrade);
                if(building != null && flatDistance(building, site) < MIN_FROM_BUILDING){
                    return true;
                }
            }
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if(server != null){
            for(Fort fort : FortSavedData.get(server.overworld()).getForts()){
                if(flatDistance(fort.center(), site) < MIN_FROM_BUILDING){
                    return true;
                }
            }
        }
        return false;
    }

    private static double flatDistance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static boolean isRecovering(ServerLevel level, Kingdom kingdom){
        Long burnedAt = LAST_BURNED.get(kingdom.name());
        if(burnedAt == null){
            return false;
        }
        return level.getGameTime() - burnedAt < CAMP_COOLDOWN;
    }

}


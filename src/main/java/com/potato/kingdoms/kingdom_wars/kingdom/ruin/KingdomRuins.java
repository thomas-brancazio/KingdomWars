package com.potato.kingdoms.kingdom_wars.kingdom.ruin;

// Our main class
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Kingdom classes
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.kingdom.Camp;
import com.potato.kingdoms.kingdom_wars.kingdom.Kingdom;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomArmies;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomCamps;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.KingdomWarfare;
import com.potato.kingdoms.kingdom_wars.kingdom.Upgrade;
import com.potato.kingdoms.kingdom_wars.kingdom.WarParty;
// Fort classes
import com.potato.kingdoms.kingdom_wars.kingdom.fort.Fort;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortType;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.KingdomForts;
// Minecraft
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
// Java collections
import java.util.*;


@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomRuins {
    private static final Upgrade[] BUILDING_UPGRADES = {Upgrade.SMITHY, Upgrade.TRAINING};
    private static final int BUILDING_HALF = 7;
    private static final int BUILDING_HEIGHT = 20;

    private static final int FORT_HEIGHT = 24;

    private static final int BURN_SECONDS = 20;
    private static final int RAID_MARGIN = 4;
    private static final int RAID_HEIGHT = 3;
    private static final int FIRES = 40;

    private static final int STRUCTURE_CHANCE = 2;
    private static final double TARGET_RANGE = 300;

    private static final int BUILDING_DEFENSE = 2;
    private static final double FOLLOW_RANGE = 200;

    private static final long REPAIR_WAIT = 2 * 24000L;
    private static final int BUILDING_REPAIR = 60;
    private static final int REPAIR_RESERVE = 50;
    private static final long CAMP_COOLDOWN = 2 * 24000L;

    private static final double RUIN_RANGE = 80;
    public static final int RUIN_MOOD = -8;

    private static final double DIVERT_RANGE = 48;
    private static final double SIEGE_DISTANCE = 32;

    private static final int CAMP_HALF = 10;
    private static final int CAMP_HEIGHT = 12;

    private static final Map<Long, Integer> BURNING = new HashMap<>();
    private static final Map<String, Integer> PAPER_RAIDS = new HashMap<>();

    private record Site(String kind, Kingdom owner, BlockPos center, int half, int height) {}

    private static List<Site> standingSites(ServerLevel level, KingdomSavedData data){
        List<Site> sites = new ArrayList<>();

        for(Fort fort : FortSavedData.get(level).getForts()){
            if(fort.built()){
                sites.add(new Site(fort.type(), fort.ownerKingdom(), fort.center(), fort.fortType().size() / 2, FORT_HEIGHT));
            }
        }

        RuinSavedData ruins = RuinSavedData.get(level);
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null){
                continue;
            }
            for(Upgrade upgrade : BUILDING_UPGRADES){
                BlockPos site = data.getUpgradeSite(kingdom, upgrade);
                if(site != null && data.getUpgradeBuilt(kingdom, upgrade) > 0
                    && ruins.findRuin(upgrade.name(), kingdom) == null){
                    sites.add(new Site(upgrade.name(), kingdom, site, BUILDING_HALF, BUILDING_HEIGHT));
                }
            }
        }
        return sites;
    }

    public static Site siteAt(List<Site> sites, long pos){
        for(Site site : sites){
            if(site.center().asLong() == pos){
                return site;
            }
        }
        return null;
    }

    private static boolean isCampTarget(KingdomSavedData data, long pos){
        for(Camp camp : data.getCamps()){
            if(camp.pos() == pos){
                return true;
            }
        }
        return false;
    }

    private static boolean isHandledElsewhere(KingdomSavedData data, long pos){
        BlockPos target = BlockPos.of(pos);
        return data.hasVillage(target) || data.getCapitalOwner(target) != null || isCampTarget(data, pos);
    }

    private static boolean isThreatened(KingdomSavedData data, Site site){
        for(WarParty other : data.getArmies()){
            if(other.target() == site.center().asLong() && other.enemyKingdom() == site.owner()){
                return true;
            }
        }
        return false;
    }

    private static boolean isFortKind(String kind) {
        return kind.equals(FortType.WATCHTOWER.name()) || kind.equals(FortType.OUTPOST.name());
    }

    private static int halfOf(String kind) {
        return isFortKind(kind) ? FortType.valueOf(kind).size() / 2 : BUILDING_HALF;
    }

    private static int heightOf(String kind) {
        return isFortKind(kind) ? FORT_HEIGHT : BUILDING_HEIGHT;
    }

    private static String displayName(String kind){
        if(kind.equals(Ruin.CAMP)){
            return "war camp";
        }
        if(isFortKind(kind)){
            return FortType.valueOf(kind).file();
        }
        return Upgrade.valueOf(kind).getDisplayName().toLowerCase();
    }

    // ===== EVERY SECOND =====

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        PAPER_RAIDS.keySet().removeIf(id -> data.getArmy(id) == null);

        for(Site site : standingSites(level, data)){
            checkRaid(level, data, site);
        }
        divertToStructures(level, data);
        retargetArmies(level, data);
        tendRuins(level, data, RuinSavedData.get(level));
    }

    // ===== RAIDS =====

    private static void checkRaid(ServerLevel level, KingdomSavedData data, Site site){
        BlockPos center = site.center();
        long key = center.asLong();
        int reach = site.half() + RAID_MARGIN;

        if(!level.hasChunksAt(center.getX() - reach, center.getZ() - reach, center.getX() + reach, center.getZ() + reach)){
            BURNING.remove(key);
            return;
        }

        BlockPos ground = new BlockPos(center.getX(), floorOf(level, center, site.half()) + 1, center.getZ());

        Map<Kingdom, Integer> forces = KingdomWarfare.countForces(level, ground, reach, RAID_HEIGHT);
        Kingdom attacker = KingdomWarfare.strongestAttacker(data, forces, site.owner());

        if(attacker == null || forces.getOrDefault(site.owner(), 0) > 0){
            BURNING.remove(key);
            return;
        }

        int seconds = BURNING.merge(key, 1, Integer::sum);
        if(seconds >= BURN_SECONDS){
            BURNING.remove(key);
            burn(level, data, site, attacker, true);
            return;
        }

        KingdomWarfare.showToAttackers(level, ground, reach, attacker,
                "Burning the " + displayName(site.kind()) + ": " + seconds + "/" + BURN_SECONDS);
    }

    private static void burn(ServerLevel level, KingdomSavedData data, Site site, Kingdom attacker, boolean inWorld){
        long pathTo = 0L;
        if(isFortKind(site.kind())){
            FortSavedData forts = FortSavedData.get(level);
            Fort fort = forts.getFort(site.center().asLong());
            if(fort != null){
                pathTo = fort.pathTo();
                forts.removeFort(fort);
            }
        }

        RuinSavedData.get(level).updateRuin(new Ruin(site.kind(), site.owner().name(), site.center().asLong(),
                pathTo, level.getGameTime(), inWorld, false));

        if(inWorld){
            scorch(level, site.center(), site.half(), site.height());
        }

        KingdomArmies.announce(level, Component.literal("🔥 " + attacker.getDisplayName() + " has burned "
                        + site.owner().getDisplayName() + "'s " + displayName(site.kind()) + "!")
                .withStyle(attacker.getColor(), ChatFormatting.BOLD));
    }

    // ===== ARMIES =====
    public static BlockPos chooseStructureTarget(ServerLevel level, KingdomSavedData data, WarParty party){
        if(level.getRandom().nextInt(STRUCTURE_CHANCE) != 0){
            return null;
        }
        BlockPos best = null;
        double bestDistance = TARGET_RANGE;
        for(Site site : standingSites(level, data)){
            if(site.owner() != party.enemyKingdom()){
                continue;
            }
            double dx = site.center().getX() - party.x();
            double dz = site.center().getZ() - party.z();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if(distance < bestDistance){
                bestDistance = distance;
                best = site.center();
            }
        }
        return best;
    }

    public static void defendOrGoHome(ServerLevel level, KingdomSavedData data, WarParty party){
        Kingdom owner = party.ownerKingdom();
        List<Site> sites = standingSites(level, data);
        BlockPos best = null;
        double bestDistance = FOLLOW_RANGE;
        for(WarParty enemy : data.getArmies()){
            if(enemy.enemyKingdom() != owner || enemy.target() == party.target()){
                continue;
            }
            BlockPos target = enemy.targetPos();
            boolean ourVillage = data.hasVillage(target) && data.getVillageOwner(target) == owner;
            Site site = siteAt(sites, enemy.target());
            boolean ourStructure = site != null && site.owner() == owner;
            if(!ourVillage && !ourStructure){
                continue;
            }
            double dx = target.getX() - party.x();
            double dz = target.getZ() - party.z();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if(distance < bestDistance){
                bestDistance = distance;
                best = target;
            }
        }

        if(best != null){
            KingdomArmies.retarget(level, data, party, best);
            KingdomArmies.announce(level, Component.literal(owner.getDisplayName() + "'s soldiers march to defend "
                    + best.getX() + ", " + best.getZ() + ".").withStyle(owner.getColor()));
            return;
        }

        KingdomWarfare.sendHome(level, data, party);
    }

    public static boolean siegeStructure(ServerLevel level, KingdomSavedData data, WarParty party){
        if(isHandledElsewhere(data, party.target())){
            return false;
        }
        Site site = siteAt(standingSites(level, data), party.target());
        if(site != null && site.owner() == party.ownerKingdom()){
            if(!isThreatened(data, site)){
                defendOrGoHome(level, data, party);
            }
            return true;
        }
        if(site == null || site.owner() != party.enemyKingdom()){
            PAPER_RAIDS.remove(party.id());
            KingdomWarfare.sendToNextTarget(level, data, party);
            return true;
        }
        int seconds = PAPER_RAIDS.merge(party.id(), 1, Integer::sum);
        if(seconds < BURN_SECONDS){
            return true;
        }
        PAPER_RAIDS.remove(party.id());
        RandomSource random = level.getRandom();
        double attack = party.strength() * (0.75 + random.nextDouble() * 0.5);
        double defense = defenseOf(level, site) * (0.75 + random.nextDouble() * 0.5);
        if(attack < defense){
            data.removeArmy(party.id());
            KingdomArmies.announce(level, Component.literal(site.owner().getDisplayName() + "'s " + displayName(site.kind())
                    + " held off " + party.ownerKingdom().getDisplayName() + "'s attack!").withStyle(site.owner().getColor()));
            return true;
        }

        WarParty survivor = party.withLosses(2);
        if(survivor.size() <= 0){
            data.removeArmy(party.id());
        }
        else{
            data.updateArmy(survivor);
        }
        burn(level, data, site, party.ownerKingdom(), false);
        return true;
    }

    private static double defenseOf(ServerLevel level, Site site){
        if(isFortKind(site.kind())){
            Fort fort = FortSavedData.get(level).getFort(site.center().asLong());
            return (fort == null) ? BUILDING_DEFENSE : fort.soldiers() + fort.archers() + BUILDING_DEFENSE;
        }
        return BUILDING_DEFENSE;
    }

    private static void retargetArmies(ServerLevel level, KingdomSavedData data){
        List<Site> sites = standingSites(level, data);
        for(WarParty party : data.getArmies()){
            if(isHandledElsewhere(data, party.target())){
                continue;
            }
            Site site = siteAt(sites, party.target());

            if(site != null && site.owner() == party.enemyKingdom()){
                continue;
            }

            if(site != null && site.owner() == party.ownerKingdom()){
                if(!isThreatened(data, site)){
                    defendOrGoHome(level, data, party);
                }
                continue;
            }
            KingdomWarfare.sendToNextTarget(level, data, party);
        }
    }

    private static void divertToStructures(ServerLevel level, KingdomSavedData data){
        List<Site> sites = standingSites(level, data);
        for(WarParty party : data.getArmies()){
            String who = party.ownerKingdom().getDisplayName() + " army at " + (int) party.x() + ", " + (int) party.z();

            if(siteAt(sites, party.target()) != null || isCampTarget(data, party.target())){
                continue;
            }
            BlockPos target = party.targetPos();
            Kingdom holder = data.hasVillage(target) ? data.getVillageOwner(target) : data.getCapitalOwner(target);
            if(holder == null || holder != party.enemyKingdom()){
                continue;
            }

            double tx = target.getX() - party.x();
            double tz = target.getZ() - party.z();
            double toTarget = Math.sqrt(tx * tx + tz * tz);

            if(toTarget <= SIEGE_DISTANCE){
                continue;
            }

            Site best = null;
            double bestDistance = Math.min(DIVERT_RANGE, toTarget);
            for(Site site : sites){
                if(site.owner() != party.enemyKingdom()){
                    continue;
                }
                double dx = site.center().getX() - party.x();
                double dz = site.center().getZ() - party.z();
                double distance = Math.sqrt(dx * dx + dz * dz);
                if(distance < bestDistance){
                    bestDistance = distance;
                    best = site;
                }
            }

            if(best == null){
                continue;
            }

            KingdomArmies.retarget(level, data, party, best.center());
            KingdomArmies.announce(level, Component.literal("⚔ " + party.ownerKingdom().getDisplayName()
                    + "'s army turns aside to attack " + best.owner().getDisplayName() + "'s "
                    + displayName(best.kind()) + "!").withStyle(party.ownerKingdom().getColor()));
        }
    }

    // ===== THE BLOCKS =====

    private static int floorOf(ServerLevel level, BlockPos center, int half){
        return KingdomCamps.findGround(level, center.getX() - half, center.getZ() - half);
    }

    private static void scorch(ServerLevel level, BlockPos center, int half, int height){
        RandomSource random = level.getRandom();
        int floorY = floorOf(level, center, half);
        BlockPos from = new BlockPos(center.getX() - half, floorY, center.getZ() - half);
        BlockPos to = new BlockPos(center.getX() + half, floorY + height, center.getZ() + half);

        for(BlockPos pos : BlockPos.betweenClosed(from, to)){
            BlockState state = level.getBlockState(pos);
            if(state.isAir()){
                continue;
            }
            BlockState burnt = burnt(state, random);
            if(burnt != state){
                level.setBlock(pos, burnt, Block.UPDATE_CLIENTS);
            }
        }

        for(int i = 0; i < FIRES; i++){
            BlockPos spot = new BlockPos(center.getX() + random.nextInt(half * 2 + 1) - half,
                    floorY + 1 + random.nextInt(height), center.getZ() + random.nextInt(half * 2 + 1) - half);
            for(int down = 0; down < 8 && level.getBlockState(spot.below()).isAir(); down++){
                spot = spot.below();
            }
            if(level.getBlockState(spot).isAir() && !level.getBlockState(spot.below()).isAir()){
                level.setBlockAndUpdate(spot, Blocks.FIRE.defaultBlockState());
            }
        }
    }

    private static BlockState burnt(BlockState state, RandomSource random){
        BlockState air = Blocks.AIR.defaultBlockState();
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS) || state.is(BlockTags.BANNERS)
                || state.is(BlockTags.BEDS) || state.is(BlockTags.WOODEN_DOORS) || state.is(Blocks.HAY_BLOCK)
                || state.is(Blocks.LANTERN) || state.is(Blocks.LADDER) || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.GLASS) || state.is(Blocks.BARREL)) {
            return air;
        }
        if(isWood(state)){
            int roll = random.nextInt(10);
            if(roll < 6){
                return air;
            }
            if (roll < 7 && state.is(BlockTags.LOGS)) {
                return Blocks.COAL_BLOCK.defaultBlockState();
            }
            return state;
        }
        if (state.is(Blocks.STONE_BRICKS)) {
            int roll = random.nextInt(10);
            if (roll < 3) {
                return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            }
            if (roll < 4) {
                return Blocks.COBBLESTONE.defaultBlockState();
            }
            if (roll < 5) {
                return air;
            }
            return state;
        }
        if ((state.is(Blocks.STONE_BRICK_STAIRS) || state.is(Blocks.STONE_BRICK_WALL) || state.is(Blocks.STONE_BRICK_SLAB))
                && random.nextInt(3) == 0) {
            return air;
        }
        if (state.is(Blocks.GRASS_BLOCK) && random.nextInt(3) == 0) {
            return Blocks.COARSE_DIRT.defaultBlockState();
        }

        return state;
    }

    private static boolean isWood(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_SLABS) || state.is(BlockTags.WOODEN_FENCES) || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.WOODEN_TRAPDOORS);
    }

    private static void wipe(ServerLevel level, BlockPos center, int half){
        int floorY = floorOf(level, center, half);
        for (int x = center.getX() - half; x <= center.getX() + half; x++) {
            for (int z = center.getZ() - half; z <= center.getZ() + half; z++) {
                for (int y = floorY + 1; y <= floorY + FORT_HEIGHT + 2; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                level.setBlock(new BlockPos(x, floorY, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void clearCamp(ServerLevel level, BlockPos center){
        int floorY = center.getY() - 1;
        for(int x = center.getX() - CAMP_HALF; x <= center.getX() + CAMP_HALF; x++){
            for(int z = center.getZ() - CAMP_HALF; z <= center.getZ() + CAMP_HALF; z++){
                for(int y = floorY + 1; y <= floorY + CAMP_HEIGHT; y++){
                    BlockPos pos = new BlockPos(x, y, z);
                    if(!level.getBlockState(pos).isAir()){
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                BlockPos floor = new BlockPos(x, floorY, z);
                if(level.getBlockState(floor).getFluidState().isEmpty()){
                    level.setBlock(floor, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }
    // ===== RUINS OVER TIME =====

    private static void tendRuins(ServerLevel level, KingdomSavedData data, RuinSavedData ruins){
        for(Ruin ruin : ruins.getRuins()){
            if(ruin.isCamp()){
                if(level.getGameTime() - ruin.burnedAt() < CAMP_COOLDOWN){
                    continue;
                }
                BlockPos center = ruin.center();
                int reach = CAMP_HALF + 2;
                if(!level.hasChunksAt(center.getX() - reach, center.getZ() - reach,
                        center.getX() + reach, center.getZ() + reach)){
                    continue;
                }
                clearCamp(level, center);
                ruins.removeRuin(ruin);
                continue;

            }
            if(ruin.scorched() && !ruin.repairing()){
                continue;
            }
            BlockPos center = ruin.center();
            int reach = halfOf(ruin.kind()) + 2;
            if (!level.hasChunksAt(center.getX() - reach, center.getZ() - reach, center.getX() + reach, center.getZ() + reach)) {
                continue;
            }
            if(ruin.repairing()){
                rebuild(level, data, ruins, ruin);
            }
            else{
                scorch(level, center, halfOf(ruin.kind()), heightOf(ruin.kind()));
                ruins.updateRuin(ruin.asScorched());
            }
        }
    }

    private static void rebuild(ServerLevel level, KingdomSavedData data, RuinSavedData ruins, Ruin ruin){
        wipe(level, ruin.center(), halfOf(ruin.kind()));
        Kingdom owner = ruin.ownerKingdom();
        if(ruin.isFort()){
            FortType type = FortType.valueOf(ruin.kind());
            FortSavedData.get(level).updateFort(new Fort(ruin.owner(), ruin.kind(), ruin.pos(), ruin.pathTo(),
                    false, type.soldiers(), type.archers()));
        }
        else{
            data.setUpgradeBuilt(owner, Upgrade.valueOf(ruin.kind()), 0);
        }
        ruins.removeRuin(ruin);
        KingdomArmies.announce(level, Component.literal("🔨 " + owner.getDisplayName() + " rebuilds its "
                        + displayName(ruin.kind()) + " at " + ruin.center().getX() + ", " + ruin.center().getZ() + ".")
                .withStyle(owner.getColor()));
    }

    public static void planRepairs(ServerLevel level, KingdomSavedData data){
        RuinSavedData ruins = RuinSavedData.get(level);
        FortSavedData forts = FortSavedData.get(level);
        for(Ruin ruin : ruins.getRuins()){
            if (ruin.isCamp() || ruin.repairing()) {
                continue;
            }
            Kingdom owner = ruin.ownerKingdom();
            if (data.getCapital(owner) == null || !data.getEnemiesOf(owner).isEmpty()
                    || level.getGameTime() - ruin.burnedAt() < REPAIR_WAIT) {
                continue;
            }
            int cost;
            if(ruin.isFort()){
                FortType type = FortType.valueOf(ruin.kind());
                if (forts.countOf(owner, type) >= KingdomForts.maxOf(type)) {
                    continue;
                }
                cost = type.cost();
            }
            else{
                cost = BUILDING_REPAIR;
            }
            if(data.getGold(owner) < cost + REPAIR_RESERVE || !data.trySpendGold(owner, cost)){
                continue;
            }
            ruins.updateRuin(ruin.asRepairing());
            KingdomArmies.announce(level, Component.literal("🔨 " + owner.getDisplayName() + " pays to rebuild its "
                    + displayName(ruin.kind()) + ".").withStyle(owner.getColor()));
        }
    }

    // ===== FOR OTHER FILES =====

    public static boolean isRuined(Kingdom kingdom, Upgrade upgrade){
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if(server == null){
            return false;
        }
        return RuinSavedData.get(server.overworld()).findRuin(upgrade.name(), kingdom) != null;
    }

    public static String ruinNear(Kingdom kingdom, BlockPos village){
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return null;
        }
        for(Ruin ruin : RuinSavedData.get(server.overworld()).getRuins()){
            if(ruin.isCamp() || !ruin.owner().equals(kingdom.name())){
                continue;
            }
            double dx = ruin.center().getX() - village.getX();
            double dz = ruin.center().getZ() - village.getZ();
            if (dx * dx + dz * dz <= RUIN_RANGE * RUIN_RANGE) {
                return displayName(ruin.kind());
            }
        }
        return null;
    }

    public static void recordCampBurned(ServerLevel level, Camp camp) {
        RuinSavedData.get(level).updateRuin(new Ruin(Ruin.CAMP, camp.owner(), camp.pos(), 0L,
                level.getGameTime(), true, false));
    }

    public static boolean isCampRecovering(ServerLevel level, Kingdom kingdom) {
        for (Ruin ruin : RuinSavedData.get(level).getRuins()) {
            if (ruin.isCamp() && ruin.owner().equals(kingdom.name())
                    && level.getGameTime() - ruin.burnedAt() < CAMP_COOLDOWN) {
                return true;
            }
        }
        return false;
    }

    public static String burnNearest(ServerLevel level, BlockPos near) {
        KingdomSavedData data = KingdomSavedData.get(level);
        Site nearest = null;
        double best = 64 * 64;
        for (Site site : standingSites(level, data)) {
            double distance = site.center().distSqr(near);
            if (distance < best) {
                best = distance;
                nearest = site;
            }
        }
        if (nearest == null) {
            return null;
        }
        burn(level, data, nearest, nearest.owner(), true);
        return displayName(nearest.kind());
    }

    public static boolean isStructureTarget(ServerLevel level, KingdomSavedData data, long pos){
        return siteAt(standingSites(level, data), pos) != null;
    }

    private static final int CAMP_SPREAD = 6;

    public static int spreadRadius(ServerLevel level, KingdomSavedData data, WarParty party){
        long pos = party.target();
        if(data.getCamp(pos) != null){
            return CAMP_SPREAD;
        }
        Site site = siteAt(standingSites(level, data), pos);
        if(site == null){
            return 0;
        }
        if(site.owner() == party.ownerKingdom()){
            return site.half() + 2;
        }
        if(site.kind().equals(FortType.WATCHTOWER.name())){
            return site.half() + 2;
        }
        return 3;
    }
}

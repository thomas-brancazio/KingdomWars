package com.potato.kingdoms.kingdom_wars.kingdom.bandit;

// Our main class and mobs
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.*;
// Kingdom classes
import com.potato.kingdoms.kingdom_wars.kingdom.*;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.Fort;
import com.potato.kingdoms.kingdom_wars.kingdom.fort.FortSavedData;
import com.potato.kingdoms.kingdom_wars.kingdom.road.KingdomRoads;
import com.potato.kingdoms.kingdom_wars.kingdom.road.Road;
import com.potato.kingdoms.kingdom_wars.kingdom.road.RoadSavedData;
// Minecraft
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
// NeoForge
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
// Java
import java.util.*;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomBandits {

    private static final Identifier HIDEOUT_ID = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "bandit_hideout");
    private static final int HALF = 7;
    private static final int FOUNDATION = 3;
    private static final int MAX_UNEVEN = 5;

    private static final int MAX_HIDEOUTS = 3;
    private static final int PLAN_CHANCE = 3;
    private static final int SITE_TRIES = 12;

    private static final int MIN_OFF_ROAD = 40;
    private static final int MAX_OFF_ROAD = 64;

    private static final double MIN_FROM_VILLAGE = 64;
    private static final double MIN_FROM_CAPITAL = 120;
    private static final double MIN_FROM_STRUCTURE = 64;
    private static final double MIN_FROM_HIDEOUT = 160;

    private static final int CUTTHROATS = 4;
    private static final int ARCHERS = 2;

    private static final int[][] CUTTHROAT_SPOTS = {{-2, -2}, {2, -2}, {-2, 2}, {0, 3}};
    private static final int[][] ARCHER_SPOTS = {{-4, -1}, {4, -1}};
    private static final int[][] CHIEF_SPOTS = {{2, 2}};

    private static final double LEASH = 12;

    private static final double ROB_RANGE = 120;
    private static final int ROB_GOLD = 10;

    private static final double MOOD_RANGE = 120;
    public static final int BANDIT_MOOD = -6;

    private static final double AMBUSH_RANGE = 160;
    private static final int AMBUSH_CHANCE = 90;
    private static final long AMBUSH_COOLDOWN = 3 * 60 * 20;
    private static final int AMBUSH_SIZE = 3;
    private static final long AMBUSH_LIFETIME = 3 * 60 * 20;

    private static final String HIDEOUT_TAG_PREFIX = "kingdom_wars.hideout:";
    private static final String AMBUSH_TAG_PREFIX = "kingdom_wars.ambush_until:";

    private static final Map<UUID, Long> LAST_AMBUSH = new HashMap<>();

    public static void planHideouts(ServerLevel level, KingdomSavedData data){
        HideoutSavedData hideouts = HideoutSavedData.get(level);
        for(Hideout hideout : hideouts.getHideouts()){
            if(hideout.chief() && hideout.cutthroats() < CUTTHROATS){
                hideouts.updateHideout(hideout.withBand(hideout.cutthroats() + 1, hideout.archers(), true));
            }
        }
        robRoads(level, data, hideouts);
        if(hideouts.getHideouts().size() >= MAX_HIDEOUTS || level.getRandom().nextInt(PLAN_CHANCE) != 0){
            return;
        }
        Hideout hideout = chooseSite(level, data, hideouts);
        if(hideout == null){
            return;
        }
        hideouts.updateHideout(hideout);
        KingdomArmies.announce(level, Component.literal("🗡 Travelers whisper of bandits in the wilds near "
                + hideout.center().getX() + ", " + hideout.center().getZ() + ".").withStyle(ChatFormatting.DARK_RED));
    }

    private static void robRoads(ServerLevel level, KingdomSavedData data, HideoutSavedData hideouts){
        List<Road> roads = RoadSavedData.get(level).getRoads();
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null){
                continue;
            }
            int bands = 0;
            for(Hideout hideout : hideouts.getHideouts()){
                if(!hideout.isEmpty() && nearRoadOf(roads, kingdom, hideout.center(), ROB_RANGE)){
                    bands++;
                }
            }
            int loot = Math.min(data.getGold(kingdom), bands * ROB_GOLD);
            if(loot <= 0 || !data.trySpendGold(kingdom, loot)){
                continue;
            }
            KingdomArmies.announceTo(level, Component.literal("🗡 Bandits on the roads have robbed "
                    + kingdom.getDisplayName() + "'s merchants of " + loot + " gold.").withStyle(ChatFormatting.DARK_RED), kingdom);
        }
    }

    private static boolean nearRoadOf(List<Road> roads, Kingdom kingdom, BlockPos spot, double range){
        for(Road road : roads){
            if(road.owner().equals(kingdom.name())
                    && distanceToLine(spot, road.fromPos(), road.toPos()) <= range){
                return true;
            }
        }
        return false;
    }

    private static double distanceToLine(BlockPos spot, BlockPos a, BlockPos b){
        double abX = b.getX() - a.getX();
        double abZ = b.getZ() - a.getZ();
        double lengthSqr = abX * abX + abZ * abZ;
        double along = lengthSqr == 0 ? 0 : ((spot.getX() - a.getX()) * abX + (spot.getZ() - a.getZ()) * abZ) / lengthSqr;
        along = Math.clamp(along, 0.0, 1.0);
        double dx = spot.getX() - (a.getX() + abX * along);
        double dz = spot.getZ() - (a.getZ() + abZ * along);
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static Hideout chooseSite(ServerLevel level, KingdomSavedData data, HideoutSavedData hideouts){
        List<Road> roads = RoadSavedData.get(level).getRoads();
        if(roads.isEmpty()){
            return null;
        }
        RandomSource random = level.getRandom();
        for(int i = 0; i < SITE_TRIES; i++){
            Road road = roads.get(random.nextInt(roads.size()));
            BlockPos from = road.fromPos();
            BlockPos to = road.toPos();
            double along = 0.2 + random.nextDouble() * 0.6;
            double x = from.getX() + (to.getX() - from.getX()) * along;
            double z = from.getZ() + (to.getZ() - from.getZ()) * along;
            double dx = to.getX() - from.getX();
            double dz = to.getZ() - from.getZ();
            double length = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
            int side = random.nextBoolean() ? 1 : -1;
            int offset = MIN_OFF_ROAD + random.nextInt(MAX_OFF_ROAD - MIN_OFF_ROAD + 1);
            BlockPos site = BlockPos.containing(x - dz / length * side * offset, from.getY(), z + dx / length * side * offset);
            if (isClear(level, data, hideouts, site)) {
                return new Hideout(site.asLong(), false, CUTTHROATS, ARCHERS, true);
            }
        }
        return null;
    }

    private static boolean isClear(ServerLevel level, KingdomSavedData data, HideoutSavedData hideouts, BlockPos site) {
        if (data.findNearestVillage(site, MIN_FROM_VILLAGE) != null) {
            return false;
        }
        for (Kingdom kingdom : Kingdom.realms()) {
            BlockPos capital = data.getCapital(kingdom);
            if (capital != null && flatDistance(capital, site) < MIN_FROM_CAPITAL) {
                return false;
            }
            for (Upgrade upgrade : Upgrade.values()) {
                BlockPos building = data.getUpgradeSite(kingdom, upgrade);
                if (building != null && flatDistance(building, site) < MIN_FROM_STRUCTURE) {
                    return false;
                }
            }
        }
        for (Camp camp : data.getCamps()) {
            if (flatDistance(camp.center(), site) < MIN_FROM_STRUCTURE) {
                return false;
            }
        }
        for (Fort fort : FortSavedData.get(level).getForts()) {
            if (flatDistance(fort.center(), site) < MIN_FROM_STRUCTURE) {
                return false;
            }
        }
        for (Hideout other : hideouts.getHideouts()) {
            if (flatDistance(other.center(), site) < MIN_FROM_HIDEOUT) {
                return false;
            }
        }
        return KingdomRoads.closestRoadPoint(level, site.getX(), site.getZ(), MIN_OFF_ROAD - 8) == null;
    }

    private static double flatDistance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 20 != 0) {
            return;
        }
        HideoutSavedData hideouts = HideoutSavedData.get(level);
        for(Hideout hideout : hideouts.getHideouts()){
            BlockPos center = hideout.center();
            int reach = HALF + 4;
            if (!level.hasChunksAt(center.getX() - reach, center.getZ() - reach, center.getX() + reach, center.getZ() + reach)) {
                continue;
            }
            if (!hideout.built()) {
                build(level, hideouts, hideout);
            } else if (hideout.isEmpty()) {
                wipedOut(level, hideouts, hideout);
            } else {
                postBand(level, hideout);
            }
        }
        ambushes(level, hideouts);
    }

    private static void build(ServerLevel level, HideoutSavedData hideouts, Hideout hideout){
        BlockPos center = hideout.center();
        int groundY = checkSite(level, center);
        if(groundY == Integer.MIN_VALUE){
            hideouts.removeHideout(hideout);
            return;
        }
        Optional<StructureTemplate> template = level.getStructureTemplateManager().get(HIDEOUT_ID);
        if (template.isEmpty()) {
            Kingdom_wars.LOGGER.error("Could not find the hideout structure: " + HIDEOUT_ID);
            return;
        }
        for (BlockPos pos : BlockPos.betweenClosed(center.getX() - HALF, groundY + 1, center.getZ() - HALF,
                center.getX() + HALF, groundY + 25, center.getZ() + HALF)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockPos corner = new BlockPos(center.getX() - HALF, groundY - FOUNDATION, center.getZ() - HALF);
        template.get().placeInWorld(level, corner, corner, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_ALL);
        hideouts.removeHideout(hideout);
        hideouts.updateHideout(hideout.asBuilt(groundY + 1));
    }

    private static int checkSite(ServerLevel level, BlockPos center){
        int[][] samples = {{0, 0}, {-HALF, -HALF}, {HALF, -HALF}, {-HALF, HALF}, {HALF, HALF}};
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int[] sample : samples) {
            int x = center.getX() + sample[0];
            int z = center.getZ() + sample[1];
            int y = KingdomCamps.findGround(level, x, z);
            BlockState ground = level.getBlockState(new BlockPos(x, y, z));
            if (!ground.getFluidState().isEmpty() || ground.is(BlockTags.PLANKS) || ground.is(Blocks.DIRT_PATH)
                    || ground.is(Blocks.COBBLESTONE) || ground.is(Blocks.STONE_BRICKS)) {
                return Integer.MIN_VALUE;
            }
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }
        return (highest - lowest > MAX_UNEVEN) ? Integer.MIN_VALUE : KingdomCamps.findGround(level, center.getX(), center.getZ());
    }

    private static void wipedOut(ServerLevel level, HideoutSavedData hideouts, Hideout hideout){
        hideouts.removeHideout(hideout);
        KingdomArmies.announce(level, Component.literal("⚔ The bandits near " + hideout.center().getX() + ", "
                + hideout.center().getZ() + " have been wiped out!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    private static void postBand(ServerLevel level, Hideout hideout){
        String tag = HIDEOUT_TAG_PREFIX + hideout.pos();
        AABB area = new AABB(hideout.center()).inflate(48, 24, 48);
        List<KingdomSoldierEntity> chiefs = new ArrayList<>();
        List<KingdomSoldierEntity> cutthroats = new ArrayList<>();
        List<KingdomSoldierEntity> archers = new ArrayList<>();
        for (KingdomSoldierEntity bandit : level.getEntitiesOfClass(KingdomSoldierEntity.class, area,
                mob -> mob.isAlive() && mob.entityTags().contains(tag))) {
            if (bandit instanceof BanditChiefEntity) {
                chiefs.add(bandit);
            } else if (bandit instanceof BanditArcherEntity) {
                archers.add(bandit);
            } else {
                cutthroats.add(bandit);
            }
        }
        match(level, hideout, tag, chiefs, hideout.chief() ? 1 : 0, ModEntities.BANDIT_CHIEF.get(), CHIEF_SPOTS);
        match(level, hideout, tag, cutthroats, hideout.cutthroats(), ModEntities.BANDIT.get(), CUTTHROAT_SPOTS);
        match(level, hideout, tag, archers, hideout.archers(), ModEntities.BANDIT_ARCHER.get(), ARCHER_SPOTS);
    }

    private static void match(ServerLevel level, Hideout hideout, String tag, List<KingdomSoldierEntity> present,
                              int wanted, EntityType<? extends KingdomSoldierEntity> type, int[][] spots) {
        for (int i = wanted; i < present.size(); i++) {
            present.get(i).discard();
        }
        for (int i = 0; i < Math.min(wanted, present.size()); i++) {
            keepInCamp(present.get(i), spotFor(hideout, spots, i));
        }
        for (int i = present.size(); i < wanted; i++) {
            BlockPos spot = spotFor(hideout, spots, i);
            KingdomSoldierEntity bandit = CastleKingdoms.spawnUnit(level, type, Kingdom.REBELS,
                    spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            if (bandit != null) {
                bandit.addTag(tag);
                bandit.setPersistenceRequired();
            }
        }
    }

    private static BlockPos spotFor(Hideout hideout, int[][] spots, int i) {
        int[] spot = spots[i % spots.length];
        return hideout.center().offset(spot[0], 0, spot[1]);
    }

    private static void keepInCamp(KingdomSoldierEntity bandit, BlockPos spot){
        if (bandit.getTarget() != null) {
            return;
        }
        Vec3 post = Vec3.atBottomCenterOf(spot);
        if(bandit.position().distanceToSqr(post) > LEASH * LEASH){
            bandit.getNavigation().moveTo(post.x, post.y, post.z, 1.0);
        }
    }

    public static void onBanditDied(ServerLevel level, Mob bandit){
        Hideout hideout = hideoutOf(level, bandit);
        if(hideout == null){
            return;
        }
        Hideout fewer;
        if (bandit instanceof BanditChiefEntity) {
            fewer = hideout.withBand(hideout.cutthroats(), hideout.archers(), false);
            KingdomArmies.announce(level, Component.literal("☠ A bandit chief has fallen near "
                    + hideout.center().getX() + ", " + hideout.center().getZ() + ".").withStyle(ChatFormatting.GOLD));
        } else if (bandit instanceof BanditArcherEntity) {
            fewer = hideout.withBand(hideout.cutthroats(), Math.max(0, hideout.archers() - 1), hideout.chief());
        } else {
            fewer = hideout.withBand(Math.max(0, hideout.cutthroats() - 1), hideout.archers(), hideout.chief());
        }
        HideoutSavedData.get(level).updateHideout(fewer);
    }

    private static Hideout hideoutOf(ServerLevel level, Mob bandit){
        for(String tag : bandit.entityTags()){
            if(tag.startsWith(HIDEOUT_TAG_PREFIX)){
                return HideoutSavedData.get(level).getHideout(Long.parseLong(tag.substring((HIDEOUT_TAG_PREFIX.length()))));
            }
        }
        return null;
    }

    public static boolean shouldLeave(ServerLevel level, Mob bandit){
        for (String tag : bandit.entityTags()) {
            if (tag.startsWith(HIDEOUT_TAG_PREFIX)) {
                return hideoutOf(level, bandit) == null;
            }
            if (tag.startsWith(AMBUSH_TAG_PREFIX)) {
                long until = Long.parseLong(tag.substring(AMBUSH_TAG_PREFIX.length()));
                return level.getGameTime() > until && bandit.getTarget() == null;
            }
        }
        return false;
    }

    private static void ambushes(ServerLevel level, HideoutSavedData hideouts){
        if (!level.isDarkOutside()) {
            return;
        }
        for(ServerPlayer player : level.players()){
            if(player.isSpectator() || player.isCreative()
                    || !KingdomRoads.isOnRoad(level, player.getX(), player.getZ())){
                continue;
            }
            if (!bandNear(hideouts, player.blockPosition(), AMBUSH_RANGE)) {
                continue;
            }
            Long last = LAST_AMBUSH.get(player.getUUID());
            if(last != null && level.getGameTime() - last < AMBUSH_COOLDOWN){
                continue;
            }
            if(level.getRandom().nextInt(AMBUSH_CHANCE) != 0){
                continue;
            }
            ambush(level, player);
            LAST_AMBUSH.put(player.getUUID(), level.getGameTime());
        }
    }

    private static boolean bandNear(HideoutSavedData hideouts, BlockPos spot, double range){
        for(Hideout hideout : hideouts.getHideouts()){
            if(!hideout.isEmpty() && flatDistance(hideout.center(), spot) < range){
                return true;
            }
        }
        return false;
    }

    public static int ambush(ServerLevel level, ServerPlayer player){
        RandomSource random = level.getRandom();
        int spawned = 0;
        for(int i = 0; i < AMBUSH_SIZE; i++){
            double angle = random.nextDouble() * Math.PI * 2;
            int distance = 14 + random.nextInt(8);
            int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) {
                continue;
            }
            int y = KingdomCamps.findGround(level, x, z);
            if (!level.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty()) {
                continue;
            }
            EntityType<? extends KingdomSoldierEntity> type = (i == 0) ? ModEntities.BANDIT_ARCHER.get() : ModEntities.BANDIT.get();
            KingdomSoldierEntity bandit = CastleKingdoms.spawnUnit(level, type, Kingdom.REBELS, x + 0.5, y, z + 0.5);
            if (bandit != null) {
                bandit.addTag(AMBUSH_TAG_PREFIX + (level.getGameTime() + AMBUSH_LIFETIME));
                bandit.setTarget(player);
                spawned++;
            }
        }
        if(spawned > 0){
            player.sendSystemMessage(Component.literal("🗡 Bandits leap from the shadows!")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        }
        return spawned;
    }

    public static boolean banditsNear(BlockPos village){
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return false;
        }
        return bandNear(HideoutSavedData.get(server.overworld()), village, MOOD_RANGE);
    }
}

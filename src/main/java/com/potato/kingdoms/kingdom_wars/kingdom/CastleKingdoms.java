package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class, for the mod ID
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Our entities
import com.potato.kingdoms.kingdom_wars.entity.*;
// Minecraft: text styles
// Minecraft: a block position
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
// Minecraft: a registry (a list of all things of one kind, like all structures)
import net.minecraft.core.Registry;
// Minecraft: the names of all the built-in registries
import net.minecraft.core.registries.Registries;
// Minecraft: chat text
// Minecraft: a "namespace:path" name
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
// Minecraft: the server-side world
import net.minecraft.server.level.ServerLevel;
// Minecraft: the "ID card" for a kind of mob
// Minecraft: why a mob is being spawned
// Minecraft: a world (used here for the Overworld's ID)
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
// Minecraft: a box around something in the world
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
// Minecraft: a type of structure (like our castle)
import net.minecraft.world.level.levelgen.structure.Structure;
// Minecraft: one specific structure placed in the world
import net.minecraft.world.level.levelgen.structure.StructureStart;
// NeoForge: event tools
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
// NeoForge: fired when a chunk loads
import net.neoforged.neoforge.event.level.ChunkEvent;
// NeoForge: fired every tick for each world
import net.neoforged.neoforge.event.tick.LevelTickEvent;
// Java: a list
import java.util.List;
// Java: a map that's safe to use from more than one thread
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class CastleKingdoms {

    private static final Identifier CASTLE_ID = Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "castle");
    private static final Map<BlockPos, BoundingBox> PENDING = new ConcurrentHashMap<>();

    private static final TagKey<Structure> KINGDOM_VILLAGES =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "kingdom_villages"));

    private static final Set<BlockPos> PENDING_VILLAGES = ConcurrentHashMap.newKeySet();

    private static final int SUBJECTS_PER_VILLAGE = 12;
    private static final double VILLAGE_RADIUS = 40;
    private static final int REGROW_CHANCE = 12;
    private static final int REGROWTH_MIN_HAPPINESS = 30;

    @SubscribeEvent
    public static void onChuck(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof  ServerLevel level) || level.dimension() != Level.OVERWORLD){
            return;
        }
        Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        for(StructureStart start : event.getChunk().getAllStarts().values()){
            if(!start.isValid()){
                continue;
            }
            BoundingBox firstPlace = start.getPieces().get(0).getBoundingBox();

            if(CASTLE_ID.equals(structures.getKey(start.getStructure()))){
                PENDING.put(firstPlace.getCenter(), firstPlace);
            }

            else if(structures.wrapAsHolder(start.getStructure()).is(KINGDOM_VILLAGES)){
                PENDING_VILLAGES.add(firstPlace.getCenter());
            }

        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD){
            return;
        }

        if(level.getGameTime() % 100 == 0){
            populateVillages(level);
            seatRulers(level, KingdomSavedData.get(level));
            regrowVillages(level, KingdomSavedData.get(level));
        }

        if((PENDING.isEmpty() && PENDING_VILLAGES.isEmpty()) || level.getGameTime() % 20 != 0){
            return;
        }

        for(Map.Entry<BlockPos, BoundingBox> entry : PENDING.entrySet()){
            BoundingBox box = entry.getValue();

            if(!level.hasChunksAt(box.minX(),box.minZ(), box.maxX(), box.maxZ())){
                continue;
            }

            PENDING.remove(entry.getKey());
            setUpCastle(level, box);
        }

        for(BlockPos center : PENDING_VILLAGES){
            PENDING_VILLAGES.remove(center);
            claimVillage(level, center);
        }
    }

    private static void setUpCastle(ServerLevel level, BoundingBox box){
        KingdomSavedData data = KingdomSavedData.get(level);

        BlockPos center = box.getCenter();

        if(data.isCastleClaimed(center)){
            return;
        }

        data.markCastleClaimed(center);

        List<Kingdom> homeless = data.getKingdomWithoutCapital();

        if(homeless.isEmpty()){
            return;
        }

        Kingdom kingdom = homeless.get(level.getRandom().nextInt(homeless.size()));

        BlockPos throne = new BlockPos(center.getX(), box.minY() + 2, center.getZ());

        data.setCapital(kingdom, throne);
        data.setRuler(kingdom, KingdomSavedData.NPC_RULER);
        int villagesJoined = data.claimVillagesNear(kingdom, throne);

        spawnUnit(level, ModEntities.KINGDOM_RULER.get(), kingdom,
                throne.getX() + 0.5, throne.getY() + 0.5, throne.getZ() + 0.5);

        data.setGarrison(kingdom, KingdomGarrisons.fullGarrison());

        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("The Kingdom of " + kingdom.getDisplayName() + " has risen at "
                                + center.getX() + ", " + center.getZ() + ", ruling " + villagesJoined + " villages!")
                        .withStyle(kingdom.getColor(), ChatFormatting.BOLD), false);
    }

    public static <T extends KingdomSoldierEntity> T spawnUnit(
            ServerLevel level, EntityType<T> type, Kingdom kingdom, double x, double y, double z){
        T unit = type.create(level, EntitySpawnReason.STRUCTURE);

        if(unit == null){
            return null;
        }

        unit.setPos(x, y, z);
        unit.finalizeSpawn(level, level.getCurrentDifficultyAt(unit.blockPosition()), EntitySpawnReason.STRUCTURE, null);
        unit.setKingdom(kingdom);
        level.addFreshEntity(unit);

        return unit;
    }

    private static void claimVillage(ServerLevel level, BlockPos center){
        KingdomSavedData data = KingdomSavedData.get(level);

        if(data.hasVillage(center)){
            return;
        }

        Kingdom owner = data.findKingdomAt(center);

        data.addVillage(center, owner);

        if(owner != null){
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("The village at " + center.getX() + ", " + center.getZ()
                                    + " swears loyalty to " + owner.getDisplayName() + ".")
                            .withStyle(owner.getColor()), false);
        }
    }

    private static void populateVillages(ServerLevel level){
        KingdomSavedData data = KingdomSavedData.get(level);

        for(Map.Entry<BlockPos, Kingdom> entry : data.getVillagesToPopulate().entrySet()){
            BlockPos center = entry.getKey();
            if (!level.hasChunksAt(center.getX() - 12, center.getZ() - 12, center.getX() + 12, center.getZ() + 12)) {
                continue;
            }

            data.markVillagePopulated(center);

            SubjectJob[] jobs = SubjectJob.values();

            for(int i = 0; i < SUBJECTS_PER_VILLAGE; i++) {
                spawnSubject(level, center, entry.getValue(), jobs[i % jobs.length]);
            }
        }
    }

    private static void spawnSubject(ServerLevel level, BlockPos village, Kingdom kingdom, SubjectJob job){
        int x = village.getX() + level.getRandom().nextInt(13) - 6;
        int z = village.getZ() + level.getRandom().nextInt(13) - 6;

        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

        KingdomSubjectEntity subject = ModEntities.KINGDOM_SUBJECT.get().create(level, EntitySpawnReason.STRUCTURE);
        if(subject == null){
            return;
        }

        subject.setPos(x + 0.5, y, z + 0.5);
        subject.finalizeSpawn(level, level.getCurrentDifficultyAt(subject.blockPosition()), EntitySpawnReason.STRUCTURE, null);

        subject.setKingdom(kingdom);
        subject.setJob(job);
        subject.setHome(new BlockPos(village.getX(), y, village.getZ()));
        subject.setVillage(village);

        level.addFreshEntity(subject);
    }

    private static void regrowVillages(ServerLevel level, KingdomSavedData data){
        for(BlockPos village : data.getAllVillages()){
            Kingdom owner = data.getVillageOwner(village);
            if(owner == null || !data.isVillagePopulated(village)){
                continue;
            }
            if(!level.isPositionEntityTicking(village)){
                continue;
            }
            if(data.getHappiness(village) < REGROWTH_MIN_HAPPINESS){
                continue;
            }
            AABB area = new AABB(village).inflate(VILLAGE_RADIUS, 16, VILLAGE_RADIUS);
            int people = level.getEntitiesOfClass(KingdomSubjectEntity.class, area,
                    subject -> subject.isAlive() && (subject.getVillage() == null || village.equals(subject.getVillage()))).size();
            if(people >= SUBJECTS_PER_VILLAGE){
                continue;
            }
            if(isUnderAttack(level, data, village, owner, area)){
                continue;
            }
            if(level.getRandom().nextInt(REGROW_CHANCE) != 0){
                continue;
            }
            spawnSubject(level, village, owner, SubjectJob.random(level.getRandom()));
        }
    }

    private static boolean isUnderAttack(ServerLevel level, KingdomSavedData data, BlockPos village, Kingdom owner, AABB area){
        return !level.getEntitiesOfClass(KingdomSoldierEntity.class, area,
                soldier -> soldier.isAlive()
                        && !(soldier instanceof KingdomSubjectEntity)
                        && data.isAtWar(soldier.getKingdom(), owner)).isEmpty();
    }

    private static void seatRulers(ServerLevel level, KingdomSavedData data){
        for(Kingdom kingdom : Kingdom.values()){
            BlockPos throne = data.getCapital(kingdom);
            if(throne == null || !KingdomSavedData.NPC_RULER.equals(data.getRuler(kingdom))){
                continue;
            }

            if (!level.hasChunksAt(throne.getX() - 64, throne.getZ() - 64, throne.getX() + 64, throne.getZ() + 64)
                    || !level.isPositionEntityTicking(throne)) {
                continue;
            }

            AABB area = new AABB(throne).inflate(64, 32, 64);
            List<KingdomRulerEntity> rulers = level.getEntitiesOfClass(KingdomRulerEntity.class, area,
                    ruler -> ruler.isAlive() && ruler.getKingdom() == kingdom);

            if(rulers.isEmpty()){
                spawnUnit(level, ModEntities.KINGDOM_RULER.get(), kingdom,
                        throne.getX() + 0.5, throne.getY() + 0.5, throne.getZ() + 0.5);
            }
            else{
                for(int i = 1; i < rulers.size(); i++){
                    rulers.get(i).discard();
                }
            }
        }
    }

    public static BlockPos findStandingSpot(ServerLevel level, BlockPos around, int spread){
        RandomSource random = level.getRandom();
        // Try up to 10 random spots nearby
        for(int i = 0; i < 10; i++){
            int x = around.getX() + random.nextInt(spread * 2 + 1) - spread;
            int z = around.getZ() + random.nextInt(spread * 2 + 1) - spread;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos feet = new BlockPos(x, y, z);
            if(isFree(level, feet) && isFree(level, feet.above())){
                return feet;
            }
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, around.getX(), around.getZ());
        BlockPos feet = new BlockPos(around.getX(), y, around.getZ());
        for(BlockPos pos : List.of(feet, feet.above())){
            if(level.getBlockState(pos).is(BlockTags.LEAVES)){
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        return feet;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos){
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}

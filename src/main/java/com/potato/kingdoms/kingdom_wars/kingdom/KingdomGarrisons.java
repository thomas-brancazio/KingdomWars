package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class and entities
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
import com.potato.kingdoms.kingdom_wars.entity.KingdomArcherEntity;
import com.potato.kingdoms.kingdom_wars.entity.KingdomSoldierEntity;
import com.potato.kingdoms.kingdom_wars.entity.ModEntities;
// Minecraft
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

@EventBusSubscriber(modid = Kingdom_wars.MODID)
public class KingdomGarrisons {
    private static final int[][] GUARD_SPOTS = {{12, 0}, {-12, 0}, {0, 12}, {0, -12}, {12, 12}, {-12, -12}};
    private static final int[][] WALL_SPOTS = {{-18, -10}, {18, 10}, {-10, 18}, {10, -18}};
    public static final int MAX_SOLDIERS = 6;
    public static final int MAX_ARCHERS = 4;
    private static final int GUARD_COST = 5;
    private static final int HIRES_PER_DAY = 3;
    private static final double HOUSEHOLD_DEFENSE = 2.0;

    public static Garrison fullGarrison(){
        return new Garrison(MAX_SOLDIERS, MAX_ARCHERS);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 100 != 0){
            return;
        }
        KingdomSavedData data = KingdomSavedData.get(level);
        for(Kingdom kingdom : Kingdom.realms()){
            BlockPos throne = data.getCapital(kingdom);
            Garrison garrison = data.getGarrison(kingdom);
            if(throne == null || garrison == null){
                continue;
            }
            if(!level.hasChunksAt(throne.getX() - 32, throne.getZ() - 32, throne.getX() + 32, throne.getZ() + 32)
                    || !level.isPositionEntityTicking(throne)){
                continue;
            }
            postGuards(level, kingdom, throne, garrison);
        }
    }

    private static void postGuards(ServerLevel level, Kingdom kingdom, BlockPos throne, Garrison garrison){
        AABB castle = new AABB(throne).inflate(48, 24, 48);
        List<KingdomSoldierEntity> swordsmen = new ArrayList<>();
        List<KingdomSoldierEntity> archers = new ArrayList<>();
        for(KingdomSoldierEntity guard : level.getEntitiesOfClass(KingdomSoldierEntity.class, castle,
                soldier -> soldier.isAlive() && soldier.isGuardOf(kingdom))){
            if(guard instanceof KingdomArcherEntity){
                archers.add(guard);
            }
            else{
                swordsmen.add(guard);
            }
        }
        int groundY = throne.getY() - 1; //the courtyard
        int wallY = throne.getY() + 9; //the wall walkways
        match(level, kingdom, throne, swordsmen, garrison.soldiers(), ModEntities.KINGDOM_SOLDIER.get(), GUARD_SPOTS, groundY);
        match(level, kingdom, throne, archers, garrison.archers(), ModEntities.KINGDOM_ARCHER.get(), WALL_SPOTS, wallY);
    }

    private static void match(ServerLevel level, Kingdom kingdom, BlockPos throne, List<KingdomSoldierEntity> present,
                              int wanted, EntityType<? extends KingdomSoldierEntity> type, int[][] spots, int y){
        for(int i = wanted; i < present.size(); i++){
            present.get(i).discard();
        }

        for(int i = present.size(); i < wanted; i++){
            int[] spot = spots[i % spots.length];
            KingdomSoldierEntity guard = CastleKingdoms.spawnUnit(level, type, kingdom,
                    throne.getX() + spot[0] + 0.5, y, throne.getZ() + spot[1] + 0.5);
            if(guard != null){
                guard.joinGarrison(kingdom);
            }
        }
    }

    public static void hireGuards(ServerLevel level, KingdomSavedData data){
        for(Kingdom kingdom : Kingdom.realms()){
            if(data.getCapital(kingdom) == null){
                continue;
            }
            if(KingdomWarfare.isUnderAttack(level, data, kingdom, data.getCapital(kingdom),
                    KingdomWarfare.CASTLE_THREAT_RADIUS)){
                continue;
            }
            Garrison garrison = data.getGarrison(kingdom);
            if(garrison == null){
                garrison = Garrison.EMPTY;
            }
            int soldiers = garrison.soldiers();
            int archers = garrison.archers();
            int hired = 0;
            while(hired < HIRES_PER_DAY && (soldiers < MAX_SOLDIERS || archers < MAX_ARCHERS)
                    && data.trySpendGold(kingdom, GUARD_COST)){
                if(soldiers < MAX_SOLDIERS){
                    soldiers++;
                }
                else{
                    archers++;
                }
                hired++;
            }
            data.setGarrison(kingdom, garrison.withTroops(soldiers, archers));
        }
    }

    public static double capitalDefense(KingdomSavedData data, Kingdom kingdom){
        Garrison garrison = data.getGarrison(kingdom);
        double guards = (garrison == null) ? 0 : garrison.strength();
        return guards * KingdomUpgrades.power(data, kingdom) * KingdomUpgrades.wallBonus(data, kingdom)
                + HOUSEHOLD_DEFENSE;
    }
}

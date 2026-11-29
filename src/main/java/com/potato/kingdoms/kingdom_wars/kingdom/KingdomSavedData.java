package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class, for the mod ID
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Mojang's Codec system: recipes for saving and loading data
import com.mojang.serialization.Codec;
// A codec builder for objects with several named fields
import com.mojang.serialization.codecs.RecordCodecBuilder;
// Minecraft: a block position (x, y, z)
import net.minecraft.core.BlockPos;
// Minecraft: a "namespace:path" name
import net.minecraft.resources.Identifier;
// Minecraft: the server-side world
import net.minecraft.server.level.ServerLevel;
// Minecraft: the base class for data saved with the world
import net.minecraft.world.level.saveddata.SavedData;
// Minecraft: describes our saved data
import net.minecraft.world.level.saveddata.SavedDataType;
// Java collections
import java.util.*;

public class KingdomSavedData extends SavedData{
    public static final int TERRITORY_RADIUS = 400;

    private static final Codec<KingdomSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, BlockPos.CODEC)
                    .optionalFieldOf("capitals", Map.of())
                    .forGetter(data -> data.capitals),
            Codec.STRING.listOf()
                    .optionalFieldOf("wars", List.of())
                    .forGetter(data -> new ArrayList<>(data.wars)),
            Codec.LONG.listOf()
                    .optionalFieldOf("castles", List.of())
                    .forGetter(data -> new ArrayList<>(data.castles)),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("villages", Map.of())
                    .forGetter(data -> data.villages),
            Codec.LONG.listOf()
                    .optionalFieldOf("populated", List.of())
                    .forGetter(data -> new ArrayList<>(data.populated)),
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("treasury", Map.of())
                    .forGetter(data -> data.treasury),
            Codec.LONG
                    .optionalFieldOf("last_tax_day", 0L)
                    .forGetter(data -> data.lastTaxDay),
            WarParty.CODEC.listOf()
                    .optionalFieldOf("armies", List.of())
                    .forGetter(data -> new ArrayList<>(data.armies.values())),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("rulers", Map.of())
                    .forGetter(data -> data.rulers),
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("happiness", Map.of())
                    .forGetter(data -> data.happiness),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("taxes", Map.of())
                    .forGetter(data -> data.taxes),
            Codec.unboundedMap(Codec.STRING, Garrison.CODEC)
                    .optionalFieldOf("garrisons", Map.of())
                    .forGetter(data -> data.garrisons),
            Camp.CODEC.listOf()
                    .optionalFieldOf("camps", List.of())
                    .forGetter(data -> new ArrayList<>(data.camps.values())),
            Ruin.CODEC.listOf()
                    .optionalFieldOf("ruins", List.of())
                    .forGetter(data -> new ArrayList<>(data.ruins)),
            Codec.unboundedMap(Codec.STRING, ActiveEvent.CODEC)
                    .optionalFieldOf("events", Map.of())
                    .forGetter(data -> data.events),
            Codec.unboundedMap(Codec.STRING, UpgradeState.CODEC)
                    .optionalFieldOf("upgrade_levels", Map.of())
                    .forGetter(data -> data.upgrades)
    ).apply(instance, KingdomSavedData::new));

    public static final SavedDataType<KingdomSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Kingdom_wars.MODID, "kingdoms"),
            KingdomSavedData::new,
            CODEC,
            null);

    private final Map<String, BlockPos> capitals;
    private final Set<String> wars;
    private final Set<Long> castles;
    private final Map<String, String> villages;
    private final Set<Long> populated;
    private final Map<String, Integer> treasury;
    private long lastTaxDay;
    private final Map<String, WarParty> armies;
    private final Map<String, String> rulers;
    private final Map<String, Integer> happiness;
    private final Map<String, String> taxes;
    private final Map<String, Garrison> garrisons;
    private final Map<Long, Camp> camps;
    private final List<Ruin> ruins;
    private final Map<String, ActiveEvent> events;
    private final Map<String, UpgradeState> upgrades;

    public KingdomSavedData(){
        this.capitals = new HashMap<>();
        this.wars = new HashSet<>();
        this.castles = new HashSet<>();
        this.villages = new HashMap<>();
        this.populated = new HashSet<>();
        this.treasury = new HashMap<>();
        this.lastTaxDay = 0L;
        this.armies = new LinkedHashMap<>();
        this.rulers = new HashMap<>();
        this.happiness = new HashMap<>();
        this.taxes = new HashMap<>();
        this.garrisons = new HashMap<>();
        this.camps = new HashMap<>();
        this.ruins = new ArrayList<>();
        this.events = new HashMap<>();
        this.upgrades = new HashMap<>();
    }

    private KingdomSavedData(Map<String, BlockPos> loadedCapitals, List<String> loadedWars,
                             List<Long> loadedCastles,Map<String, String> loadedVillages,
                             List<Long> loadedPopulated, Map<String, Integer> loadedTreasury,
                             long loadedLastTaxDay, List<WarParty> loadedArmies,
                             Map<String, String> loadedRulers, Map<String, Integer> loadedHappiness,
                             Map<String, String> loadedTaxes, Map<String, Garrison> loadedGarrisons,
                             List<Camp> loadedCamps, List<Ruin> loadedRuins, Map<String, ActiveEvent> loadedEvents,
                             Map<String, UpgradeState> loadedUpgrades){
        this.capitals = new HashMap<>(loadedCapitals);
        this.wars = new HashSet<>(loadedWars);
        this.castles = new HashSet<>(loadedCastles);
        this.villages = new HashMap<>(loadedVillages);
        this.populated = new HashSet<>(loadedPopulated);
        this.treasury = new HashMap<>(loadedTreasury);
        this.lastTaxDay = loadedLastTaxDay;
        this.armies = new LinkedHashMap<>();
        for(WarParty party : loadedArmies){
            this.armies.put(party.id(), party);
        }
        this.rulers = new HashMap<>(loadedRulers);
        this.happiness = new HashMap<>(loadedHappiness);
        this.taxes = new HashMap<>(loadedTaxes);
        this.garrisons = new HashMap<>(loadedGarrisons);
        this.camps = new LinkedHashMap<>();
        for(Camp camp : loadedCamps){
            this.camps.put(camp.pos(), camp);
        }
        this.ruins = new ArrayList<>(loadedRuins);
        this.events = new HashMap<>(loadedEvents);
        this.upgrades = new HashMap<>(loadedUpgrades);
    }

    public static KingdomSavedData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void setCapital(Kingdom kingdom, BlockPos position){
        this.capitals.put(kingdom.name(), position.immutable());
        this.setDirty();
    }

    public BlockPos getCapital(Kingdom kingdom){
        return this.capitals.get(kingdom.name());
    }

    public Kingdom findKingdomAt(BlockPos position){
        Kingdom closestKingdom = null;

        double closestDistance = (double) TERRITORY_RADIUS * TERRITORY_RADIUS;

        for(Kingdom kingdom : Kingdom.values()){
            BlockPos capital = this.getCapital(kingdom);
            if(capital == null){
                continue;
            }

            double distance = capital.distSqr(position);

            if(distance < closestDistance) {
                closestKingdom = kingdom;
                closestDistance = distance;
            }
        }

        return closestKingdom;
    }

    public List<Kingdom> getKingdomWithoutCapital(){
        List<Kingdom> homeless = new ArrayList<>();

        for(Kingdom kingdom: Kingdom.realms()){
            if(this.getCapital(kingdom) == null){
                homeless.add(kingdom);
            }
        }

        return homeless;
    }

    //=== Wars ===
    private static String warKey(Kingdom first, Kingdom second){
        if(first.ordinal() < second.ordinal()){
            return first.name() + ":" + second.name();
        }
        return second.name() + ":" + first.name();
    }

    public boolean isAtWar(Kingdom first, Kingdom second){
        if(first == second){
            return false;
        }

        if(first.isRebels() || second.isRebels()){
            return true;
        }
        return this.wars.contains(warKey(first, second));
    }

    public boolean declareWar(Kingdom first, Kingdom second){
        if(first == second){
            return false;
        }

        boolean isNewWar = this.wars.add(warKey(first, second));

        if(isNewWar){
            this.setDirty();
        }

        return isNewWar;
    }

    public boolean makePeace(Kingdom first, Kingdom second){
        boolean wasAtWar = this.wars.remove(warKey(first, second));

        if(wasAtWar){
            this.setDirty();
        }

        return wasAtWar;
    }

    //=====CASTLE======

    public boolean isCastleClaimed(BlockPos center){
        return this.castles.contains(center.asLong());
    }

    public void markCastleClaimed(BlockPos center){
        if(this.castles.add(center.asLong())){
            this.setDirty();
        }
    }

    //======VILLAGES======
    private static String villageKey(BlockPos center){
        return Long.toString(center.asLong());
    }

    public boolean hasVillage(BlockPos center){
        return this.villages.containsKey(villageKey(center));
    }

    public void addVillage(BlockPos center, Kingdom owner){
        this.villages.put(villageKey(center), owner == null ? "" : owner.name());
        this.setDirty();
    }

    public List<BlockPos> getVillagesOf(Kingdom kingdom){
        List<BlockPos> owned = new ArrayList<>();

        for(Map.Entry<String, String> entry : this.villages.entrySet()){
            if(entry.getValue().equals(kingdom.name())){
                owned.add(BlockPos.of(Long.parseLong(entry.getKey())));
            }
        }

        return owned;
    }

    public int claimVillagesNear(Kingdom kingdom, BlockPos capital){
        int claimed = 0;

        double maxDistance = (double) TERRITORY_RADIUS * TERRITORY_RADIUS;
        for(Map.Entry<String, String> entry : this.villages.entrySet()){
            if(!entry.getValue().isEmpty()){
                continue;
            }

            BlockPos center = BlockPos.of(Long.parseLong(entry.getKey()));

            if(center.distSqr(capital) <= maxDistance){
                entry.setValue(kingdom.name());
                claimed++;
            }
        }
        if(claimed > 0){
            this.setDirty();
        }

        return claimed;
    }

    public Map<BlockPos, Kingdom> getVillagesToPopulate(){
        Map<BlockPos, Kingdom> result = new HashMap<>();
        for(Map.Entry<String, String> entry : this.villages.entrySet()){
            if(entry.getValue().isEmpty()){
                continue;
            }
            long packed = Long.parseLong(entry.getKey());

            if(this.populated.contains(packed)){
                continue;
            }

            result.put(BlockPos.of(packed), Kingdom.fromName(entry.getValue()));
        }
        return result;
    }

    public void markVillagePopulated(BlockPos center){
        if(this.populated.add(center.asLong())){
            this.setDirty();
        }
    }

    public Kingdom getVillageOwner(BlockPos center){
        String owner = this.villages.get(villageKey(center));
        return (owner == null || owner.isEmpty() ? null : Kingdom.fromName(owner));
    }

    public void setVillageOwner(BlockPos center, Kingdom owner){
        if(!this.villages.containsKey(villageKey(center))){
            return;
        }
        this.villages.put(villageKey(center), owner == null ? "" : owner.name());
        this.setDirty();
    }

    public List<BlockPos> getAllVillages(){
        List<BlockPos> all = new ArrayList<>();
        for(String key : this.villages.keySet()){
            all.add(BlockPos.of(Long.parseLong(key)));
        }
        return all;
    }

    public Kingdom getCapitalOwner(BlockPos position){
        for(Kingdom kingdom : Kingdom.values()){
            if(position.equals(this.getCapital(kingdom))){
                return kingdom;
            }
        }
        return null;
    }

    public boolean isVillagePopulated(BlockPos center){
        return this.populated.contains(center.asLong());
    }

    //=====TREASURY=====

    public int getGold(Kingdom kingdom){
        return this.treasury.getOrDefault(kingdom.name(), 0);
    }

    public void addGold(Kingdom kingdom, int amount){
        this.treasury.put(kingdom.name(), this.getGold(kingdom) + amount);
        this.setDirty();
    }

    public boolean trySpendGold(Kingdom kingdom, int amount){
        if(this.getGold(kingdom) < amount){
            return false;
        }

        this.treasury.put(kingdom.name(), this.getGold(kingdom) - amount);
        this.setDirty();
        return true;
    }

    public long getLastTaxDay(){
        return this.lastTaxDay;
    }

    public void setLastTaxDay(long day){
        this.lastTaxDay = day;
        this.setDirty();
    }

    //======ARMIES=======

    public List<WarParty> getArmies(){
        return new ArrayList<>(this.armies.values());
    }

    public WarParty getArmy(String id){
        return this.armies.get(id);
    }

    public void updateArmy(WarParty party){
        this.armies.put(party.id(), party);
        this.setDirty();
    }

    public void removeArmy(String id){
        if(this.armies.remove(id) != null){
            this.setDirty();
        }
    }

    public int countArmiesOf(Kingdom kingdom){
        int count = 0;
        for(WarParty party : this.armies.values()){
            if(party.owner().equals(kingdom.name())){
                count++;
            }
        }

        return count;
    }

    public List<Kingdom> getEnemiesOf(Kingdom kingdom){
        List<Kingdom> enemies = new ArrayList<>();

        for(Kingdom other : Kingdom.values()){
            if(other != kingdom && this.isAtWar(kingdom, other) && this.getCapital(other) != null){
                enemies.add(other);
            }
        }

        return enemies;
    }

    // ===== RULERS =====

    public static final String NPC_RULER = "npc";

    public String getRuler(Kingdom kingdom){
        String fallback = this.capitals.containsKey(kingdom.name()) ? NPC_RULER : "";
        return this.rulers.getOrDefault(kingdom.name(), fallback);
    }

    public void setRuler(Kingdom kingdom, String ruler){
        this.rulers.put(kingdom.name(), ruler);
        this.setDirty();
    }

    public boolean isThroneEmpty(Kingdom kingdom){
        return this.getRuler(kingdom).isEmpty();
    }

    public UUID getPlayerRuler(Kingdom kingdom){
        String ruler = this.getRuler(kingdom);
        if(ruler.isEmpty() || ruler.equals(NPC_RULER)){
            return null;
        }
        return UUID.fromString(ruler);
    }

    public void vacateIfRuler(Kingdom kingdom, UUID player){
        if(player.equals(this.getPlayerRuler(kingdom))){
            this.setRuler(kingdom, "");
        }
    }

    public void removeCapital(Kingdom kingdom){
        this.capitals.remove(kingdom.name());
        this.rulers.put(kingdom.name(), "");
        this.garrisons.remove(kingdom.name());
        for(Camp camp : this.getCampsOf(kingdom)){
            this.addRuin(camp, false);
        }
        this.camps.values().removeIf(camp -> camp.owner().equals(kingdom.name()));
        this.upgrades.keySet().removeIf(key -> key.startsWith(kingdom.name() + ":"));
        this.setDirty();
    }

    public void makePeaceWithAll(Kingdom kingdom){
        String name = kingdom.name();
        if(this.wars.removeIf(war -> war.startsWith(name + ":") || war.endsWith(":" + name))){
            this.setDirty();
        }
    }

    // ===== HAPPINESS =====
    public static final int DEFAULT_HAPPINESS = 60;

    public int getHappiness(BlockPos village){
        return this.happiness.getOrDefault(villageKey(village), DEFAULT_HAPPINESS);
    }

    public void setHappiness(BlockPos village, int value){
        this.happiness.put(villageKey(village), Math.clamp(value, 0, 100));
        this.setDirty();
    }

    public void changeHappiness(BlockPos village, int amount){
        this.setHappiness(village, this.getHappiness(village) + amount);
    }

    public void changeKingdomHappiness(Kingdom kingdom, int amount){
        for(BlockPos village : this.getVillagesOf(kingdom)){
            this.changeHappiness(village, amount);
        }
    }

    // ===== TAXES =====

    public TaxLevel getTaxLevel(Kingdom kingdom){
        return TaxLevel.fromName(this.taxes.getOrDefault(kingdom.name(), "NORMAL"));
    }

    public void setTaxLevel(Kingdom kingdom, TaxLevel level){
        this.taxes.put(kingdom.name(), level.name());
        this.setDirty();
    }

    // ===== REBELS =====

    public List<BlockPos> getRebelVillagesNear(Kingdom kingdom){
        List<BlockPos> result = new ArrayList<>();
        BlockPos capital = this.getCapital(kingdom);
        if(capital == null){
            return result;
        }
        double maxDistance = (double) TERRITORY_RADIUS * TERRITORY_RADIUS;
        for(BlockPos village : this.getVillagesOf(Kingdom.REBELS)){
            if(village.distSqr(capital) <= maxDistance){
                result.add(village);
            }
        }
        return result;
    }

    public BlockPos findNearestVillage(BlockPos position, double range){
        BlockPos nearest = null;
        double best = range * range;
        for(BlockPos village : this.getAllVillages()){
            double distance = village.distSqr(position);
            if(distance < best){
                best = distance;
                nearest = village;
            }
        }
        return nearest;
    }

    // ===== GARRISONS =====

    public Garrison getGarrison(Kingdom kingdom){
        return this.garrisons.get(kingdom.name());
    }

    public void setGarrison(Kingdom kingdom, Garrison garrison){
        this.garrisons.put(kingdom.name(), garrison);
        this.setDirty();
    }

    // ===== CAMPS =====

    public Camp getCamp(long pos){
        return this.camps.get(pos);
    }

    public List<Camp> getCamps(){
        return new ArrayList<>(this.camps.values());
    }

    public List<Camp> getCampsOf(Kingdom kingdom){
        List<Camp> owned = new ArrayList<>();
        for(Camp camp : this.camps.values()){
            if(camp.owner().equals(kingdom.name())){
                owned.add(camp);
            }
        }
        return owned;
    }

    public void updateCamp(Camp camp){
        this.camps.put(camp.pos(), camp);
        this.setDirty();
    }

    public void removeCamp(Camp camp){
        if(this.camps.remove(camp.pos()) != null){
            this.setDirty();
        }
    }

    // ===== RUINS =====

    public List<Ruin> getRuins(){
        return new ArrayList<>(this.ruins);
    }

    public void addRuin(Camp camp, boolean burned){
        if(camp.built()){
            this.ruins.add(new Ruin(camp.pos(), burned));
            this.setDirty();
        }
    }

    public void removeRuin(Ruin ruin){
        if(this.ruins.remove(ruin)){
            this.setDirty();
        }
    }

    // ===== LOCAL EVENTS =====

    public ActiveEvent getEvent(BlockPos village){
        return this.events.get(villageKey(village));
    }

    public void setEvent(BlockPos village, ActiveEvent event){
        if(event == null){
            this.events.remove(villageKey(village));
        }
        else{
            this.events.put(villageKey(village), event);
        }
        this.setDirty();
    }

    // ===== UPGRADES =====

    private static String upgradeKey(Kingdom kingdom, Upgrade upgrade){
        return kingdom.name() + ":" + upgrade.name();
    }

    private UpgradeState getUpgrade(Kingdom kingdom, Upgrade upgrade){
        return this.upgrades.getOrDefault(upgradeKey(kingdom, upgrade), UpgradeState.NONE);
    }

    public int getUpgradeLevel(Kingdom kingdom, Upgrade upgrade){
        return this.getUpgrade(kingdom, upgrade).level();
    }

    public void setUpgradeLevel(Kingdom kingdom, Upgrade upgrade, int level){
        UpgradeState state = this.getUpgrade(kingdom, upgrade).withLevel(Math.clamp(level, 0, Upgrade.MAX_LEVEL));
        this.upgrades.put(upgradeKey(kingdom, upgrade), state);
        this.setDirty();
    }

    public int getUpgradeBuilt(Kingdom kingdom, Upgrade upgrade){
        return this.getUpgrade(kingdom, upgrade).built();
    }

    public void setUpgradeBuilt(Kingdom kingdom, Upgrade upgrade, int built){
        UpgradeState state = this.getUpgrade(kingdom, upgrade).withBuilt(built);
        this.upgrades.put(upgradeKey(kingdom, upgrade), state);
        this.setDirty();
    }

    public BlockPos getUpgradeSite(Kingdom kingdom, Upgrade upgrade){
        long site = this.getUpgrade(kingdom, upgrade).site();
        return site == 0 ? null : BlockPos.of(site);
    }

    public void setUpgradeSite(Kingdom kingdom, Upgrade upgrade, BlockPos site){
        UpgradeState state = this.getUpgrade(kingdom, upgrade).withSite(site == null ? 0L : site.asLong());
        this.upgrades.put(upgradeKey(kingdom, upgrade), state);
        this.setDirty();
    }

}

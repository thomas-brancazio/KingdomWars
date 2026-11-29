package com.potato.kingdoms.kingdom_wars.kingdom;

// Our main class, for the mod ID
import com.potato.kingdoms.kingdom_wars.Kingdom_wars;
// Mojang's Codec system, for saving the data
import com.mojang.serialization.Codec;
// Minecraft: the player
import net.minecraft.world.entity.player.Player;
// NeoForge: the event bus we register with
import net.neoforged.bus.api.IEventBus;
// NeoForge: describes a type of attached data
import net.neoforged.neoforge.attachment.AttachmentType;
// NeoForge: the registry of all attachment types
import net.neoforged.neoforge.registries.NeoForgeRegistries;
// NeoForge: our registration helper (same as for items and entities)
import net.neoforged.neoforge.registries.DeferredRegister;
// Java: "something that can give you a value later"
import java.util.function.Supplier;

public class PlayerKingdoms {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Kingdom_wars.MODID);

    public static final Supplier<AttachmentType<String>> PLAYER_KINGDOM = ATTACHMENT_TYPES.register(
            "player_kingdom",
            () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING.fieldOf("kingdom"))
                    .copyOnDeath()
                    .build());


    public static void register(IEventBus eventBus){
        ATTACHMENT_TYPES.register(eventBus);
    }

    public static Kingdom getKingdom(Player player){
        String name = player.getData(PLAYER_KINGDOM);

        if(name.isEmpty()){
            return null;
        }

        return Kingdom.fromName(name);
    }

    public static void setKingdom(Player player, Kingdom kingdom){
        player.setData(PLAYER_KINGDOM, kingdom == null ? "" : kingdom.name());
    }
}

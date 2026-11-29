package com.potato.kingdoms.kingdom_wars.kingdom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record ActiveEvent(String event, int daysLeft) {
    public static final Codec<ActiveEvent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("event").forGetter(ActiveEvent::event),
            Codec.INT.fieldOf("days_left").forGetter(ActiveEvent::daysLeft)
    ).apply(instance, ActiveEvent::new));

    public LocalEvent type(){
        return LocalEvent.valueOf(this.event);
    }

    public ActiveEvent nextDay(){
        return new ActiveEvent(this.event, this.daysLeft - 1);
    }
}

package com.blockdrones;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LaserSounds {
    static final DeferredRegister<SoundEvent> EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, Blockdrones.MOD_ID);
    static final DeferredHolder<SoundEvent, SoundEvent> HARVEST = sound("laser.harvest");
    static final DeferredHolder<SoundEvent, SoundEvent> STANDARD = sound("laser.standard");
    static final DeferredHolder<SoundEvent, SoundEvent> RAPID = sound("laser.rapid");
    static final DeferredHolder<SoundEvent, SoundEvent> CLUSTER = sound("laser.cluster");
    static final DeferredHolder<SoundEvent, SoundEvent> CANNON = sound("laser.cannon");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE = sound("laser.charge");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return EVENTS.register(name, SoundEvent::createVariableRangeEvent);
    }

    static void fire(DroneEntity drone, LaserEmitter.Mode mode) {
        var sound = switch (mode) {
            case HARVEST -> HARVEST;
            case STANDARD -> STANDARD;
            case RAPID -> RAPID;
            case CLUSTER, RING -> CLUSTER;
            case CANNON -> CANNON;
        };
        float pitch = mode == LaserEmitter.Mode.CANNON ? 1 : 0.94F + drone.getRandom().nextFloat() * 0.12F;
        drone.playSound(sound.get(), mode == LaserEmitter.Mode.CLUSTER || mode == LaserEmitter.Mode.RING ? 0.55F : 0.9F, pitch);
    }
}

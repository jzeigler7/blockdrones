package com.blockdrones.client;

import java.util.Map;
import java.util.WeakHashMap;

import com.blockdrones.Blockdrones;
import com.blockdrones.DroneEntity;
import com.blockdrones.LaserSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class CannonWhistle extends AbstractTickableSoundInstance {
    private static final Map<DroneEntity, Long> PLAYING = new WeakHashMap<>();
    private final DroneEntity drone;
    private final long end;

    private CannonWhistle(DroneEntity drone) {
        super(LaserSounds.CHARGE.get(), drone.getSoundSource(), SoundInstance.createUnseededRandom());
        this.drone = drone;
        end = drone.chargeEnd();
        looping = true;
        tick();
    }

    @SubscribeEvent
    static void listen(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof DroneEntity drone) || !drone.level().isClientSide()) return;
        if (drone.chargeEnd() == 0 || !drone.isAlive() || drone.isSilent()) {
            PLAYING.remove(drone);
        } else if (PLAYING.getOrDefault(drone, 0L) != drone.chargeEnd()) {
            PLAYING.put(drone, drone.chargeEnd());
            Minecraft.getInstance().getSoundManager().play(new CannonWhistle(drone));
        }
    }

    @Override
    public void tick() {
        if (drone.isRemoved() || !drone.isAlive() || drone.isSilent() || drone.chargeEnd() != end) {
            stop();
            return;
        }
        x = drone.getX();
        y = drone.getEyeY();
        z = drone.getZ();
        float charge = drone.chargeProgress();
        pitch = 0.52F + 1.18F * charge * charge;
        volume = 0.18F + 0.52F * charge;
    }
}

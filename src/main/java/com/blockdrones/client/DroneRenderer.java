package com.blockdrones.client;

import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

import com.blockdrones.Blockdrones;
import com.blockdrones.DroneEntity;
import com.blockdrones.DroneLight;
import com.blockdrones.TripodMinecart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class DroneRenderer extends LivingEntityRenderer<DroneEntity, DroneRenderer.State, EntityModel<DroneRenderer.State>> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "textures/entity/drone.png");
    private static final Identifier LIGHTS =
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "textures/entity/drone_lights.png");
    private static final Identifier ARMORED_LIGHTS =
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "textures/entity/drone_armored_lights.png");
    private static final Function<Identifier, Identifier> SHELLS =
            Util.memoize(id -> id.withPath("textures/entity/" + id.getPath() + ".png"));
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "drone"), "main");

    // Bridge the first frames of vanilla position interpolation using the actual
    // collision-limited movement that came with this beam. Never move the client hitbox.
    private record Launch(Vec3 offset, int tick) {}
    private static final WeakHashMap<DroneEntity, Launch> LAUNCHES = new WeakHashMap<>();

    static void launch(DroneEntity drone, Vec3 kick) {
        LAUNCHES.put(drone, new Launch(kick.scale(0.45), drone.tickCount));
    }

    @Override
    public Vec3 getRenderOffset(State state) {
        return super.getRenderOffset(state).add(state.launch);
    }

    static final class State extends LivingEntityRenderState {
        Identifier texture = TEXTURE;
        Identifier lights = LIGHTS;
        int tint;
        Vec3 launch = Vec3.ZERO;
        float charge;
        boolean docked;
        boolean centered;
        DroneLight health;
        DroneLight fuel;
        DroneLight space;
    }

    @SubscribeEvent
    static void registerLayer(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, () -> {
            var mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("chassis", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-8, 8, -8, 16, 16, 16), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("seat", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-5, 24, -5, 10, 2, 10), PartPose.ZERO);
            // One texel per lens. The four sockets are at columns 4, 6, 9 and 11 of the 16x16 face.
            mesh.getRoot().addOrReplaceChild("led", CubeListBuilder.create()
                    .texOffs(1, 1).addBox(-4, 20, -8.01F, 1, 1, 0, Set.of(Direction.NORTH)), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 32);
        });
    }

    @SubscribeEvent
    static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Blockdrones.DRONE.get(), DroneRenderer::new);
        event.registerEntityRenderer(Blockdrones.TRIPOD_MINECART.get(),
                context -> new MinecartRenderer(context, ModelLayers.MINECART));
    }

    private DroneRenderer(EntityRendererProvider.Context context) {
        this(context, context.bakeLayer(LAYER));
    }

    private DroneRenderer(EntityRendererProvider.Context context, ModelPart root) {
        super(context, new EntityModel<>(root.getChild("chassis")) {}, 0.5F);
        addLayer(new Seat(this, root.getChild("seat")));
        addLayer(new Lights(this, root.getChild("led")));
    }

    private static final class Seat extends RenderLayer<State, EntityModel<State>> {
        private static final Identifier IRON = Identifier.withDefaultNamespace("textures/block/iron_block.png");
        private final Model.Simple plate;

        Seat(DroneRenderer parent, ModelPart seat) {
            super(parent);
            plate = new Model.Simple(seat, RenderTypes::entitySolid);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
            if (state.docked) {
                collector.submitModel(plate, Unit.INSTANCE, pose, IRON, light, OverlayTexture.NO_OVERLAY, 0);
            }
        }
    }

    private static final class Lights extends RenderLayer<State, EntityModel<State>> {
        private final Model.Simple led;

        Lights(DroneRenderer parent, ModelPart lens) {
            super(parent);
            led = new Model.Simple(lens, RenderTypes::eyes);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
            if (state.isInvisible || state.fuel == DroneLight.OFF) {
                return;
            }
            collector.order(1).submitModel(getParentModel(), state, pose, RenderTypes.eyes(state.lights), light,
                    OverlayTexture.NO_OVERLAY, state.tint, null, 0);
            pose.pushPose();
            indicator(pose, collector, light, state.health);
            pose.translate(2F / 16, 0, 0);
            indicator(pose, collector, light, state.fuel);
            pose.translate(3F / 16, 0, 0);
            indicator(pose, collector, light, state.space);
            // Leave the fourth socket black until line-of-sight danger perception exists.
            pose.popPose();
        }

        private void indicator(PoseStack pose, SubmitNodeCollector collector, int light, DroneLight stage) {
            int color = switch (stage) {
                case BLUE -> 0xff76daff;
                case GREEN -> 0xff93ff78;
                case YELLOW -> 0xffffe648;
                case ORANGE -> 0xffff8c25;
                case RED -> 0xffff3737;
                case OFF -> 0xff000000;
            };
            collector.order(1).submitModel(led, Unit.INSTANCE, pose, RenderTypes.eyes(LIGHTS), light,
                    OverlayTexture.NO_OVERLAY, color, null, 0);
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DroneEntity drone, State state, float partialTicks) {
        super.extractRenderState(drone, state, partialTicks);
        var facing = drone.renderFacing(partialTicks);
        state.bodyRot = facing.y();
        state.xRot = facing.x();
        state.docked = drone.docked();
        state.charge = drone.chargeProgress();
        state.centered = drone.escaping() || drone.getVehicle() instanceof TripodMinecart;
        if (state.centered && (state.charge > 0 || state.bodyRot % 90 != 0 || state.xRot % 90 != 0)) {
            // Interpolating a turn sweeps the corners outside the unit hitbox.
            // Protect intermediate frames while the cart and its facing updates arrive.
            var box = drone.getBoundingBox().move(drone.getPosition(partialTicks).subtract(drone.position()));
            if (!drone.hasTurningRoom(box)) {
                state.charge = 0;
                state.bodyRot = DroneEntity.squareAngle(state.bodyRot);
                state.xRot = DroneEntity.squareAngle(state.xRot);
            }
        }
        var launch = LAUNCHES.get(drone);
        state.launch = Vec3.ZERO;
        if (launch != null) {
            float age = drone.tickCount - launch.tick() + partialTicks;
            if (age >= 4) LAUNCHES.remove(drone);
            else state.launch = launch.offset().scale(Math.min(1, (4 - age) / 3));
        }
        var shell = drone.shell();
        state.texture = shell == null ? TEXTURE : SHELLS.apply(shell);
        state.lights = shell == null ? LIGHTS : ARMORED_LIGHTS;
        state.tint = drone.ownerHue() < 0 ? 0xffffffff : Mth.hsvToArgb(drone.ownerHue() / 360F, 0.72F, 1, 255);
        state.health = drone.healthLight();
        state.fuel = drone.fuelLight();
        state.space = drone.spaceLight();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return state.texture;
    }

    @Override
    protected void setupRotations(State state, PoseStack pose, float bodyRot, float scale) {
        if (state.charge > 0) {
            // Shake the complete model without changing collision, flight or the server ray.
            double phase = state.ageInTicks;
            double amount = 0.006 + state.charge * state.charge * 0.026;
            pose.translate(amount * Math.sin(phase * 2.47), amount * Math.sin(phase * 2.91),
                    amount * Math.sin(phase * 2.17));
        }
        super.setupRotations(state, pose, bodyRot, scale);
        // Tight shafts and rail tunnels require a centered cube. Compensate for
        // LivingEntityRenderer's extra 0.001 translation in the model frame.
        float pivot = state.centered ? 0.5F : DroneEntity.LENS_HEIGHT;
        pose.translate(0, pivot, 0);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        pose.translate(0, state.centered ? -0.501F : -pivot, 0);
    }

    @Override
    protected boolean shouldShowName(DroneEntity drone, double distanceSquared) {
        return drone == entityRenderDispatcher.crosshairPickEntity && super.shouldShowName(drone, distanceSquared);
    }
}

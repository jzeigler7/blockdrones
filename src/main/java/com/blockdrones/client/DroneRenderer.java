package com.blockdrones.client;

import com.blockdrones.Blockdrones;
import com.blockdrones.DroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class DroneRenderer extends LivingEntityRenderer<DroneEntity, LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "textures/entity/drone.png");
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "drone"), "main");

    @SubscribeEvent
    static void registerLayer(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, () -> {
            var mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("chassis", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-8, 8, -8, 16, 16, 16), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 32);
        });
    }

    @SubscribeEvent
    static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Blockdrones.DRONE.get(), DroneRenderer::new);
    }

    private DroneRenderer(EntityRendererProvider.Context context) {
        super(context, new EntityModel<>(context.bakeLayer(LAYER)) {}, 0.5F);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void setupRotations(LivingEntityRenderState state, PoseStack pose, float bodyRot, float scale) {
        // Keep all six faces aligned to the collision box even after knockback.
        super.setupRotations(state, pose, Math.round(bodyRot / 90F) * 90F, scale);
    }

    @Override
    protected boolean shouldShowName(DroneEntity drone, double distanceSquared) {
        return drone == entityRenderDispatcher.crosshairPickEntity && super.shouldShowName(drone, distanceSquared);
    }
}

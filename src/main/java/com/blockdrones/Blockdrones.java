package com.blockdrones;

import java.util.List;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.dispenser.MinecartDispenseItemBehavior;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(Blockdrones.MOD_ID)
public final class Blockdrones {
    public static final String MOD_ID = "blockdrones";

    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    static final DeferredBlock<TripodBlock> TRIPOD = BLOCKS.registerBlock("tripod", TripodBlock::new,
            properties -> properties.noOcclusion().strength(2.5F, 6F).sound(SoundType.METAL));
    static final DeferredItem<BlockItem> TRIPOD_ITEM = ITEMS.registerSimpleBlockItem(TRIPOD);
    public static final DeferredHolder<EntityType<?>, EntityType<TripodMinecart>> TRIPOD_MINECART =
            ENTITIES.registerEntityType("tripod_minecart", TripodMinecart::new, MobCategory.MISC,
                    builder -> builder.noLootTable().sized(0.98F, 0.7F).clientTrackingRange(8));
    static final DeferredItem<MinecartItem> TRIPOD_MINECART_ITEM = ITEMS.registerItem("tripod_minecart",
            props -> new MinecartItem(TRIPOD_MINECART.get(), props.stacksTo(1)));
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WEAR =
            COMPONENTS.registerComponentType("module_wear", builder -> builder
                    .persistent(Codec.intRange(0, DroneModule.UNIT - 1)).networkSynchronized(ByteBufCodecs.VAR_INT));
    static final List<DeferredItem<DroneModule>> MODULES = DroneModule.register(ITEMS);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);
    static final DeferredItem<DronePlacer> PLACER = ITEMS.registerItem("drone_placer", DronePlacer::new);
    static final List<DeferredItem<DroneArmor>> ARMOR = List.of(
            armor("leather", ArmorMaterials.LEATHER, 20),
            armor("chainmail", ArmorMaterials.CHAINMAIL, 35),
            armor("copper", ArmorMaterials.COPPER, 45),
            armor("iron", ArmorMaterials.IRON, 60),
            armor("gold", ArmorMaterials.GOLD, 65),
            armor("diamond", ArmorMaterials.DIAMOND, 80),
            armor("netherite", ArmorMaterials.NETHERITE, 90));
    public static final DeferredHolder<MenuType<?>, MenuType<DroneMenu>> MENU = MENUS.register("drone",
            () -> IMenuTypeExtension.create((id, inventory, data) -> new DroneMenu(id, inventory, null)));
    static final DeferredHolder<AttachmentType<?>, AttachmentType<DroneRoster>> ROSTER =
            ATTACHMENTS.register("roster", () -> AttachmentType.builder(DroneRoster::new).build());
    static final DeferredHolder<AttachmentType<?>, AttachmentType<DroneBlasts>> BLASTS =
            ATTACHMENTS.register("blasts", () -> AttachmentType.builder(DroneBlasts::new).build());
    public static final DeferredHolder<EntityType<?>, EntityType<DroneEntity>> DRONE =
            ENTITIES.registerEntityType("drone", DroneEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.0F, 1.0F).eyeHeight(0.5F).noSummon());

    public Blockdrones(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        LaserSounds.EVENTS.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(LaserPackets::register);
        NeoForge.EVENT_BUS.addListener(Turret::observeDrops);
        NeoForge.EVENT_BUS.addListener(WallHistory::removed);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, WallHistory::replaced);
        NeoForge.EVENT_BUS.addListener(FollowAccess::tick);
        MENUS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(Blockdrones::registerAttributes);
        modBus.addListener(Blockdrones::creativeItems);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                DispenserBlock.registerBehavior(TRIPOD_MINECART_ITEM.get(), new MinecartDispenseItemBehavior(TRIPOD_MINECART.get()))));
        modBus.addListener(DroneRoster::register);
        modBus.addListener(FollowCommand::register);
        modBus.addListener(SquadCommand::register);
        modBus.addListener(ActionBar::register);
        NeoForge.EVENT_BUS.addListener(ActionBar::tick);
        NeoForge.EVENT_BUS.addListener(FollowCommand::syncCount);
        LogUtils.getLogger().info("Blockdrones initialized");
    }

    private static DeferredItem<DroneArmor> armor(String tier, ArmorMaterial material, int protection) {
        return ITEMS.registerItem(tier + "_drone_armor", properties -> new DroneArmor(properties, material, protection));
    }

    private static void creativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(PLACER.get());
            event.accept(TRIPOD_ITEM.get());
            event.accept(TRIPOD_MINECART_ITEM.get());
            MODULES.forEach(item -> event.accept(item.get()));
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            ARMOR.forEach(item -> event.accept(item.get()));
        }
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DRONE.get(), DroneEntity.createAttributes().build());
    }
}

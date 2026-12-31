package tallestred.ghostretries;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tallestred.ghostretries.client.render.GhostRenderer;
import tallestred.ghostretries.common.entities.Ghost;
import tallestred.ghostretries.config.Config;

import java.util.Set;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(GhostRetries.MODID)
@EventBusSubscriber(modid = GhostRetries.MODID)
public class GhostRetries {
    public static final String MODID = "ghost_retries";
    private static final ResourceKey<EntityType<?>> GHOST_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(GhostRetries.MODID, "ghost")
    );
    public static final DependentDeferredRegister.EntityRenderers ENTITY_RENDERERS = DependentDeferredRegister.createEntityRenderers(GhostRetries.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, GhostRetries.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<Ghost>> GHOST = ENTITIES.register("ghost", () -> EntityType.Builder.of(Ghost::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.90F)
                    .build(GHOST_KEY)
    );
    public static final DeferredHolder<EntityRendererProvider<?>, EntityRendererProvider<Ghost>> GHOST_RENDERER = ENTITY_RENDERERS.registerRenderer(GHOST, GhostRenderer::new);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    public static final Holder<SoundEvent> GHOST_DEATH = SOUNDS.register("entity.ghost.death", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MODID, "entity.ghost.death")));
    public static final Holder<SoundEvent> GHOST_HURT = SOUNDS.register("entity.ghost.hurt", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MODID, "entity.ghost.hurt")));
    public static final ResourceKey<Enchantment> PERSISTENCE = createResourceKey("persistence");

    public GhostRetries(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.LOCAL, Config.COMMON_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        ENTITIES.register(modEventBus);
        ENTITY_RENDERERS.register(modEventBus);
        SOUNDS.register(modEventBus);
    }

    @SubscribeEvent
    public static void playerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            Level level = player.level();
            DamageSource source = event.getSource();
            DamageType type = source.type();
            if ((player.getInventory().isEmpty() && player.totalExperience == 0) || level instanceof ServerLevel serverLevel && serverLevel.getGameRules().get(GameRules.KEEP_INVENTORY))
                return;
            Ghost ghost = GHOST.get().create(level, EntitySpawnReason.TRIGGERED);
            ghost.setExperienceFromPlayer(player.totalExperience);
            if (player instanceof ServerPlayer serverPlayer) {
                if (level instanceof ServerLevel serverLevel) {
                    if (source.is(DamageTypes.OUTSIDE_BORDER) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
                        ServerPlayer.RespawnConfig respawnConfig = serverPlayer.getRespawnConfig();
                        ServerLevel dimSpecific = serverLevel.getServer().getLevel(ServerPlayer.RespawnConfig.getDimensionOrDefault(respawnConfig));
                        ghost = GHOST.get().create(dimSpecific, EntitySpawnReason.TRIGGERED);
                        ghost.snapTo(respawnConfig.respawnData().pos(), 0, 0);
                        dimSpecific.addFreshEntity(ghost);
                    } else {
                        ghost.copyPosition(player);
                        level.addFreshEntity(ghost);
                    }
                }
            }
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (player.getItemBySlot(slot).getEnchantmentLevel(getEnchant(PERSISTENCE, player.registryAccess())) <= 0) {
                    ghost.setItemSlot(slot, player.getItemBySlot(slot));
                }
            }
            for (int i = 0; i < ghost.getInventory().getContainerSize(); i++) {
                ItemStack itemStack = player.getInventory().getItem(i);
                if (itemStack.getEnchantmentLevel(getEnchant(PERSISTENCE, player.registryAccess())) <= 0) {
                    if (!itemStack.isEmpty()) {
                        ghost.getInventory().setItem(i, itemStack);
                    }
                }
            }
            ghost.setProfile(player.getProfile());
            ghost.setDeathCause(type);
        }
    }


    @SubscribeEvent
    public static void recoveryCompass(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (stack.getItem() == Items.RECOVERY_COMPASS) {
            GlobalPos death = player.getLastDeathLocation().orElse(null);
            if (death == null || !Config.COMMON.enableRecoveryCompassChange.get()) return;
            boolean shouldCheckDimension = Config.COMMON.recoveryCompassDoDimensionCheck.get() ? player.level().dimension() == death.dimension() : true;
            if (shouldCheckDimension) {
                if (!player.blockPosition().equals(death.pos())) {
                    boolean abideByRange = Config.COMMON.rangeLimit.get() >= 0 ? death.pos().closerThan(player.blockPosition(), Config.COMMON.rangeLimit.get()) : true;
                    if (abideByRange) {
                        player.swing(event.getHand(), SwingAnimation.DEFAULT, true);
                        player.playSound(SoundEvents.SCULK_CLICKING, 1, 1);
                        if (player.level().getServer() != null)
                            player.teleportTo(player.level().getServer().getLevel(death.dimension()), death.pos().getX(), death.pos().getY(), death.pos().getZ(), Set.of(), player.getYRot(), player.getXRot(), true);
                    } else {
                        player.sendOverlayMessage(Component.translatable("item.recovery_compass.range", Math.round(Math.sqrt(death.pos().distSqr(player.blockPosition())) - Config.COMMON.rangeLimit.get())));
                    }
                }
            } else {
                player.sendOverlayMessage(notInThisDimension(death));
            }
        }
    }

    @SubscribeEvent
    public static void itemDescription(ItemTooltipEvent event) {
        if (event.getEntity() != null) {
            Player player = event.getEntity();
            player.getLastDeathLocation().ifPresentOrElse(death -> {
                if (!Config.COMMON.enableRecoveryCompassChange.get()) return;
                if (event.getItemStack().getItem() == Items.RECOVERY_COMPASS) {
                    event.getToolTip().add(Component.translatable(CommonHooks.getDimensionDescriptionKey(death.dimension())));
                    event.getToolTip().add(Component.literal(death.pos().getX() + " " + death.pos().getY() + " " + death.pos().getZ()));
                }
            }, () -> {
            });
        }
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (event.isWasDeath()) {
            Player o = event.getOriginal();
            Player n = event.getEntity();
            for (int i = 0; i < o.getInventory().getContainerSize(); i++) {
                ItemStack itemStack = o.getInventory().getItem(i);
                if (itemStack.getEnchantmentLevel(getEnchant(PERSISTENCE, o.registryAccess())) > 0)
                    n.getInventory().setItem(i, itemStack);
            }
        }
    }

    @SubscribeEvent
    public static void playerDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player player && player.level() instanceof ServerLevel serverLevel && !serverLevel.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void experience(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof Player player && player.level() instanceof ServerLevel serverLevel && !serverLevel.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void addAttributes(final EntityAttributeCreationEvent event) {
        event.put(GhostRetries.GHOST.get(), Ghost.createAttributes().build());
    }

    public static Component notInThisDimension(GlobalPos death) {
        return Component.translatable("item.recovery_compass.same_dimension").append(Component.translatable(CommonHooks.getDimensionDescriptionKey(death.dimension())));
    }

    public static ResourceKey<Enchantment> createResourceKey(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(MODID, path));
    }

    public static Holder<Enchantment> getEnchant(ResourceKey<Enchantment> enchantment, RegistryAccess access) {
        return access.lookup(Registries.ENCHANTMENT).get().getOrThrow(enchantment);
    }
}

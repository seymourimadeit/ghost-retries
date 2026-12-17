package tallestred.ghostretries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;
import tallestred.ghostretries.common.entities.Ghost;

public class GhostRenderer extends LivingEntityRenderer<Ghost, GhostRenderState, HumanoidModel<GhostRenderState>> {
    private final PlayerSkinRenderCache playerSkinRenderCache;
    private static int ALPHA = 128;
    private final HumanoidModel<GhostRenderState> slimModel;
    private final HumanoidModel<GhostRenderState> wideModel;

    public GhostRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent), 0.5F);
        this.wideModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
        this.slimModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
        this.playerSkinRenderCache = context.getPlayerSkinRenderCache();
        this.addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
        this.addLayer(new WingsLayer<>(this, context.getModelSet(), new GhostEquipmentLayerRenderer(context.getEquipmentAssets(), Minecraft.getInstance().getPalettedTextureManager())));
        this.addLayer(new ItemInHandLayer<>(this));
        this.addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new HumanoidModel<>(part, RenderTypes::entityTranslucent)), new GhostEquipmentLayerRenderer(context.getEquipmentAssets(), Minecraft.getInstance().getPalettedTextureManager())));
    }

    protected HumanoidModel.ArmPose getArmPose(Ghost mob, HumanoidArm arm) {
        ItemStack itemHeldByArm = mob.getItemHeldByArm(arm);
        return usesSpearPose(itemHeldByArm, arm, mob) ? HumanoidModel.ArmPose.SPEAR : HumanoidModel.ArmPose.EMPTY;
    }

    public static boolean usesSpearPose(ItemStack item, HumanoidArm arm, LivingEntity entity) {
        LivingEntity.SwingDescription currentSwing = entity.getCurrentSwing();
        return currentSwing != null && currentSwing.hand().asArm(entity.getMainArm()) == arm && currentSwing.animation().type() == SwingAnimationType.STAB || item.is(ItemTags.SPEARS);
    }

    @Override
    public Identifier getTextureLocation(GhostRenderState state) {
        return this.playerSkinRenderCache.getOrDefault(state.profile).playerSkin().body().texturePath();
    }

    @Override
    protected void scale(GhostRenderState state, PoseStack poseStack) {
        super.scale(state, poseStack);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    protected int getModelTint(GhostRenderState state) {
        return ARGB.color(ALPHA, 255, 255, 255);
    }

    @Override
    public boolean shouldRender(Ghost entity, Frustum culler, double camX, double camY, double camZ, float partialTicks) {
        return true;
    }

    @Override
    protected @Nullable RenderType getRenderType(GhostRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
        return RenderTypes.entityTranslucentCull(this.getTextureLocation(state));
    }

    @Override
    public void submit(GhostRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        this.model = this.playerSkinRenderCache.getOrDefault(state.profile).playerSkin().model() == PlayerModelType.SLIM ? this.slimModel : this.wideModel;
        super.submit(state, poseStack, submitNodeCollector, camera);

    }

    @Override
    public GhostRenderState createRenderState() {
        return new GhostRenderState();
    }

    @Override
    public void extractRenderState(Ghost entity, GhostRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.profile = entity.getProfile();
        state.leftArmPose = this.getArmPose(entity, HumanoidArm.LEFT);
        state.rightArmPose = this.getArmPose(entity, HumanoidArm.RIGHT);
    }

    @Override
    protected boolean shouldShowName(Ghost entity, double distanceToCameraSq) {
        return false;
    }

    public class HumanoidArmorLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>, A extends HumanoidModel<S>> extends RenderLayer<S, M> {
        private final ArmorModelSet<A> modelSet;
        private final ArmorModelSet<A> babyModelSet;
        private final GhostEquipmentLayerRenderer equipmentRenderer;

        public HumanoidArmorLayer(RenderLayerParent<S, M> renderer, ArmorModelSet<A> modelSet, GhostEquipmentLayerRenderer equipmentRenderer) {
            this(renderer, modelSet, modelSet, equipmentRenderer);
        }

        public HumanoidArmorLayer(
                RenderLayerParent<S, M> renderer, ArmorModelSet<A> modelSet, ArmorModelSet<A> babyModelSet, GhostEquipmentLayerRenderer equipmentRenderer
        ) {
            super(renderer);
            this.modelSet = modelSet;
            this.babyModelSet = babyModelSet;
            this.equipmentRenderer = equipmentRenderer;
        }

        public static boolean shouldRender(ItemStack itemStack, EquipmentSlot slot) {
            Equippable equippable = itemStack.get(DataComponents.EQUIPPABLE);
            return equippable != null && shouldRender(equippable, slot);
        }

        private static boolean shouldRender(Equippable equippable, EquipmentSlot slot) {
            return equippable.assetId().isPresent() && equippable.slot() == slot;
        }

        public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, S state, float yRot, float xRot) {
            this.renderArmorPiece(poseStack, submitNodeCollector, state.chestEquipment, EquipmentSlot.CHEST, lightCoords, state);
            this.renderArmorPiece(poseStack, submitNodeCollector, state.legsEquipment, EquipmentSlot.LEGS, lightCoords, state);
            this.renderArmorPiece(poseStack, submitNodeCollector, state.feetEquipment, EquipmentSlot.FEET, lightCoords, state);
            this.renderArmorPiece(poseStack, submitNodeCollector, state.headEquipment, EquipmentSlot.HEAD, lightCoords, state);
        }

        private void renderArmorPiece(
                PoseStack poseStack, SubmitNodeCollector submitNodeCollector, ItemStack itemStack, EquipmentSlot slot, int lightCoords, S state
        ) {
            Equippable equippable = itemStack.get(DataComponents.EQUIPPABLE);
            if (equippable != null && shouldRender(equippable, slot)) {
                A model = this.getArmorModel(state, slot);
                EquipmentClientInfo.LayerType layerType = state.isBaby && state.entityType != EntityTypes.ARMOR_STAND
                        ? EquipmentClientInfo.LayerType.HUMANOID_BABY
                        : (this.usesInnerModel(slot) ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID);
                this.equipmentRenderer
                        .renderLayers(
                                layerType, equippable.assetId().orElseThrow(), model, state, itemStack, poseStack, submitNodeCollector, lightCoords, state.outlineColor
                        );
            }
        }

        private A getArmorModel(S state, EquipmentSlot slot) {
            return (state.isBaby ? this.babyModelSet : this.modelSet).get(slot);
        }

        private boolean usesInnerModel(EquipmentSlot slot) {
            return slot == EquipmentSlot.LEGS;
        }
    }

    public class WingsLayer<S extends GhostRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
        private final ElytraModel elytraModel;
        private final ElytraModel elytraBabyModel;
        private final GhostEquipmentLayerRenderer equipmentRenderer;

        public WingsLayer(RenderLayerParent<S, M> renderer, EntityModelSet modelSet, GhostEquipmentLayerRenderer equipmentRenderer) {
            super(renderer);
            this.elytraModel = new ElytraModel(modelSet.bakeLayer(ModelLayers.ELYTRA));
            this.elytraBabyModel = new ElytraModel(modelSet.bakeLayer(ModelLayers.ELYTRA_BABY));
            this.equipmentRenderer = equipmentRenderer;
        }

        public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, S state, float yRot, float xRot) {
            ItemStack itemStack = state.chestEquipment;
            Equippable equippable = itemStack.get(DataComponents.EQUIPPABLE);
            if (equippable != null && !equippable.assetId().isEmpty()) {
                Identifier playerElytraTexture = getPlayerElytraTexture(state);
                ElytraModel model = state.isBaby ? this.elytraBabyModel : this.elytraModel;
                poseStack.pushPose();
                poseStack.translate(0.0F, 0.0F, 0.125F);
                this.equipmentRenderer
                        .renderLayers(
                                EquipmentClientInfo.LayerType.WINGS,
                                equippable.assetId().get(),
                                model,
                                state,
                                itemStack,
                                poseStack,
                                submitNodeCollector,
                                lightCoords,
                                playerElytraTexture,
                                state.outlineColor,
                                0
                        );
                poseStack.popPose();
            }
        }

        private static @Nullable Identifier getPlayerElytraTexture(GhostRenderState state) {
            PlayerSkin skin = playerState.skin;
            if (skin.elytra() != null) {
                return skin.elytra().texturePath();
            }

            if (skin.cape() != null && playerState.showCape) {
                return skin.cape().texturePath();
            }

            return null;
        }
    }
}

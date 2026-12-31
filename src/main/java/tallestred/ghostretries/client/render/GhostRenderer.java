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
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.*;
import net.minecraft.world.item.equipment.Equippable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import tallestred.ghostretries.common.entities.Ghost;
import tallestred.ghostretries.config.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

public class GhostRenderer extends LivingEntityRenderer<Ghost, GhostRenderState, HumanoidModel<GhostRenderState>> {
    private final PlayerSkinRenderCache playerSkinRenderCache;
    public static int ALPHA = 128;
    public static int GHOST_OVERLAY_COLOR = ARGB.color(ALPHA, 255, 255, 255);
    private final HumanoidModel<GhostRenderState> slimModel;
    private final HumanoidModel<GhostRenderState> wideModel;

    public GhostRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent), 0.5F);
        this.wideModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
        this.slimModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
        this.playerSkinRenderCache = context.getPlayerSkinRenderCache();
        this.addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
        this.addLayer(new GhostWingsLayer<>(this, context.getModelSet(), new GhostEquipmentLayerRenderer(context.getEquipmentAssets(), Minecraft.getInstance().getPalettedTextureManager()), context.getPlayerSkinRenderCache()));
        this.addLayer(new ItemInHandLayer<>(this));
        this.addLayer(new GhostArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new HumanoidModel<>(part, RenderTypes::entityTranslucent)), new GhostEquipmentLayerRenderer(context.getEquipmentAssets(), Minecraft.getInstance().getPalettedTextureManager())));
    }

    protected HumanoidModel.ArmPose getArmPose(Ghost mob, HumanoidArm arm) {
        ItemStack itemstack = mob.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack itemstack1 = mob.getItemInHand(InteractionHand.OFF_HAND);
        HumanoidModel.ArmPose humanoidmodel$armpose = identifyArmPoses(mob, itemstack, InteractionHand.MAIN_HAND);
        HumanoidModel.ArmPose humanoidmodel$armpose1 = identifyArmPoses(mob, itemstack1, InteractionHand.OFF_HAND);
        if (humanoidmodel$armpose.isTwoHanded()) {
            humanoidmodel$armpose1 = itemstack1.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        }

        return mob.getMainArm() == arm ? humanoidmodel$armpose : humanoidmodel$armpose1;
    }

    private static HumanoidModel.ArmPose identifyArmPoses(Ghost ghost, ItemStack handItem, InteractionHand hand) {
        var extensions = net.neoforged.neoforge.client.extensions.common.IClientItemExtensions.of(handItem);
        var armPose = extensions.getArmPose(ghost, hand, handItem);
        if (armPose != null) {
            return armPose;
        }
        if (handItem.isEmpty()) {
            return HumanoidModel.ArmPose.EMPTY;
        } else {
            if (ghost.getUsedItemHand() == hand && ghost.getUseItemRemainingTicks() > 0) {
                ItemUseAnimation itemuseanimation = handItem.getUseAnimation();
                switch (itemuseanimation) {
                    case BLOCK -> {
                        return HumanoidModel.ArmPose.BLOCK;
                    }
                    case BOW -> {
                        return HumanoidModel.ArmPose.BOW_AND_ARROW;
                    }
                    case TRIDENT -> {
                        return HumanoidModel.ArmPose.THROW_TRIDENT;
                    }
                    case CROSSBOW -> {
                        return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
                    }
                    case SPYGLASS -> {
                        return HumanoidModel.ArmPose.SPYGLASS;
                    }
                    case TOOT_HORN -> {
                        return HumanoidModel.ArmPose.TOOT_HORN;
                    }
                    case BRUSH -> {
                        return HumanoidModel.ArmPose.BRUSH;
                    }
                    case SPEAR -> {
                        return HumanoidModel.ArmPose.SPEAR;
                    }
                }
            }
            if (CrossbowItem.isCharged(handItem)) {
                return HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        }
        return HumanoidMobRenderer.usesSpearPose(handItem, hand.asArm(ghost.getMainArm()), ghost) ? HumanoidModel.ArmPose.SPEAR : HumanoidModel.ArmPose.ITEM;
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
        for (String value : Config.CLIENT.deathCauseColors.get()) {
            if (!value.isEmpty()) {
                String[] split = value.split(":");
                String deathCause = split[0];
                int color = Integer.valueOf(split[1]);
                if (state.deathCause.equals(deathCause))
                    return ARGB.multiply(GHOST_OVERLAY_COLOR, ARGB.color(255, color));
            } else {
                return GHOST_OVERLAY_COLOR;
            }
        }
        return GHOST_OVERLAY_COLOR;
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
        state.rightHandItemState = new GhostItemStackRenderState();
        state.leftHandItemState = new GhostItemStackRenderState();
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.profile = entity.getProfile();
        state.leftArmPose = this.getArmPose(entity, HumanoidArm.LEFT);
        state.rightArmPose = this.getArmPose(entity, HumanoidArm.RIGHT);
        state.deathCause = entity.getDeathCause();
    }

    @Override
    protected boolean shouldShowName(Ghost entity, double distanceToCameraSq) {
        return false;
    }

    public class GhostArmorLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>, A extends HumanoidModel<S>> extends HumanoidArmorLayer<S, M, A> {
        public GhostArmorLayer(RenderLayerParent renderer, ArmorModelSet modelSet, GhostEquipmentLayerRenderer equipmentRenderer) {
            super(renderer, modelSet, equipmentRenderer);
        }
    }

    public class GhostWingsLayer<S extends GhostRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
        private final PlayerSkinRenderCache playerSkinRenderCache;
        private final ElytraModel elytraModel;
        private final ElytraModel elytraBabyModel;
        private final GhostEquipmentLayerRenderer equipmentRenderer;

        public GhostWingsLayer(RenderLayerParent<S, M> renderer, EntityModelSet modelSet, GhostEquipmentLayerRenderer equipmentRenderer, PlayerSkinRenderCache playerSkinRenderCache) {
            super(renderer);
            this.elytraModel = new ElytraModel(modelSet.bakeLayer(ModelLayers.ELYTRA));
            this.elytraBabyModel = new ElytraModel(modelSet.bakeLayer(ModelLayers.ELYTRA_BABY));
            this.playerSkinRenderCache = playerSkinRenderCache;
            this.equipmentRenderer = equipmentRenderer;
        }

        @Override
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

        private @Nullable Identifier getPlayerElytraTexture(GhostRenderState state) {
            PlayerSkin skin = this.playerSkinRenderCache.getOrDefault(state.profile).playerSkin();
            if (skin.elytra() != null)
                return skin.elytra().texturePath();
            if (skin.cape() != null)
                return skin.cape().texturePath();
            return null;
        }
    }

    public class GhostItemStackRenderState extends ItemStackRenderState {
        protected GhostItemStackRenderState.GhostLayerRenderState[] layers = new GhostLayerRenderState[]{new GhostLayerRenderState()};

        @Override
        public void ensureCapacity(int requestedCount) {
            int currentCapacity = this.layers.length;
            int requiredNewCapacity = this.activeLayerCount + requestedCount;
            if (requiredNewCapacity > currentCapacity) {
                this.layers = Arrays.copyOf(this.layers, requiredNewCapacity);

                for (int i = currentCapacity; i < requiredNewCapacity; i++) {
                    this.layers[i] = new GhostLayerRenderState();
                }
            }
        }

        public ItemStackRenderState.LayerRenderState newLayer() {
            this.ensureCapacity(1);
            return this.layers[this.activeLayerCount++];
        }

        @Override
        public void clear() {
            this.displayContext = ItemDisplayContext.NONE;

            for (int i = 0; i < this.activeLayerCount; i++) {
                this.layers[i].clear();
            }

            this.activeLayerCount = 0;
            this.animated = false;
            this.oversizedInGui = false;
            this.cachedModelBoundingBox = null;
        }

        @Override
        protected GhostItemStackRenderState.LayerRenderState firstLayer() {
            return this.layers[0];
        }

        @Override
        public Material.@Nullable Baked pickParticleMaterial(RandomSource randomSource) {
            return this.activeLayerCount == 0 ? null : this.layers[randomSource.nextInt(this.activeLayerCount)].particleMaterial;
        }

        @Override
        public void visitExtents(Consumer<Vector3fc> output) {
            Vector3f scratch = new Vector3f();
            PoseStack.Pose pose = new PoseStack.Pose();
            for (int i = 0; i < this.activeLayerCount; i++) {
                GhostLayerRenderState layer = this.layers[i];
                layer.applyTransform(pose);
                Matrix4f poseTransform = pose.pose();
                Vector3fc[] layerExtents = layer.extents.get();

                for (Vector3fc extent : layerExtents) {
                    output.accept(scratch.set(extent).mulPosition(poseTransform));
                }
                pose.setIdentity();
            }
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, int overlayCoords, int outlineColor) {
            for (int i = 0; i < this.activeLayerCount; i++) {
                this.layers[i].submit(poseStack, submitNodeCollector, lightCoords, overlayCoords, outlineColor);
            }
        }

        public class GhostLayerRenderState extends ItemStackRenderState.LayerRenderState {

            @Override
            public void setQuads(ItemQuads quads) {
                super.setQuads(makeTransparent(quads));
            }

            public static ItemQuads makeTransparent(ItemQuads input) {
                List<BakedQuad> result = new ArrayList<>();
                for (BakedQuad quad : input.all()) {
                    BakedQuad.MaterialInfo old = quad.materialInfo();
                    BakedQuad.MaterialInfo material = new BakedQuad.MaterialInfo(old.sprite(), old.layer(), RenderTypes.itemTranslucent(old.sprite().atlasLocation()), old.itemGlintRenderType(), old.itemGlintSpecialRenderType(), old.tintIndex(), old.shadeDirectionOverride(), old.lightEmission(), old.ambientOcclusion());
                    result.add(new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(), material, quad.bakedNormals(), quad.bakedColors()));
                }
                return ItemQuads.split(result);
            }

            @Override
            protected void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, int overlayCoords, int outlineColor) {
                poseStack.pushPose();
                this.applyTransform(poseStack.last());
                if (this.specialRenderer != null) {
                    this.specialRenderer.submit(this.argumentForSpecialRendering, poseStack, submitNodeCollector, lightCoords, overlayCoords, this.foilType != ItemStackRenderState.FoilType.NONE, 0);
                } else {
                    int[] tints = this.tintLayers != null ? this.tintLayers.toArray(EMPTY_TINTS) : new int[1];
                    for (int i = 0; i < tints.length; i++) {
                        tints[0] = ARGB.color(ALPHA, 255, 255, 255);
                    }
                    submitNodeCollector.submitItem(poseStack, GhostItemStackRenderState.this.displayContext, lightCoords, overlayCoords, outlineColor, tints, this.quads, this.foilType);
                }

                poseStack.popPose();
            }
        }
    }
}

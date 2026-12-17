package tallestred.ghostretries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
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
        this.addLayer(new WingsLayer<>(this, context.getModelSet(), context.getEquipmentRenderer()));
        this.addLayer(new ItemInHandLayer<>(this));
        this.addLayer(new HumanoidArmorLayer(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new HumanoidModel<>(part, RenderTypes::entityTranslucent)), context.getEquipmentRenderer()));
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
}

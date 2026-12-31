package tallestred.ghostretries.common.entities;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import tallestred.ghostretries.GhostRetries;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.Predicate;

public class Ghost extends PathfinderMob implements RangedAttackMob, CrossbowAttackMob {
    protected static final EntityDataAccessor<ResolvableProfile> DATA_PROFILE = SynchedEntityData.defineId(
            Ghost.class, EntityDataSerializers.RESOLVABLE_PROFILE
    );
    protected static final EntityDataAccessor<String> DEATH_CAUSE = SynchedEntityData.defineId(Ghost.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> IS_CHARGING_CROSSBOW = SynchedEntityData.defineId(Ghost.class, EntityDataSerializers.BOOLEAN);

    private SimpleContainer inventory = new SimpleContainer(36);
    private int experienceFromPlayer;

    public Ghost(EntityType<? extends Ghost> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl<>(this, 20, true);
        this.navigation = new GhostPathNavigation(this, level);
        for (PathType pathType : PathType.values()) {
            this.setPathfindingMalus(pathType, 0); // Ignore all obstacles
        }
        this.setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new RangedBowAttackGoal<>(this, 0.5, 20, 15.0F));
        this.goalSelector.addGoal(2, new RangedCrossbowAttackGoal(this, 1, 20));
        this.goalSelector.addGoal(2, new SpearUseGoal<>(this, 1.0, 1.0, 10.0F, 2.0F));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(4, new FloatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false, (target, level) -> this.hasProfile() ? target instanceof Player player && player.getProfile().equals(this.getProfile()) : true));

    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    public void setInventory(SimpleContainer inventory) {
        this.inventory = inventory;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(DATA_PROFILE, ResolvableProfile.Static.EMPTY);
        entityData.define(DEATH_CAUSE, DamageTypes.GENERIC.identifier().getPath());
        entityData.define(IS_CHARGING_CROSSBOW, false);
    }

    public boolean hasProfile() {
        return this.getProfile() != ResolvableProfile.Static.EMPTY;
    }

    public int getExperienceFromPlayer() {
        return experienceFromPlayer;
    }

    public void setExperienceFromPlayer(int experienceFromPlayer) {
        this.experienceFromPlayer = experienceFromPlayer;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.read("profile", ResolvableProfile.CODEC).ifPresent(this::setProfile);
        input.getString("death_cause").ifPresentOrElse(this::setDeathCause, () -> {});
        if (this.getInventory() != null) {
            for (ItemStackWithSlot item : input.listOrEmpty("Items", ItemStackWithSlot.CODEC)) {
                if (item.isValidInContainer(this.inventory.getContainerSize())) {
                    this.inventory.setItem(item.slot(), item.stack());
                }
            }
        }
        this.setExperienceFromPlayer(input.getIntOr("experienceFromPlayer", 0));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("death_cause", this.getDeathCause());
        output.store("profile", ResolvableProfile.CODEC, this.getProfile());
        output.putInt("experienceFromPlayer", this.experienceFromPlayer);
        if (this.getInventory() != null) {
            ValueOutput.TypedOutputList<ItemStackWithSlot> items = output.list("Items", ItemStackWithSlot.CODEC);
            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
                ItemStack item = this.inventory.getItem(i);
                if (!item.isEmpty())
                    items.add(new ItemStackWithSlot(i, item));
            }
        }
    }

    @Override
    public int getAmbientSoundInterval() {
        return super.getAmbientSoundInterval();
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return GhostRetries.GHOST_HURT.value();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return GhostRetries.GHOST_DEATH.value();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        if (killedByPlayer) {
            if (source.getEntity() instanceof Player player) {
                player.giveExperiencePoints(this.getExperienceFromPlayer());
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (player.getItemBySlot(slot).isEmpty()) {
                        player.setItemSlot(slot, this.getItemBySlot(slot));
                    } else {
                        player.getInventory().placeItemBackInInventory(this.getItemBySlot(slot), Prediction.PREDICTED);
                    }
                }
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack itemStack = this.getInventory().getItem(i);
                    if (!itemStack.isEmpty()) {
                        if (player.getSlot(i).get().isEmpty()) {
                            player.getInventory().setItem(i, itemStack);
                        } else {
                            player.getInventory().placeItemBackInInventory(itemStack, Prediction.PREDICTED);
                        }
                        this.getInventory().setItem(i, ItemStack.EMPTY);
                    }
                }
            }
        }
    }

    @Override
    public void tick() {
        this.noPhysics = this.getTarget() != null;
        this.setNoGravity(this.getTarget() != null);
        if (this.getTarget() == null) {
            this.noPhysics = !this.level().noCollision(this, this.getBoundingBox().deflate(1.0E-7));
            if (this.noPhysics)
                this.moveTowardsClosestSpace(this.getX(), (this.getBoundingBox().minY + this.getBoundingBox().maxY) / 2.0, this.getZ());
        }
        this.setGlowingTag(!this.level().noCollision(this, this.getBoundingBox().deflate(1.0E-7)));
        super.tick();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (this.getMainHandItem().getItem() instanceof CrossbowItem) this.performCrossbowAttack(this, 1.6F);
        if (this.getMainHandItem().getItem() instanceof BowItem) {
            ItemStack bowItem = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, item -> item instanceof net.minecraft.world.item.BowItem));
            ItemStack projectile = this.getProjectile(bowItem);
            AbstractArrow arrow = ProjectileUtil.getMobArrow(this, projectile, power, bowItem);
            if (bowItem.getItem() instanceof net.minecraft.world.item.BowItem bowItemItem) {
                arrow = bowItemItem.customArrow(arrow, projectile, bowItem);
            }
            double xd = target.getX() - this.getX();
            double yd = target.getY(0.3333333333333333) - arrow.getY();
            double zd = target.getZ() - this.getZ();
            double distanceToTarget = Math.sqrt(xd * xd + zd * zd);
            if (this.level() instanceof ServerLevel serverLevel) {
                Projectile.spawnProjectileUsingShoot(arrow, serverLevel, projectile, xd, yd + distanceToTarget * arrow.getTrajectoryCorrectionFactor(), zd, 1.6F, this.rangedAttackUncertainty(serverLevel));
            }
            this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return this.hasProfile() ? !(source.getEntity() instanceof Player player && player.getProfile().equals(this.getProfile())) : super.isInvulnerableTo(level, source);
    }

    @Override
    protected boolean isAffectedByBlocks() {
        return !this.isRemoved();
    }

    public void setDeathCause(DamageType damageTypes) {
        this.entityData.set(DEATH_CAUSE, damageTypes.msgId());
    }

    public void setDeathCause(String cause) {
        this.entityData.set(DEATH_CAUSE, cause);
    }

    public String getDeathCause() {
        return this.entityData.get(DEATH_CAUSE);
    }

    public void setProfile(ResolvableProfile profile) {
        this.entityData.set(DATA_PROFILE, profile);
    }

    public ResolvableProfile getProfile() {
        return this.entityData.get(DATA_PROFILE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 5).add(Attributes.MOVEMENT_SPEED, 0.25D).add(Attributes.ATTACK_DAMAGE, 1.0D).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.FLYING_SPEED, 1.2D);
    }

    @Override
    public boolean canUseNonMeleeWeapon(ItemStack item) {
        // Neo: add support for modded crossbows
        return item.is(net.neoforged.neoforge.common.Tags.Items.PILLAGER_USABLE_CROSSBOWS);
    }

    public boolean isCharging() {
        return this.entityData.get(IS_CHARGING_CROSSBOW);
    }

    @Override
    public void setChargingCrossbow(boolean isCharging) {
        this.entityData.set(IS_CHARGING_CROSSBOW, isCharging);
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    @Override
    public ItemStack getProjectile(ItemStack heldWeapon) {
        if (heldWeapon.getItem() instanceof ProjectileWeaponItem) {
            // Neo: allow modded weapons to provide a stack-sensitive predicate
            Predicate<ItemStack> supportedProjectiles = ((ProjectileWeaponItem) heldWeapon.getItem()).getSupportedHeldProjectiles(heldWeapon);
            ItemStack heldProjectile = ProjectileWeaponItem.getHeldProjectile(this, supportedProjectiles);
            return net.neoforged.neoforge.common.CommonHooks.getProjectile(this, heldWeapon, heldProjectile.isEmpty() ? new ItemStack(Items.ARROW) : heldProjectile);
        } else {
            return net.neoforged.neoforge.common.CommonHooks.getProjectile(this, heldWeapon, ItemStack.EMPTY);
        }
    }

    public class GhostPathNavigation extends FlyingPathNavigation {
        public GhostPathNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected boolean canMoveDirectly(Vec3 startPos, Vec3 stopPos) {
            return this.mob.getTarget() != null ? true : super.canMoveDirectly(startPos, stopPos);
        }
    }

    public static class SpearUseGoal<T extends PathfinderMob> extends Goal {
        private static final int MIN_REPOSITION_DISTANCE = 6;
        private static final int MAX_REPOSITION_DISTANCE = 7;
        private static final int MIN_COOLDOWN_DISTANCE = 9;
        private static final int MAX_COOLDOWN_DISTANCE = 11;
        private static final double MAX_FLEEING_TIME = reducedTickDelay(100);
        private final T mob;
        private SpearUseGoal.@Nullable SpearUseState state;
        private final double speedModifierWhenCharging;
        private final double speedModifierWhenRepositioning;
        private final float approachDistanceSq;
        private final float targetInRangeRadiusSq;

        public SpearUseGoal(T mob, double speedModifierWhenCharging, double speedModifierWhenRepositioning, float approachDistance, float targetInRangeRadius) {
            this.mob = mob;
            this.speedModifierWhenCharging = speedModifierWhenCharging;
            this.speedModifierWhenRepositioning = speedModifierWhenRepositioning;
            this.approachDistanceSq = approachDistance * approachDistance;
            this.targetInRangeRadiusSq = targetInRangeRadius * targetInRangeRadius;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.ableToAttack() && !this.mob.isUsingItem();
        }

        private boolean ableToAttack() {
            return this.mob.getTarget() != null && this.mob.getMainHandItem().has(DataComponents.KINETIC_WEAPON);
        }

        private int getKineticWeaponUseDuration() {
            int durationTicks = Optional.ofNullable(this.mob.getMainHandItem().get(DataComponents.KINETIC_WEAPON)).map(KineticWeapon::computeDamageUseDuration).orElse(0);
            return reducedTickDelay(durationTicks);
        }

        @Override
        public boolean canContinueToUse() {
            return this.state != null && !this.state.done && this.ableToAttack();
        }

        @Override
        public void start() {
            super.start();
            this.mob.setAggressive(true);
            this.state = new SpearUseState();
        }

        @Override
        public void stop() {
            super.stop();
            this.mob.getNavigation().stop();
            this.mob.setAggressive(false);
            this.state = null;
            this.mob.stopUsingItem();
        }

        @Override
        public void tick() {
            if (this.state != null) {
                LivingEntity target = this.mob.getTarget();
                double targetDistSqr = this.mob.distanceToSqr(target.getX(), target.getY(), target.getZ());
                Entity mount = this.mob.getRootVehicle();
                float speedModifier = 1.0F;
                if (mount instanceof Mob vehicleMob) {
                    speedModifier = vehicleMob.chargeSpeedModifier();
                }

                int mountDistance = this.mob.isPassenger() ? 2 : 0;
                this.mob.lookAt(target, 30.0F, 30.0F);
                this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (this.state.notEngagedYet()) {
                    if (targetDistSqr > this.approachDistanceSq) {
                        this.mob.getNavigation().moveTo(target, speedModifier * this.speedModifierWhenRepositioning);
                        return;
                    }

                    this.state.startEngagement(this.getKineticWeaponUseDuration());
                    this.mob.startUsingItem(InteractionHand.MAIN_HAND);
                }

                if (this.state.tickAndCheckEngagement()) {
                    this.mob.stopUsingItem();
                    double distance = Math.sqrt(targetDistSqr);
                    this.state.awayPos = LandRandomPos.getPosAway(this.mob, Math.max(0.0, 9 + mountDistance - distance), Math.max(1.0, 11 + mountDistance - distance), 7, target.position());
                    this.state.fleeingTime = 1;
                }

                if (!this.state.tickAndCheckFleeing()) {
                    if (this.state.awayPos != null) {
                        this.mob.getNavigation().moveTo(this.state.awayPos.x, this.state.awayPos.y, this.state.awayPos.z, speedModifier * this.speedModifierWhenRepositioning);
                        if (this.mob.getNavigation().isDone()) {
                            if (this.state.fleeingTime > 0) {
                                this.state.done = true;
                                return;
                            }

                            this.state.awayPos = null;
                        }
                    } else {
                        this.mob.getNavigation().moveTo(target, speedModifier * this.speedModifierWhenCharging);
                        if (targetDistSqr < this.targetInRangeRadiusSq || this.mob.getNavigation().isDone()) {
                            double distance = Math.sqrt(targetDistSqr);
                            this.state.awayPos = LandRandomPos.getPosAway(this.mob, 6 + mountDistance - distance, 7 + mountDistance - distance, 7, target.position());
                        }
                    }
                }
            }
        }

        public class SpearUseState {
            private int engageTime = -1;
            private int fleeingTime = -1;
            private @Nullable Vec3 awayPos;
            private boolean done = false;

            public boolean notEngagedYet() {
                return this.engageTime < 0;
            }

            public void startEngagement(int spearDownTime) {
                this.engageTime = spearDownTime;
            }

            public boolean tickAndCheckEngagement() {
                if (this.engageTime > 0) {
                    this.engageTime--;
                    if (this.engageTime == 0) {
                        return true;
                    }
                }

                return false;
            }

            public boolean tickAndCheckFleeing() {
                if (this.fleeingTime > 0) {
                    this.fleeingTime++;
                    if (this.fleeingTime > MAX_FLEEING_TIME) {
                        this.done = true;
                        return true;
                    }
                }

                return false;
            }
        }
    }
}

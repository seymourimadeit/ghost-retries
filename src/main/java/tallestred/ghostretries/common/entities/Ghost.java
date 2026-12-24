package tallestred.ghostretries.common.entities;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Prediction;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import tallestred.ghostretries.GhostRetries;

public class Ghost extends PathfinderMob {
    protected static final EntityDataAccessor<ResolvableProfile> DATA_PROFILE = SynchedEntityData.defineId(
            Ghost.class, EntityDataSerializers.RESOLVABLE_PROFILE
    );
    protected static final EntityDataAccessor<String> DEATH_CAUSE = SynchedEntityData.defineId(Ghost.class, EntityDataSerializers.STRING);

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
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0D, true));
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
                        player.spawnAtLocation(level, this.getItemBySlot(slot));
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

    public class GhostPathNavigation extends FlyingPathNavigation {
        public GhostPathNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected boolean canMoveDirectly(Vec3 startPos, Vec3 stopPos) {
            return this.mob.getTarget() != null ? true : super.canMoveDirectly(startPos, stopPos);
        }
    }
}

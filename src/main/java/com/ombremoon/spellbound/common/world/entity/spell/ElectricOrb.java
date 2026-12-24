package com.ombremoon.spellbound.common.world.entity.spell;

import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.ombremoon.spellbound.client.photon.EffectBuilder;
import com.ombremoon.spellbound.client.photon.effects.FireballEffect;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.world.entity.VFXSpellProjectile;
import com.ombremoon.spellbound.common.world.spell.ruin.shock.ElectricOrbSpell;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class ElectricOrb extends VFXSpellProjectile<ElectricOrbSpell> {
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(ElectricOrb.class, EntityDataSerializers.INT);
    @Nullable
    private Vec3 startPos;
    @Nullable
    private Vec3 targetPos;
    private int primeTick;
    private boolean isPrimed;

    public ElectricOrb(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected EffectBuilder<?> getEffect() {
        //double size = #is choice expanding field > everything but cubes
        return EffectBuilder.Entity.of(VFX, this.getId(), EntityEffectExecutor.AutoRotate.NONE);
    }

    @Override
    protected ResourceLocation getEffectLocation() {
        return VFX;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIZE, 1);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("size", this.getAnimationTicks());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.setAnimationTicks(compound.getInt("size"));
    }

    @Override
    public void tick() {
        if (this.startPos == null) {
            this.initializeAnimation();
        }

        ElectricOrbSpell spell = this.getOrCreateSpell();
        if (this.targetPos != null && this.getAnimationTicks() <= 15) {
            this.updateEasedPosition();
            this.incrementAnimationTicks();
        }

        if (spell != null) {
            SpellContext context = spell.getContext();
            if (context.hasSkill(SBSkills.FLOWING_CURRENT) && this.getAnimationTicks() >= 15 && this.getHomingTarget() == null) {
                this.setDeltaMovement(Vec3.ZERO);
                this.findTarget(spell);
            }
        }

        super.tick();

        if (!this.level().isClientSide && spell != null) {
            SpellContext context = spell.getContext();
            if (this.primeTick > 0) {
                this.primeTick--;
            } else if (this.isPrimed) {
                spell.detonate(context);
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        ElectricOrbSpell spell = this.getOrCreateSpell();
        if (!this.level().isClientSide && spell != null) {
            SpellContext context = spell.getContext();
            spell.detonate(context);
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions dimensions = super.getDimensions(pose);
        return dimensions.scale(1 + 0.5F * this.getSize());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SIZE.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected float getHomingSpeed() {
        return 0.05F;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return true;
    }

    private void findTarget(ElectricOrbSpell spell) {
        float radius = spell.getDetectionRadius(spell.getContext()) * 2;
        var list = spell.getAttackableEntities(this, radius);
        if (!list.isEmpty()) {
            LivingEntity target = list.get(this.random.nextInt(list.size()));
            this.setHomingTarget(target);
        }
    }

    private void initializeAnimation() {
        Entity owner = this.getSummoner();
        if (owner != null) {
            this.startPos = owner.getBoundingBox().getCenter();
            float yaw = owner.getYRot() * Mth.DEG_TO_RAD;
            Vec3 horizontalForward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            float charges = 0;
            ElectricOrbSpell spell = this.getOrCreateSpell();
            if (spell != null) {
                charges = spell.getCharges();
            }

            this.targetPos = this.startPos.add(horizontalForward.scale(2.0 * (1 + charges)));
        }
    }

    private void updateEasedPosition() {
        if (this.startPos == null || this.targetPos == null) {
            return;
        }

        float progress = Math.min((float) this.getAnimationTicks() / 15, 1.0F);
        float easedProgress = this.easeOutQuad(progress);

        Vec3 easedPos = this.startPos.lerp(this.targetPos, easedProgress);
        this.setPos(easedPos);
    }

    public void primeOrb() {
        this.isPrimed = true;
        this.primeTick = 10;
    }

    public int getSize() {
        return this.entityData.get(SIZE);
    }

    public void setSize(int size) {
        this.entityData.set(SIZE, size);
    }
}

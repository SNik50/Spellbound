package com.ombremoon.spellbound.common.world.entity.spell;

import com.google.common.collect.ImmutableList;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.ombremoon.spellbound.client.photon.EffectBuilder;
import com.ombremoon.spellbound.client.photon.converter.EffectData;
import com.ombremoon.spellbound.common.DamageInstance;
import com.ombremoon.spellbound.common.init.SBDamageTypes;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.SpellPath;
import com.ombremoon.spellbound.common.magic.api.AbstractSpell;
import com.ombremoon.spellbound.common.world.entity.SpellProjectile;
import com.ombremoon.spellbound.common.world.entity.VFXSpellEntity;
import com.ombremoon.spellbound.common.world.spell.divine.SacredGroundSpell;
import com.ombremoon.spellbound.main.CommonClass;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SacredGround extends VFXSpellEntity<SacredGroundSpell> {
    public static final EntityDataAccessor<Boolean> HALLOWED_SOIL = SynchedEntityData.defineId(SacredGround.class, EntityDataSerializers.BOOLEAN);
    private final IntList entitiesOnSacredGround = new IntArrayList();

    public SacredGround(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HALLOWED_SOIL, false);
    }

    @Override
    protected EffectBuilder<?> getEffect() {
        double scale = this.isExpanded() ? 1.7 : 1;
        return EffectBuilder.Entity.of(this.getEffectLocation(), this.getId(), EntityEffectExecutor.AutoRotate.NONE)
                .setScale(scale, 1, scale)
                .setOffset(0, -this.getEyeHeight() + 0.1, 0);
    }

    @Override
    protected ResourceLocation getEffectLocation() {
        return CommonClass.customLocation("fire_ring");
    }

    @Override
    public void tick() {
        super.tick();
        SacredGroundSpell spell = this.getOrCreateSpell();
        if (spell != null) {
            AABB groundBox = this.getBoundingBox();
            SpellContext context = spell.getContext();
            this.captureEntities(spell, groundBox);
            Set<Integer> toRemove = new HashSet<>();
            for (int i : this.entitiesOnSacredGround) {
                Entity entity = this.level().getEntity(i);
                if (entity == null || !entity.isAlive() || !this.entityInRing(entity)) {
                    toRemove.add(i);
                    if (entity instanceof LivingEntity living) {
                        spell.removeSacredGroundEffects(context, living);
                    }
                }

                if (!toRemove.contains(i) && entity instanceof LivingEntity livingEntity && this.tickCount % 20 == 0) {
                    spell.tickSacredGroundEffects(context, livingEntity);
                }
            }

            toRemove.forEach(this.entitiesOnSacredGround::remove);
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (this.isExpanded()) {
            return EntityDimensions.scalable(11.0F, 2.0F);
        }

        return super.getDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (HALLOWED_SOIL.equals(key)) {
            this.refreshDimensions();
        }
    }

    public void captureEntities(SacredGroundSpell spell, AABB bounds) {
        SpellContext context = spell.getContext();
        List<Entity> list = this.level().getEntitiesOfClass(Entity.class, bounds, this::entityInRing);
        for (Entity entity : list) {
            int id = entity.getId();
            if (!this.entitiesOnSacredGround.contains(id)) {
                this.entitiesOnSacredGround.add(entity.getId());

                if (entity instanceof LivingEntity living) {
                    spell.addSacredGroundEffects(context, living, this);
                }

                if (context.hasSkill(SBSkills.ASHEN_AEGIS) && entity instanceof Projectile projectile && !spell.isAllied(projectile.getOwner())) {
                    this.triggerSpellFX(EffectData.Entity.of(CommonClass.customLocation("ash"), entity.getId(), EntityEffectExecutor.AutoRotate.NONE));
                    this.level().playSound(
                            null,
                            entity.blockPosition(),
                            SoundEvents.FIRE_EXTINGUISH,
                            SoundSource.BLOCKS,
                            0.5F,
                            2.6F + (this.level().random.nextFloat() - this.level().random.nextFloat()) * 0.8F
                    );
                    projectile.discard();
                }
            }
        }
    }

    public boolean entityInRing(Entity entity) {
        AABB ringBox = this.getBoundingBox();
        Vec3 center = this.position();
        Vec3 entityPos = entity.position();
        double distSqr = entityPos.distanceToSqr(center);
        double radius = ringBox.getXsize() / 2.0;
        return distSqr < radius * radius && Math.abs(center.y - entityPos.y) < 2.5;
    }

    public List<Integer> getEntitiesOnSacredGround() {
        return ImmutableList.copyOf(this.entitiesOnSacredGround);
    }

    public boolean isExpanded() {
        return this.getEntityData().get(HALLOWED_SOIL);
    }

    public void setExpanded(boolean expanded) {
        this.getEntityData().set(HALLOWED_SOIL, expanded);
    }
}

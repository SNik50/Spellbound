package com.ombremoon.spellbound.common.world.spell.ruin.shock;

import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.ombremoon.spellbound.client.photon.converter.EffectData;
import com.ombremoon.spellbound.common.init.SBDataTypes;
import com.ombremoon.spellbound.common.init.SBEntities;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.ChargeableSpell;
import com.ombremoon.spellbound.common.magic.api.buff.*;
import com.ombremoon.spellbound.common.magic.sync.SpellDataKey;
import com.ombremoon.spellbound.common.magic.sync.SyncedSpellData;
import com.ombremoon.spellbound.common.world.entity.spell.ElectricOrb;
import com.ombremoon.spellbound.common.world.entity.spell.FireRing;
import com.ombremoon.spellbound.main.CommonClass;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class ElectricOrbSpell extends AnimatedSpell implements ChargeableSpell {
    private static final SpellDataKey<Integer> ORB_ID = SyncedSpellData.registerDataKey(ElectricOrbSpell.class, SBDataTypes.INT.get());
    private float damage;
    private int shockTick;
    private int numShocks;
    private boolean hasResonance;

    public static Builder<ElectricOrbSpell> createElectricOrbBuilder() {
        return createSimpleSpellBuilder(ElectricOrbSpell.class)
                .duration(400)
                .baseDamage(4)
                .castCondition((context, orb) -> {
                    LivingEntity caster = context.getCaster();
                    if (context.hasSkill(SBSkills.DISCHARGE) && context.getTarget() instanceof ElectricOrb electricOrb && electricOrb.getOwner() == caster) {
                        electricOrb.primeOrb();
                        return false;
                    }

                    return true;
                });
    }

    public ElectricOrbSpell() {
        super(SBSpells.ELECTRIC_ORB.get(), createElectricOrbBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void defineSpellData(SyncedSpellData.Builder builder) {
        super.defineSpellData(builder);
        builder.define(ORB_ID, 0);
    }

    @Override
    protected void onSpellStart(SpellContext context) {
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        if (!level.isClientSide) {
            this.summonEntity(context, SBEntities.ELECTRIC_ORB.get(), caster.getBoundingBox().getCenter(), this::setOrb);
            this.damage = this.getBaseDamage();
        }
    }


    @Override
    protected void onSpellTick(SpellContext context) {
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        if (!level.isClientSide) {
            ElectricOrb orb = this.getOrb(level);
            if (orb != null) {
                float radius = this.getDetectionRadius(context);
                List<Entity> list = level.getEntities(orb, this.getInflatedBB(orb, radius));
                for (Entity entity : list) {
                    if (entity instanceof LivingEntity livingEntity && this.canAttack(livingEntity)) {
                        if (this.shockTick <= 0 && this.hurt(livingEntity, this.damage * (1 + orb.getSize() * 0.1F))) {
                            if (context.hasSkill(SBSkills.CONDUCTORS_DIVIDEND)) {
                                this.giveMana(caster, this.potency(3));
                                this.addSkillBuff(
                                        caster,
                                        SBSkills.CONDUCTORS_DIVIDEND,
                                        BuffCategory.BENEFICIAL,
                                        SkillBuff.SPELL_MODIFIER,
                                        SpellModifier.CONDUCTORS_DIVIDEND,
                                        200
                                );
                            }

                            this.shockTick = 20;
                            this.numShocks++;
                        }
                    }

                    if (context.hasSkill(SBSkills.ELECTRIC_ATTRACTION)
                            && entity instanceof ElectricOrb electricOrb
                            && electricOrb.getOwner() == orb.getOwner()
                            && electricOrb.getHomingTarget() == null
                            && orb.getHomingTarget() == null
                            && electricOrb.tickCount >= 15
                            && orb.tickCount >= 15
                            && orb.getSize() + electricOrb.getSize() <= 3) {
                        orb.setHomingTarget(electricOrb);
                        electricOrb.setHomingTarget(orb);
                    }
                }

                if (context.hasSkill(SBSkills.RESONANCE)) {
                    if (orb.distanceToSqr(caster) <= radius * radius && !this.hasResonance) {
                        this.addSkillBuff(
                                caster,
                                SBSkills.RESONANCE,
                                BuffCategory.BENEFICIAL,
                                SkillBuff.SPELL_MODIFIER,
                                SpellModifier.RESONANCE
                        );
                        this.hasResonance = true;
                    } else if (orb.distanceToSqr(caster) > radius * radius && this.hasResonance) {
                        this.reduceOrRemoveResonance(context);
                        this.hasResonance = false;
                    }

                }

                if (this.canHitEntity(context)) {
                    var contactList = this.getNearbyEntities(Entity.class, orb, 0.3, entity -> (entity instanceof LivingEntity living && this.canAttack(living)) || (entity instanceof ElectricOrb electricOrb && electricOrb.getOwner() == caster && orb.getSpellId() < electricOrb.getSpellId() && orb.getSize() + electricOrb.getSize() <= 3));
                    for (Entity entity : contactList) {
                        if (context.hasSkill(SBSkills.ELECTRIC_ATTRACTION) && entity instanceof ElectricOrb orb1) {
                            this.endSpell();
                            orb1.setDeltaMovement(Vec3.ZERO);
                            orb1.hurtMarked = true;
                            orb1.setSize(orb1.getSize() + orb.getSize());
                        } else if (context.hasSkill(SBSkills.SHOCK_MINE) && entity instanceof LivingEntity) {
                            this.detonate(context);
                        }
                    }
                }
            }

            if (this.shockTick > 0) {
                this.shockTick--;
            }

            int maxShocks = context.hasSkill(SBSkills.PROLONGED_CHARGE) ? 5 : 3;
            if (this.numShocks >= maxShocks) {
                this.endSpell();
            }
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            ElectricOrb orb = this.getOrb(level);
            if (orb == null)
                return;

            orb.discard();
            this.reduceOrRemoveResonance(context);
        }
    }

    @Override
    protected int getDuration(SpellContext context) {
        return context.hasSkill(SBSkills.PROLONGED_CHARGE) ? 300 : super.getDuration(context);
    }

    public void detonate(SpellContext context) {
        Level level = context.getLevel();
        ElectricOrb orb = this.getOrb(level);
        if (orb != null) {
//            List<Entity> list = level.getEntities(orb, this.getInflatedBB(orb, this.getDetectionRadius(context)));
            List<Entity> list = this.getNearbyEntities(Entity.class, orb, this.getDetectionRadius(context), entity -> entity instanceof LivingEntity living && this.canAttack(living) || entity instanceof ElectricOrb electricOrb && electricOrb.getOwner() == orb.getOwner());
            for (Entity entity : list) {
                if (entity instanceof LivingEntity living/* && this.canAttack(living)*/) {
                    this.hurt(living, this.damage * 1.25F * (1 + orb.getSize() * 0.1F));
                }

                if (context.hasSkill(SBSkills.CHAIN_ARC) && entity instanceof ElectricOrb electricOrb/* && electricOrb.getOwner() == orb.getOwner()*/) {
                    this.triggerSpellFX(EffectData.Entity.of(CommonClass.customLocation("stormstrike_impact"), entity.getId(), EntityEffectExecutor.AutoRotate.NONE)
                            .setOffset(0, 0.1, 0).setScale(1.5,1.5,1.5));
                    electricOrb.primeOrb();
                }
            }

            this.endSpell();
        }
    }

    public boolean canHitEntity(SpellContext context) {
        return context.hasSkill(SBSkills.SHOCK_MINE) || context.hasSkill(SBSkills.ELECTRIC_ATTRACTION);
    }

    private void reduceOrRemoveResonance(SpellContext context) {
        LivingEntity caster = context.getCaster();
        var handler = context.getSpellHandler();
        var optional = handler.getSkillBuff(SBSkills.RESONANCE.value());
        if (optional.isPresent() && optional.get().object() instanceof SpellModifier modifier) {
            var skills = context.getSkills();
            if (skills.decrementModifierStacks(modifier)) {
                return;
            }

            this.removeSkillBuff(caster, SBSkills.RESONANCE);
        }
    }

    public int getDetectionRadius(SpellContext context) {
        return context.hasSkill(SBSkills.EXPANDING_FIELD) ? 5 : 3;
    }

    public void setOrb(ElectricOrb orb) {
        this.spellData.set(ORB_ID, orb.getId());
    }

    public ElectricOrb getOrb(Level level) {
        if (this.spellData.get(ORB_ID) == null) return null;
        return (ElectricOrb) level.getEntity(this.spellData.get(ORB_ID));
    }

    @Override
    public int getCastTime(SpellContext context) {
        return context.hasSkill(SBSkills.PLASMA_BALL) ? 60 : super.getCastTime(context);
    }

    @Override
    public int maxCharges(SpellContext context) {
        return 3;
    }

    @Override
    public boolean canCharge(SpellContext context) {
        return context.hasSkill(SBSkills.PLASMA_BALL);
    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

package com.ombremoon.spellbound.common.world.spell.divine;

import com.ombremoon.spellbound.common.init.SBEffects;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.RadialSpell;
import com.ombremoon.spellbound.common.magic.api.buff.BuffCategory;
import com.ombremoon.spellbound.common.magic.api.buff.SkillBuff;
import com.ombremoon.spellbound.common.magic.api.buff.SpellEventListener;
import com.ombremoon.spellbound.common.magic.api.buff.SpellModifier;
import com.ombremoon.spellbound.util.SpellUtil;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public class JebsLambSpell extends AnimatedSpell implements RadialSpell {
    private LivingEntity target;
    private LivingEntity buffRecipient;
    private boolean endlessBlessing;

    public static Builder<JebsLambSpell> createJebsLambBuilder() {
        return createSimpleSpellBuilder(JebsLambSpell.class)
                .fullRecast(false)
                .castCondition((context, spell) -> {
                    Entity target = context.getTarget();
                    if (target instanceof LivingEntity entity) {
                        if (spell.target == entity)
                            return false;

                        spell.target = context.isChoice(SBSkills.BLOOD_OF_THE_LAMB) ? context.getCaster() : entity;
                        spell.buffRecipient = context.isChoice(SBSkills.BLOOD_OF_THE_LAMB) ? entity : context.getCaster();
                        return true;
                    }

                    return false;
                });
    }

    public JebsLambSpell() {
        super(SBSpells.JEBS_LAMB.get(), createJebsLambBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void onSpellStart(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide && (this.canAttack(this.target) || this.isAllied(target))) {
            BuffCategory category = this.isAllied(this.target) ? BuffCategory.BENEFICIAL : BuffCategory.HARMFUL;
            this.addEventBuff(
                    this.target,
                    SBSkills.JEBS_LAMB,
                    category,
                    SpellEventListener.Events.POST_DAMAGE,
                    post -> {
                        float f = context.hasSkill(SBSkills.COMPASSION) ? 0.5F : 0.35F;
                        float damage = post.getOriginalDamage() * f;
                        this.heal(this.buffRecipient, damage);

                        if (context.hasSkill(SBSkills.MASS_AEGIS)) {
                            var list = this.getAlliedEntities(5);
                            for (LivingEntity ally : list) {
                                if (!this.isCaster(ally)) {
                                    this.heal(ally, damage * 0.25F);
                                }
                            }
                        }
                    }
            );

            if (context.hasSkill(SBSkills.ENDLESS_BLESSING)) {
                this.addEventBuff(
                        this.target,
                        SBSkills.ENDLESS_BLESSING,
                        category,
                        SpellEventListener.Events.DEATH,
                        death -> {
                            var list = this.getNearbyEntities(this.target, 4);
                            if (!list.isEmpty()) {
                                this.target = list.getFirst();
                                this.endlessBlessing = true;
                                this.setRemainingTicks(this.getDuration());
                                this.onSpellStart(context);
                            }
                        }
                );
            }

            if (context.hasSkill(SBSkills.REPRISAL)) {
                this.addEventBuff(
                        this.target,
                        SBSkills.REPRISAL,
                        category,
                        SpellEventListener.Events.DEATH,
                        death -> {
                            this.addSkillBuff(
                                    this.buffRecipient,
                                    SBSkills.REPRISAL,
                                    BuffCategory.BENEFICIAL,
                                    SkillBuff.SPELL_MODIFIER,
                                    SpellModifier.REPRISAL,
                                    400
                            );
                        }
                );
            }

            if (context.hasSkill(SBSkills.HEAVY_BURDEN) && context.getActiveSpells() < 2 && !this.endlessBlessing) {
                this.addEventBuff(
                        this.buffRecipient,
                        SBSkills.HEAVY_BURDEN,
                        BuffCategory.BENEFICIAL,
                        SpellEventListener.Events.PRE_DAMAGE,
                        pre -> {
                            float f = pre.getOriginalDamage() * 0.85F;
                            pre.setNewDamage(f);
                            this.target.hurt(pre.getSource(), pre.getOriginalDamage() - f);
                        }
                );
            }
        }
    }

    @Override
    protected void onSpellTick(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (context.hasSkill(SBSkills.MERCY) && this.canAttack(this.target) && this.target.getHealth() <= this.target.getMaxHealth() * 0.2F && !this.hasMercy(this.target)) {
                this.addSkillBuff(
                        this.target,
                        SBSkills.MERCY,
                        BuffCategory.HARMFUL,
                        SkillBuff.MOB_EFFECT,
                        new MobEffectInstance(SBEffects.ROOTED, 60),
                        60
                );
            }

            if (!this.isCaster(this.buffRecipient) && !this.buffRecipient.isAlive()) {
                this.endSpell();
            }
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            this.removeSkillBuff(this.buffRecipient, SBSkills.HEAVY_BURDEN);

            //CHECK ALL SPELLS TO MAKE SURE SKILL BUFFS ARE REMOVED PROPERLY
            this.removeSkillBuff(this.target, SBSkills.JEBS_LAMB, 1);
        }
    }

    @Override
    protected int getDuration(SpellContext context) {
        return context.hasSkill(SBSkills.BLESSED) ? 900 : super.getDuration(context);
    }

    @Override
    public int getSpellNumberCap(SpellContext context) {
        return context.hasSkill(SBSkills.DIVINITY) ? 2 : 1;
    }

    private boolean hasMercy(LivingEntity target) {
        var handler = SpellUtil.getSpellHandler(target);
        return handler.hasSkillBuff(SBSkills.MERCY.value());
    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

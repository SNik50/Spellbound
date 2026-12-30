package com.ombremoon.spellbound.common.world.spell.divine;

import com.ombremoon.spellbound.common.init.SBItems;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.ChanneledSpell;
import com.ombremoon.spellbound.common.magic.api.RadialSpell;
import com.ombremoon.spellbound.common.magic.api.SBAnimation;
import com.ombremoon.spellbound.common.magic.api.buff.*;
import com.ombremoon.spellbound.main.CommonClass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashSet;

public class SpiritLinkSpell extends ChanneledSpell implements RadialSpell {
    public static final ResourceLocation VIGOR = CommonClass.customLocation("vigor");
    public static final ResourceLocation OVERFLOW = CommonClass.customLocation("overflow");
    private LivingEntity target;
    private int endTick;
    private int overflowStacks;

    public static Builder<SpiritLinkSpell> createSpritLinkBuilder() {
        return createChannelledSpellBuilder(SpiritLinkSpell.class)
                .manaTickCost(5.0F)
                .castAnimation((context, spell) -> new SBAnimation("solar_ray_cast", SBAnimation.Type.CAST, true))
                .channelAnimation(context -> new SBAnimation("solar_ray_channel", SBAnimation.Type.CHANNEL, true))
                .stopChannelAnimation(new SBAnimation("solar_ray_end", SBAnimation.Type.CAST, true))
                .castCondition((context, spell) -> {
                    if ((spell.isChoice(SBSkills.SANCTUARY) && context.useCatalyst(SBItems.HOLY_SHARD.get(), spell))) {
                        return true;
                    }

                    double castRange = spell.getCastRange();
                    double range = context.hasSkill(SBSkills.DIVINE_REACH) ? castRange * 2 : castRange;
                    if (spell.getTargetEntity(range) instanceof LivingEntity entity && spell.isAllied(entity)) {
                        spell.target = entity;
                        return true;
                    }

                    return false;
                });
    }

    public SpiritLinkSpell() {
        super(SBSpells.SPIRIT_LINK.get(), createSpritLinkBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void onSpellStart(SpellContext context) {
        super.onSpellStart(context);
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (this.target != null) {
                if (context.hasSkill(SBSkills.VIGOR)) {
                    this.addSkillBuff(
                        this.target,
                        SBSkills.VIGOR,
                        BuffCategory.BENEFICIAL,
                        SkillBuff.ATTRIBUTE_MODIFIER,
                        new ModifierData(Attributes.MOVEMENT_SPEED, new AttributeModifier(VIGOR, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
                    );
                }

                if (this.isChoice(SBSkills.SOUL_INFUSION) && context.hasSkill(SBSkills.ARCANE_SURGE)) {
                    this.addSkillBuff(
                            this.target,
                            SBSkills.ARCANE_SURGE,
                            BuffCategory.BENEFICIAL,
                            SkillBuff.SPELL_MODIFIER,
                            SpellModifier.ARCANE_SURGE
                    );
                } else if (this.isChoice(SBSkills.MARTYRDOM)) {
                    this.addEventBuff(
                            this.target,
                            SBSkills.MARTYRDOM,
                            BuffCategory.BENEFICIAL,
                            SpellEventListener.Events.INCOMING_DAMAGE,
                            incoming -> {
                                float damage = incoming.getOriginalDamage() * 0.5F;
                                incoming.setNewDamage(damage);

                                if (context.hasSkill(SBSkills.SACRED_SHIELD)) {
                                    damage *= 0.5F;
                                }

                                caster.hurt(incoming.getSource(), damage);
                                incoming.cancelEvent();
                            }
                    );
                }
            }
        }
    }

    @Override
    protected void onSpellTick(SpellContext context) {
        super.onSpellTick(context);
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        if (!level.isClientSide && this.tickCount % 20 == 0) {
            var allies = new HashSet<LivingEntity>();
            if (this.hasShard()) {
                allies.addAll(this.getAlliedEntities(5));
            } else {
                Entity target = context.getTarget();
                if (target instanceof LivingEntity livingEntity && this.isAllied(livingEntity) && (!this.isAllied(this.target) || !this.target.is(livingEntity))) {
                    if (this.target != null) {
                        this.removeSkillBuff(this.target, SBSkills.ARCANE_SURGE);
                        this.removeSkillBuff(this.target, SBSkills.MARTYRDOM);
                    }

                    this.target = livingEntity;
                    if (this.isChoice(SBSkills.SOUL_INFUSION) && context.hasSkill(SBSkills.ARCANE_SURGE)) {
                        this.addSkillBuff(
                                this.target,
                                SBSkills.ARCANE_SURGE,
                                BuffCategory.BENEFICIAL,
                                SkillBuff.SPELL_MODIFIER,
                                SpellModifier.ARCANE_SURGE
                        );
                    } else if (this.isChoice(SBSkills.MARTYRDOM)) {
                        this.addEventBuff(
                                this.target,
                                SBSkills.MARTYRDOM,
                                BuffCategory.BENEFICIAL,
                                SpellEventListener.Events.INCOMING_DAMAGE,
                                incoming -> {
                                    float damage = incoming.getOriginalDamage() * 0.5F;
                                    incoming.setNewDamage(damage);

                                    if (context.hasSkill(SBSkills.SACRED_SHIELD)) {
                                        damage *= 0.5F;
                                    }

                                    caster.hurt(incoming.getSource(), damage);
                                    incoming.cancelEvent();
                                }
                        );
                    }

                    allies.add(livingEntity);
                }

                if (target != null) {
                    this.endTick = this.tickCount + 60;
                }

                if (!(target instanceof LivingEntity) && !context.hasSkill(SBSkills.UNBREAKABLE_BOND)) {
                    this.endSpell();
                    return;
                } else if (target == null && context.hasSkill(SBSkills.UNBREAKABLE_BOND) && this.target instanceof LivingEntity) {
                    if (this.tickCount >= this.endTick) {
                        this.endSpell();
                        return;
                    }
                } else if (this.target == null) {
                    this.endSpell();
                    return;
                }

//                allies.add(this.target);
            }

            for (LivingEntity entity : allies) {
                if (this.isChoice(SBSkills.SOUL_INFUSION)) {
                    this.giveMana(entity, potency(5));
                } else if (!this.isChoice(SBSkills.MARTYRDOM)) {
                    if (entity.getHealth() >= entity.getMaxHealth()) {
                        if (context.hasSkill(SBSkills.NOURISHMENT) && entity instanceof Player player) {
                            if (!player.getFoodData().needsFood()) {
                                if (context.hasSkill(SBSkills.OVERFLOW) && this.overflowStacks <= 5) {
                                    if (this.overflowStacks < 5)
                                        this.overflowStacks++;

                                    this.addSkillBuff(
                                            caster,
                                            SBSkills.OVERFLOW,
                                            BuffCategory.BENEFICIAL,
                                            SkillBuff.ATTRIBUTE_MODIFIER,
                                            new ModifierData(Attributes.MAX_HEALTH, new AttributeModifier(OVERFLOW, potency(0.1F) * this.overflowStacks, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)),
                                            200
                                    );
                                }
                            } else {
                                player.getFoodData().eat((int) potency(1), 1.0F);
                                this.overflowStacks = 0;
                            }
                        }
                    } else {
                        this.heal(entity, 1);
                        this.overflowStacks = 0;
                    }
                }
            }
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {
        super.onSpellStop(context);
        Level level = context.getLevel();
        if (!level.isClientSide && this.target != null) {
            this.removeSkillBuff(this.target, SBSkills.VIGOR);
            this.removeSkillBuff(this.target, SBSkills.ARCANE_SURGE);
            this.removeSkillBuff(this.target, SBSkills.MARTYRDOM);
        }
    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

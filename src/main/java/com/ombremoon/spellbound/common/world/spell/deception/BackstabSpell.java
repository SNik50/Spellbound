package com.ombremoon.spellbound.common.world.spell.deception;

import com.ombremoon.spellbound.common.init.*;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.buff.BuffCategory;
import com.ombremoon.spellbound.common.magic.api.buff.ModifierData;
import com.ombremoon.spellbound.common.magic.api.buff.SkillBuff;
import com.ombremoon.spellbound.common.magic.api.buff.SpellEventListener;
import com.ombremoon.spellbound.main.CommonClass;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class BackstabSpell extends AnimatedSpell {
    public static final ResourceLocation EXPOSE_WEAKNESS = CommonClass.customLocation("expose_weakness");
    public static final ResourceLocation SUNDERING_STRIKE = CommonClass.customLocation("sundering_strike");
    private LivingEntity target;
    private Vec3 teleportLocation;

    public static Builder<BackstabSpell> createBackstabSpellBuilder() {
        return createSimpleSpellBuilder(BackstabSpell.class)
                .fullRecast(true)
                .castCondition((context, spell) -> {
                    LivingEntity caster = context.getCaster();
                    Level level = context.getLevel();
                    double range = context.hasSkill(SBSkills.ASSASSINS_STRIDE) ? spell.getCastRange() * 2 : spell.getCastRange();
                    Entity target = spell.getTargetEntity(range);
                    if (!(target instanceof LivingEntity livingEntity && spell.canAttack(livingEntity)))
                        return false;

                    spell.target = livingEntity;
                    Vec3 viewVector = livingEntity.getViewVector(1.0F);
                    Vec3 horizontalView = new Vec3(viewVector.x, 0, viewVector.z);
                    if (horizontalView.lengthSqr() < 1.0E-6)
                        return false;

                    Vec3 behind = horizontalView.normalize().scale(-1);
                    Vec3 candidate = livingEntity.position().add(behind.scale(1.25));
                    BlockPos candidateBlock = BlockPos.containing(candidate);
                    Vec3 teleportLocation = spell.findTeleportLocation(level, caster, candidateBlock, candidate);
                    if (teleportLocation == null)
                        return false;

                    if (context.hasSkill(SBSkills.COUP_DE_GRACE)) {
                        context.useCatalyst(SBItems.FOOL_SHARD.get(), spell);
                    }

                    /*AABB destinationBounds = caster.getBoundingBox().move(teleportLocation.subtract(caster.position()));
                    if (!level.noCollision(caster, destinationBounds) || !level.getWorldBorder().isWithinBounds(destinationBounds))
                        return false;
*/
                    spell.teleportLocation = teleportLocation;
                    return true;
                });
    }

    public BackstabSpell() {
        super(SBSpells.BACKSTAB.get(), createBackstabSpellBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void onSpellStart(SpellContext context) {
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        var handler = context.getSpellHandler();
        if (level.isClientSide)
            return;

        caster.teleportTo(this.teleportLocation.x, this.teleportLocation.y, this.teleportLocation.z);
        if (context.hasSkill(SBSkills.AMBUSH)) {
            this.addEventBuff(
                    caster,
                    SBSkills.AMBUSH,
                    BuffCategory.BENEFICIAL,
                    SpellEventListener.Events.DEALT_DAMAGE_PRE,
                    pre -> {
                        if (pre.getSource().is(DamageTypes.PLAYER_ATTACK)) {
                            pre.setNewDamage(pre.getOriginalDamage() * 1.5F);
                        }
                    },
                    60
            );
        }

        if (context.hasSkill(SBSkills.VANISH) && !handler.isInvisible()) {
            this.addSkillBuff(
                    caster,
                    SBSkills.AMBUSH,
                    BuffCategory.BENEFICIAL,
                    SkillBuff.MOB_EFFECT,
                    new MobEffectInstance(SBEffects.MAGI_INVISIBILITY, 60),
                    60
            );
        }

        if (context.hasSkill(SBSkills.EXPOSE_WEAKNESS)) {
            this.addSkillBuff(
                    this.target,
                    SBSkills.EXPOSE_WEAKNESS,
                    BuffCategory.HARMFUL,
                    SkillBuff.ATTRIBUTE_MODIFIER,
                    new ModifierData(Attributes.ARMOR, new AttributeModifier(EXPOSE_WEAKNESS, -0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)),
                    60
            );
            this.addEventBuff(
                    this.target,
                    SBSkills.EXPOSE_WEAKNESS,
                    BuffCategory.HARMFUL,
                    SpellEventListener.Events.POST_DAMAGE,
                    post -> {
                        Entity source = post.getSource().getEntity();
                        if (source != null && this.isCaster(source)) {
                            this.removeSkillBuff(this.target, SBSkills.EXPOSE_WEAKNESS);
                        }
                    },
                    60
            );
        }

        if (context.hasSkill(SBSkills.RELENTLESS_PURSUIT)) {
            this.addEventBuff(
                    this.target,
                    SBSkills.RELENTLESS_PURSUIT,
                    BuffCategory.HARMFUL,
                    SpellEventListener.Events.DEATH,
                    death -> {
                        Entity source = death.getSource().getEntity();
                        if (source != null && this.isCaster(source)) {
                            this.giveMana(caster, this.getManaCost());
                        }
                    },
                    60
            );
        }

        if (this.hasOnHitSkill(context)) {
            this.addEventBuff(
                caster,
                SBSkills.BACKSTAB,
                BuffCategory.BENEFICIAL,
                SpellEventListener.Events.ATTACK_POST,
                attack -> {
                    Entity target = attack.getTarget();
                    if (this.target == target) {
                        if (context.hasSkill(SBSkills.KNOCK_OUT)) {
                            this.addSkillBuff(
                                    this.target,
                                    SBSkills.KNOCK_OUT,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.MOB_EFFECT,
                                    new MobEffectInstance(SBEffects.SLEEP, 100),
                                    100
                            );
                        }

                        if (context.hasSkill(SBSkills.HAMSTRING)) {
                            this.addSkillBuff(
                                    this.target,
                                    SBSkills.HAMSTRING,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.MOB_EFFECT,
                                    new MobEffectInstance(SBEffects.ROOTED, 40),
                                    40
                            );
                        }

                        if (context.hasSkill(SBSkills.SUNDERING_STRIKE)) {
                            this.addSkillBuff(
                                    this.target,
                                    SBSkills.SUNDERING_STRIKE,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.ATTRIBUTE_MODIFIER,
                                    new ModifierData(SBAttributes.ATTACK_POWER, new AttributeModifier(SUNDERING_STRIKE, -0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)),
                                    100
                            );
                        }

                        if (context.hasSkill(SBSkills.BACKSTEP)) {
                            BlockPos pos = context.getBlockPos();
                            caster.teleportTo(pos.getX(), pos.getY() + 1, pos.getZ());
                        }
                    }
                },
                20
            );
        }

        if (this.hasShard()) {
            this.hurt(this.target, (this.target.getMaxHealth() - this.target.getHealth()) * 0.5F);
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {

    }

    private boolean hasOnHitSkill(SpellContext context) {
        return context.hasSkill(SBSkills.KNOCK_OUT) || context.hasSkill(SBSkills.HAMSTRING) || context.hasSkill(SBSkills.BACKSTEP) || context.hasSkill(SBSkills.SUNDERING_STRIKE);
    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

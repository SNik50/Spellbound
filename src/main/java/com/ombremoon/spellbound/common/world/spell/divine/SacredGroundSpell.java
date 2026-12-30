package com.ombremoon.spellbound.common.world.spell.divine;

import com.ombremoon.spellbound.common.init.*;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.RadialSpell;
import com.ombremoon.spellbound.common.magic.api.buff.*;
import com.ombremoon.spellbound.common.magic.sync.SpellDataKey;
import com.ombremoon.spellbound.common.magic.sync.SyncedSpellData;
import com.ombremoon.spellbound.common.world.entity.spell.SacredGround;
import com.ombremoon.spellbound.main.CommonClass;
import com.ombremoon.spellbound.util.EntityUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.tslat.smartbrainlib.util.RandomUtil;

public class SacredGroundSpell extends AnimatedSpell {
    public static final ResourceLocation BENEDICTION = CommonClass.customLocation("benediction");
    public static final ResourceLocation INQUISITION = CommonClass.customLocation("inquisition");
    private static final SpellDataKey<Integer> GROUND_ID = SyncedSpellData.registerDataKey(SacredGroundSpell.class, SBDataTypes.INT.get());

    public static Builder<SacredGroundSpell> createSacredGroundBuilder() {
        return createSimpleSpellBuilder(SacredGroundSpell.class)
                .duration(300)
                .fullRecast(true)
                .castCondition((context, spell) -> context.getCaster().onGround());
    }

    public SacredGroundSpell() {
        super(SBSpells.SACRED_GROUND.get(), createSacredGroundBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void defineSpellData(SyncedSpellData.Builder builder) {
        super.defineSpellData(builder);
        builder.define(GROUND_ID, 0);
    }

    @Override
    protected void onSpellStart(SpellContext context) {
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        if (!level.isClientSide()) {
            this.summonEntity(context, SBEntities.SACRED_GROUND.get(), caster.position(), ground -> {
                if (context.hasSkill(SBSkills.HALLOWED_SOIL)) {
                    ground.setExpanded(true);
                }


                this.setGround(ground);
                ground.captureEntities(this, ground.getBoundingBox());
            });

            if (context.hasSkill(SBSkills.JUDGEMENT)) {
                context.useCatalyst(SBItems.HOLY_SHARD.get(), this);
            }
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            SacredGround ground = this.getGround(level);
            if (ground == null)
                return;

            for (int i : ground.getEntitiesOnSacredGround()) {
                Entity entity = level.getEntity(i);
                if (entity instanceof LivingEntity living) {
                    this.removeSacredGroundEffects(context, living);
                    if (this.hasShard()) {
                        if (this.canAttack(living)) {
                            this.hurt(living, SBDamageTypes.HOLY, 5);
                        } else if (this.isAllied(living)) {
                            this.heal(living, living.getMaxHealth() / 2);
                        }
                    }
                }
            }

            ground.discard();
        }
    }

    @Override
    protected int getDuration(SpellContext context) {
        int duration = super.getDuration(context);
        return context.hasSkill(SBSkills.LINGERING_LIGHT) ? duration * 2 : duration;
    }

    @Override
    public boolean canAttack(LivingEntity entity) {
        return super.canAttack(entity) && EntityUtil.isDivineAttackable(entity);
    }

    public void addSacredGroundEffects(SpellContext context, LivingEntity entity) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (this.isAllied(entity)) {
                this.addSkillBuff(
                        entity,
                        SBSkills.SACRED_GROUND,
                        BuffCategory.BENEFICIAL,
                        SkillBuff.SPELL_MODIFIER,
                        context.hasSkill(SBSkills.STRENGTH_FROM_WITHIN) ? SpellModifier.STRENGTH_FROM_WITHIN : SpellModifier.SACRED_GROUND_POTENCY
                );
                this.addSkillBuff(
                        entity,
                        SBSkills.SACRED_GROUND,
                        BuffCategory.BENEFICIAL,
                        SkillBuff.SPELL_MODIFIER,
                        SpellModifier.SACRED_GROUND_MANA
                );

                if (context.hasSkill(SBSkills.BENEDICTION)) {
                    this.addSkillBuff(
                            entity,
                            SBSkills.BENEDICTION,
                            BuffCategory.BENEFICIAL,
                            SkillBuff.ATTRIBUTE_MODIFIER,
                            new ModifierData(SBAttributes.MANA_REGEN, new AttributeModifier(BENEDICTION, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
                    );
                }

                if (context.hasSkill(SBSkills.PROTECTIVE_WARD)) {
                    this.addEventBuff(
                            entity,
                            SBSkills.PROTECTIVE_WARD,
                            BuffCategory.BENEFICIAL,
                            SpellEventListener.Events.PRE_DAMAGE,
                            pre -> pre.setNewDamage(pre.getOriginalDamage() * 0.2F)
                    );
                }

                if (context.hasSkill(SBSkills.ABSOLUTION)) {
                    this.cleanse(entity, 0, MobEffectCategory.HARMFUL);
                }
            } else if (this.canAttack(entity)) {
                if (context.hasSkill(SBSkills.INQUISITION)) {
                    this.addSkillBuff(
                            entity,
                            SBSkills.INQUISITION,
                            BuffCategory.HARMFUL,
                            SkillBuff.ATTRIBUTE_MODIFIER,
                            new ModifierData(SBAttributes.ATTACK_POWER, new AttributeModifier(INQUISITION, -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
                    );
                    this.addEventBuff(
                            entity,
                            SBSkills.INQUISITION,
                            BuffCategory.HARMFUL,
                            SpellEventListener.Events.PRE_DAMAGE,
                            pre -> {
                                if (isSpellDamage(pre.getSource())) {
                                    pre.setNewDamage(pre.getOriginalDamage() * 1.2F);
                                }
                            }
                    );
                }

                if (context.hasSkill(SBSkills.CONDEMN)) {
                    this.addSkillBuff(
                            entity,
                            SBSkills.CONDEMN,
                            BuffCategory.HARMFUL,
                            SkillBuff.MOB_EFFECT,
                            new MobEffectInstance(SBEffects.SILENCED, -1)
                    );
                }
            }
        }
    }

    public void tickSacredGroundEffects(SpellContext context, LivingEntity entity) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (this.isAllied(entity)) {
                if (context.hasSkill(SBSkills.PROTECTIVE_WARD) && RandomUtil.fiftyFifty()) {
                    this.heal(entity, 1.0F);
                }
            } else if (context.hasSkill(SBSkills.REPEL_DARKNESS) && this.canAttack(entity)) {
                this.hurt(entity, SBDamageTypes.HOLY, 2.0F);
            }
        }
    }

    public void removeSacredGroundEffects(SpellContext context, LivingEntity entity) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (this.isAllied(entity)) {
                this.removeSkillBuff(entity, SBSkills.SACRED_GROUND);
                this.removeSkillBuff(entity, SBSkills.BENEDICTION);
                this.removeSkillBuff(entity, SBSkills.PROTECTIVE_WARD);
            } else if (this.canAttack(entity)) {
                this.removeSkillBuff(entity, SBSkills.INQUISITION);
                this.removeSkillBuff(entity, SBSkills.CONDEMN);
            }
        }
    }

    public void setGround(SacredGround ground) {
        this.spellData.set(GROUND_ID, ground.getId());
    }

    public SacredGround getGround(Level level) {
        if (this.spellData.get(GROUND_ID) == null) return null;
        return (SacredGround) level.getEntity(this.spellData.get(GROUND_ID));
    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

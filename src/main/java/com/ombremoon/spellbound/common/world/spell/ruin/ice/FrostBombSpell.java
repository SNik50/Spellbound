package com.ombremoon.spellbound.common.world.spell.ruin.ice;

import com.ombremoon.spellbound.common.init.*;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.SpellPath;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.buff.BuffCategory;
import com.ombremoon.spellbound.common.magic.api.buff.ModifierData;
import com.ombremoon.spellbound.common.magic.api.buff.SkillBuff;
import com.ombremoon.spellbound.common.magic.api.buff.SpellEventListener;
import com.ombremoon.spellbound.common.magic.sync.SpellDataKey;
import com.ombremoon.spellbound.common.magic.sync.SyncedSpellData;
import com.ombremoon.spellbound.common.world.SpellDamageSource;
import com.ombremoon.spellbound.common.world.effect.SBEffect;
import com.ombremoon.spellbound.common.world.entity.spell.ElectricOrb;
import com.ombremoon.spellbound.common.world.spell.ruin.shock.ElectricOrbSpell;
import com.ombremoon.spellbound.main.CommonClass;
import com.ombremoon.spellbound.util.SpellUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.UnknownNullability;

import java.util.ArrayList;
import java.util.List;

public class FrostBombSpell extends AnimatedSpell {
    private static final SpellDataKey<Integer> TARGET_ID = SyncedSpellData.registerDataKey(FrostBombSpell.class, SBDataTypes.INT.get());
    public static final ResourceLocation NUMBING_COLD = CommonClass.customLocation("numbing_cold");
    public static final ResourceLocation ABSOLUTE_ZERO = CommonClass.customLocation("absolute_zero");
    public static final ResourceLocation CRYSTALLIZE = CommonClass.customLocation("crystallize");
    private final List<LivingEntity> targets = new ArrayList<>();
    private int iceCharges;
    private float tickDamage;

    public static Builder<FrostBombSpell> createFrostBombBuilder() {
        return createSimpleSpellBuilder(FrostBombSpell.class)
                .duration(120)
                .baseDamage(3)
                .skipEndOnRecast()
                .fullRecast(context -> context.isChoice(SBSkills.ICE_FLOW))
                .castCondition((context, frostBombSpell) -> {
                    Level level = context.getLevel();
                    if (context.isChoice(SBSkills.ICE_FLOW) && context.useCatalyst(SBItems.FROZEN_SHARD.get())) {
                        var list = frostBombSpell.getAttackableEntities(5);
                        if (!list.isEmpty()) {
                            frostBombSpell.targets.addAll(list);
                            return true;
                        }
                    } else {
                        Entity target = context.getTarget();
                        if (context.hasSkill(SBSkills.ICE_CHARGE) && frostBombSpell.iceCharges < 3 && frostBombSpell.getTarget(level) == target) {
                            frostBombSpell.iceCharges++;
                            return true;
                        } else if (target instanceof LivingEntity livingEntity && frostBombSpell.canAttack(context, livingEntity)) {
                            if (context.hasSkill(SBSkills.HOWLING_BLAST) && livingEntity.hasEffect(SBEffects.FROZEN)) {
                                frostBombSpell.detonate(context, livingEntity, context.hasSkill(SBSkills.ARCTIC_SNAP));
                                livingEntity.removeEffect(SBEffects.FROZEN);
                                return false;
                            }

                            frostBombSpell.setTarget(livingEntity);
                            return true;
                        }
                    }

                    return false;
                });
    }

    //VFX: "frost_bomb" normal bomb, "shatter_crystal_explosion", /minecraft/textures/misc/powder_snow_outline.png for target

    public FrostBombSpell() {
        super(SBSpells.FROST_BOMB.get(), createFrostBombBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void defineSpellData(SyncedSpellData.Builder builder) {
        super.defineSpellData(builder);
        builder.define(TARGET_ID, 0);
    }

    @Override
    public @UnknownNullability CompoundTag saveData(CompoundTag compoundTag) {
        CompoundTag nbt = super.saveData(compoundTag);
        nbt.putInt("targetID", this.spellData.get(TARGET_ID));
        nbt.putInt("iceCharges", this.iceCharges);
        return nbt;
    }

    @Override
    public void loadData(CompoundTag nbt) {
        super.loadData(nbt);
        this.spellData.set(TARGET_ID, nbt.getInt("targetID"));
        this.iceCharges = nbt.getInt("iceCharges");
    }

    @Override
    protected void onSpellStart(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            this.tickDamage = this.getBaseDamage() * (1 + 0.2F * this.iceCharges);
            if (context.hasSkill(SBSkills.BITING_COLD))
                this.tickDamage *= 1.5F;

            LivingEntity target = this.getTarget(level);
            if (target != null)
                this.targets.add(target);

            if (this.iceCharges <= 0) {
                for (LivingEntity entity : this.targets) {
                    if (this.canAttack(context, entity)) {
                        if (context.hasSkill(SBSkills.NUMBING_COLD)) {
                            this.addSkillBuff(
                                    entity,
                                    SBSkills.NUMBING_COLD,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.ATTRIBUTE_MODIFIER,
                                    new ModifierData(SBAttributes.ATTACK_POWER, new AttributeModifier(NUMBING_COLD, -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
                            );
                        }
                        if (context.hasSkill(SBSkills.ABSOLUTE_ZERO)) {
                            this.addSkillBuff(
                                    entity,
                                    SBSkills.ABSOLUTE_ZERO,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.ATTRIBUTE_MODIFIER,
                                    new ModifierData(SBAttributes.FROST_SPELL_RESIST, new AttributeModifier(ABSOLUTE_ZERO, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
                            );
                        }
                        if (context.hasSkill(SBSkills.CRYSTALLIZE)) {
                            this.addSkillBuff(
                                    entity,
                                    SBSkills.CRYSTALLIZE,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.ATTRIBUTE_MODIFIER,
                                    new ModifierData(Attributes.ARMOR, new AttributeModifier(CRYSTALLIZE, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
                            );
                        }
                        if (context.hasSkill(SBSkills.WRATH_OF_THE_NORTH)) {
                            this.addEventBuff(
                                    entity,
                                    SBSkills.WRATH_OF_THE_NORTH,
                                    BuffCategory.HARMFUL,
                                    SpellEventListener.Events.POST_DAMAGE,
                                    post -> {
                                        Entity attacker = post.getSource().getEntity();
                                        boolean flag = post.getSource() instanceof SpellDamageSource source && source.isSpell(this);
                                        if (attacker != null && this.isCaster(attacker) && !flag) {
                                            this.endSpell();
                                        }
                                    }
                            );
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void onSpellTick(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            if (this.tickCount <= this.getDuration(context) - 20 && this.tickCount % 20 == 0) {
                List<LivingEntity> list = new ArrayList<>();
                for (LivingEntity target : this.targets) {
                    if (this.canAttack(context, target)) {
                        this.hurt(target);
                    } else {
                        list.add(target);
                    }
                }

                this.targets.removeAll(list);
                if (this.targets.isEmpty())
                    this.endSpell();
            } else if (context.hasSkill(SBSkills.WINTERS_GRASP) && this.iceCharges > 0 && this.tickCount == this.getDuration(context) - 1 && this.getTarget(level) instanceof LivingEntity entity) {
                this.setRemainingTicks(this.getDuration(context));
                this.detonate(context, entity, false);
                this.iceCharges--;
            }
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            for (LivingEntity target : this.targets) {
                if (this.canAttack(context, target)) {
                    this.detonate(context, target, context.hasSkill(SBSkills.ARCTIC_SNAP));
                }
            }
        }
    }

    private void detonate(SpellContext context, LivingEntity target, boolean endSpell) {
        float damage = this.tickDamage * 1.25F;
        if (endSpell) {
            var skills = context.getSkills();
            damage += skills.getPathLevel(SpellPath.RUIN) * 0.5F * this.iceCharges;
        }

        var list = this.getAttackableEntities(target, 3);
        for (LivingEntity entity : list) {
            this.hurt(entity, damage);
        }
    }

    @Override
    protected int getDuration(SpellContext context) {
        int duration = super.getDuration(context);
        return context.hasSkill(SBSkills.BITING_COLD) ? (int) (duration * 1.5F) : duration;
    }

    public boolean canAttack(SpellContext context, LivingEntity entity) {
        return(SpellUtil.isSummonOf(entity, context.getCaster()) && entity.isAlive())|| this.canAttack(entity);
    }

    public void setTarget(LivingEntity target) {
        this.spellData.set(TARGET_ID, target.getId());
    }

    public LivingEntity getTarget(Level level) {
        if (this.spellData.get(TARGET_ID) == null) return null;
        return (LivingEntity) level.getEntity(this.spellData.get(TARGET_ID));
    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

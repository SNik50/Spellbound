package com.ombremoon.spellbound.common.world.effect;

import com.ombremoon.spellbound.common.init.SBDamageTypes;
import com.ombremoon.spellbound.common.init.SBEffects;
import com.ombremoon.spellbound.util.SpellUtil;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

public class DiseaseEffect extends SBEffect {
    public DiseaseEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean applyEffectTick(LivingEntity livingEntity, int amplifier) {
        LivingEntity owner;
        Level level = livingEntity.level();
        MobEffectInstance instance = livingEntity.getEffect(SBEffects.DISEASE);
        if (instance instanceof SBEffectInstance effectInstance) {
            owner = effectInstance.getCauseEntity();
        } else {
            owner = null;
        }

        livingEntity.hurt(SpellUtil.damageSource(level, SBDamageTypes.DISEASE, owner, owner), 1.0F);

        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, livingEntity.getBoundingBox().inflate(4), living -> living != livingEntity && !SpellUtil.IS_ALLIED.test(owner, living) && !living.hasEffect(SBEffects.DISEASE));
        for (LivingEntity living : list) {
            living.addEffect(new SBEffectInstance(owner, SBEffects.DISEASE, 100));
        }

        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        int i = 25 >> amplifier;
        return i > 0 ? duration % i == 0 : true;
    }
}

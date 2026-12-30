package com.ombremoon.spellbound.common.magic;

import net.minecraft.world.entity.LivingEntity;

public interface ISpellCaster {

    default LivingEntity getCaster() {
        return (LivingEntity) this;
    }
}

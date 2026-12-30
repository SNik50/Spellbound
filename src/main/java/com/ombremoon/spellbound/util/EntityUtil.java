package com.ombremoon.spellbound.util;

import com.ombremoon.spellbound.common.init.SBData;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.Tags;

public class EntityUtil {

    public static boolean isBoss(Entity entity) {
        return entity.getType().is(Tags.EntityTypes.BOSSES);
    }

    public static boolean isUndead(Entity entity) {
        return entity.getType().is(EntityTypeTags.UNDEAD);
    }

    public static boolean isDivineAttackable(Entity entity) {
        return entity.getType().is(EntityTypeTags.UNDEAD) || entity instanceof Monster;
    }

    public static void reflectProjectile(Entity newOwner, Projectile projectile) {
        projectile.setOwner(newOwner);
        projectile.setData(SBData.DEFLECTED, true);

        double factor = -1;
        if (projectile instanceof AbstractArrow) {
            factor = 5;
        }

        projectile.setDeltaMovement(projectile.getDeltaMovement().scale(factor));
    }

    public static boolean isMoving(LivingEntity entity) {
        return entity.xo != entity.getX() || entity.yo != entity.getY() || entity.zo != entity.getZ();
    }
}

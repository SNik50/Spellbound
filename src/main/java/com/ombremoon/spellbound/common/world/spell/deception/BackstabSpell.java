package com.ombremoon.spellbound.common.world.spell.deception;

import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BackstabSpell extends AnimatedSpell {
    private Vec3 teleportLocation;

    public static Builder<BackstabSpell> createBackstabSpellBuilder() {
        return createSimpleSpellBuilder(BackstabSpell.class)
                .fullRecast(true)
                .castCondition((context, spell) -> {
                    LivingEntity caster = context.getCaster();
                    Level level = context.getLevel();
                    Entity target = context.getTarget();
                    if (target == null)
                        return false;

                    Vec3 behind = Vec3.directionFromRotation(0, target.getYRot()).multiply(-1, 0, -1);

                    AABB targetBounds = target.getBoundingBox();
                    double targetRadius = targetBounds.getXsize() * Math.abs(behind.x) / 2
                            + targetBounds.getZsize() * Math.abs(behind.z) / 2;
                    Vec3 candidate = targetBounds.getBottomCenter().add(behind.scale(targetRadius + caster.getBbWidth() / 2 + 0.1));
                    BlockPos candidateBlock = BlockPos.containing(candidate);
                    Vec3 teleportLocation = spell.findTeleportLocation(level, caster, candidateBlock, candidate);
                    if (teleportLocation == null)
                        return false;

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
        if (!level.isClientSide) {
            caster.teleportTo(this.teleportLocation.x, this.teleportLocation.y, this.teleportLocation.z);
        }
    }

    @Override
    protected void onSpellStop(SpellContext context) {

    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

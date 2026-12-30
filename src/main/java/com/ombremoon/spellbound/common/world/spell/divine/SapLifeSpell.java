package com.ombremoon.spellbound.common.world.spell.divine;

import com.ombremoon.spellbound.common.init.SBBlocks;
import com.ombremoon.spellbound.common.init.SBEffects;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.RadialSpell;
import com.ombremoon.spellbound.common.magic.api.buff.BuffCategory;
import com.ombremoon.spellbound.common.magic.api.buff.SkillBuff;
import com.ombremoon.spellbound.common.magic.api.buff.SpellModifier;
import com.ombremoon.spellbound.common.world.block.BlightedSoilBlock;
import com.ombremoon.spellbound.common.world.block.entity.BlightedSoilBlockEntity;
import com.ombremoon.spellbound.main.CommonClass;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SapLifeSpell extends AnimatedSpell {

    public static Builder<SapLifeSpell> createSapLifeBuilder() {
        return createSimpleSpellBuilder(SapLifeSpell.class)
                .manaCost(20)
                .negativeScaling();
    }

    public SapLifeSpell() {
        super(SBSpells.SAP_LIFE.get(), createSapLifeBuilder());
    }

    @Override
    public void registerSkillTooltips() {
    }

    @Override
    protected void onSpellStart(SpellContext context) {
        Level level = context.getLevel();
        if (level.isClientSide)
            return;

        LivingEntity caster = context.getCaster();
        int radius = context.hasSkill(SBSkills.DEFORESTATION) ? 6 : 4;
        int destroyed = 0;
        int woodDestroyed = 0;
        BlockPos center = caster.blockPosition();

        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            double distanceSq = pos.distSqr(center);
            if (distanceSq > radius * radius)
                continue;

            BlockState state = level.getBlockState(pos);
            boolean flower = state.is(BlockTags.FLOWERS);
            boolean wood = state.is(BlockTags.LOGS);
            boolean leaves = state.is(BlockTags.LEAVES);
            boolean shortGrass = state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(BlockTags.SAPLINGS);
            boolean tallGrass = state.is(Blocks.TALL_GRASS) || state.is(Blocks.LARGE_FERN);
            boolean grassBlock = state.is(Blocks.GRASS_BLOCK);
            boolean vegetation = flower
                    || leaves
                    || shortGrass
                    || tallGrass
                    || state.is(BlockTags.REPLACEABLE_BY_TREES) && !state.is(Blocks.DEAD_BUSH)
                    || state.is(BlockTags.BEE_GROWABLES);

            if (flower) {
                BlockState blockState = Blocks.DEAD_BUSH.defaultBlockState();
                if (context.hasSkill(SBSkills.WITHERED) && level.random.nextFloat() < 0.10F) {
                    blockState = Blocks.WITHER_ROSE.defaultBlockState();
                }

                level.setBlockAndUpdate(pos, blockState);
                destroyed++;
                continue;
            }

            if (wood) {
                woodDestroyed++;
                level.setBlockAndUpdate(pos, Blocks.COARSE_DIRT.defaultBlockState());
                destroyed++;
                continue;
            }

            if (leaves) {
                level.setBlockAndUpdate(pos, Blocks.MANGROVE_LEAVES.defaultBlockState());
                destroyed++;
                continue;
            }

            if (shortGrass) {
                level.setBlockAndUpdate(pos, Blocks.DEAD_BUSH.defaultBlockState());
                destroyed++;
                continue;
            }

            if (grassBlock) {
                BlockState blockState = Blocks.DIRT.defaultBlockState();
                if (context.hasSkill(SBSkills.BLIGHTED_SOIL) && level.random.nextFloat() < 0.25F) {
                    blockState = SBBlocks.BLIGHTED_SOIL.get().defaultBlockState();
                }

                if (level.setBlockAndUpdate(pos, blockState)) {
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof BlightedSoilBlockEntity blightedSoil) {
                        blightedSoil.setOwner(caster, false, false);
                    }
                    destroyed++;
                }
            } else if (vegetation) {
                level.destroyBlock(pos, false);
                destroyed++;
            }
        }

        int healedBlocks = destroyed / 10;
        float healingAmount = this.getModifiedHeal(healedBlocks);
        int excessHealth = (int) Math.max(0, healingAmount - (caster.getMaxHealth() - caster.getHealth()));
        if (healingAmount > 0.0F)
            this.heal(caster, healedBlocks);

        if (context.hasSkill(SBSkills.BIO_FUEL) && excessHealth > 0.0F) {
            for (int i = 0; i < Math.min(excessHealth, 5); i++) {
                this.addSkillBuff(
                        caster,
                        SBSkills.BIO_FUEL,
                        BuffCategory.BENEFICIAL,
                        SkillBuff.SPELL_MODIFIER,
                        context.hasSkill(SBSkills.OVERCHARGE)
                                ? SpellModifier.OVERCHARGE
                                : SpellModifier.BIO_FUEL,
                        200
                );
            }
        }

        if (context.hasSkill(SBSkills.ROTTING_HEART) && woodDestroyed > 0) {
            for (int i = 0; i < Math.min(woodDestroyed, 5); i++) {
                this.addSkillBuff(
                        caster,
                        SBSkills.ROTTING_HEART,
                        BuffCategory.BENEFICIAL,
                        SkillBuff.SPELL_MODIFIER,
                        SpellModifier.ROTTING_HEART,
                        200
                );
            }
        }

        if (context.hasSkill(SBSkills.EXTINCTION)) {
            for (LivingEntity entity : this.getAttackableEntities(radius)) {
                float drain = entity.getMaxHealth() * 0.15F;
                if (this.hurt(entity, drain)) {
                    this.heal(caster, drain);

                    if (context.hasSkill(SBSkills.RAVENOUS) && entity.isDeadOrDying()) {
                        this.giveMana(caster, this.getManaCost(context));
                    }
                }
            }
        }

        level.playSound(null, center, SoundEvents.WITHER_AMBIENT,
                SoundSource.PLAYERS, 0.5F, 0.7F);
    }

    @Override
    protected void onSpellStop(SpellContext context) {

    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

package com.ombremoon.spellbound.common.world.block.entity;

import com.ombremoon.spellbound.common.init.SBBlockEntities;
import com.ombremoon.spellbound.common.init.SBEffects;
import com.ombremoon.spellbound.common.init.SBSkills;
import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.BuildUpEffect;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.buff.BuffCategory;
import com.ombremoon.spellbound.common.magic.api.buff.SkillBuff;
import com.ombremoon.spellbound.common.magic.api.buff.SpellModifier;
import com.ombremoon.spellbound.common.world.spell.divine.SapLifeSpell;
import com.ombremoon.spellbound.main.Constants;
import com.ombremoon.spellbound.util.SpellUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class BlightedSoilBlockEntity extends BlockEntity {
    private UUID spellOwner;

    public BlightedSoilBlockEntity(BlockPos pos, BlockState blockState) {
        super(SBBlockEntities.BLIGHTED_SOIL.get(), pos, blockState);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.spellOwner != null) {
            tag.putUUID("Owner", this.spellOwner);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("Owner")) {
            this.spellOwner = tag.getUUID("Owner");
        }
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (this.spellOwner != null) {
            tag.putUUID("Owner", this.spellOwner);
        }

        return tag;
    }

    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (this.spellOwner != null) {
            Player player = level.getPlayerByUUID(this.spellOwner);
            if (player != null && !entity.is(player)) {
                SapLifeSpell spell = this.createSpell(player);
                if (!level.isClientSide && spell != null && entity instanceof LivingEntity livingEntity) {
                    SpellContext context = spell.getContext();
                    if (spell.canAttack(livingEntity)) {
                        livingEntity.makeStuckInBlock(state, new Vec3(0.8F, 0.75F, 0.8F));

                        if (context.hasSkill(SBSkills.PESTILENCE) && livingEntity.tickCount % 20 == 0 && spell.incrementEffect(livingEntity, BuildUpEffect.DISEASE, 10) && livingEntity.hasEffect(SBEffects.DISEASE)) {
                            spell.addSkillBuff(
                                    livingEntity,
                                    SBSkills.BLACK_LUNG,
                                    BuffCategory.HARMFUL,
                                    SkillBuff.SPELL_MODIFIER,
                                    SpellModifier.BLACK_LUNG,
                                    200
                            );
                        }
                    }
                }
            }
        } else if (entity instanceof LivingEntity livingEntity) {
            entity.makeStuckInBlock(state, new Vec3(0.85F, 0.75, 0.85));
            if (livingEntity.tickCount % 20 == 0){
                var effects = SpellUtil.getSpellEffects(livingEntity);
               effects.incrementBuildEffects(null, BuildUpEffect.DISEASE, 10);
            }
        }
    }

    private SapLifeSpell createSpell(Player player) {
        return SBSpells.SAP_LIFE.get().createSpellWithData(player);
    }

    @Nullable
    public UUID getOwner() {
        return this.spellOwner;
    }

    public void setOwner(LivingEntity owner, boolean harmful, boolean canFreeze) {
        this.spellOwner = owner.getUUID();
        this.setChanged();
    }
}

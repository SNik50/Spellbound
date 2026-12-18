package com.ombremoon.spellbound.common.world.spell.divine;

import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class JebsLambSpell extends AnimatedSpell {
    private final List<LivingEntity> targets = new ArrayList<>();

    public static Builder<JebsLambSpell> createJebsLambBuilder() {
        return createSimpleSpellBuilder(JebsLambSpell.class)
                .fullRecast(false)
                /*.castCondition((context, spell) -> {
                    if ()
                })*/;
    }

    public JebsLambSpell() {
        super(SBSpells.JEBS_LAMB.get(), createJebsLambBuilder());
    }

    @Override
    public void registerSkillTooltips() {

    }

    @Override
    protected void onSpellStart(SpellContext context) {
        LivingEntity caster = context.getCaster();
        Level level = context.getLevel();
        if (!level.isClientSide) {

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

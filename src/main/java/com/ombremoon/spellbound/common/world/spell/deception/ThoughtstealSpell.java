package com.ombremoon.spellbound.common.world.spell.deception;

import com.ombremoon.spellbound.common.init.SBSpells;
import com.ombremoon.spellbound.common.magic.ISpellCaster;
import com.ombremoon.spellbound.common.magic.SpellContext;
import com.ombremoon.spellbound.common.magic.api.AbstractSpell;
import com.ombremoon.spellbound.common.magic.api.AnimatedSpell;
import com.ombremoon.spellbound.common.magic.api.SpellType;
import com.ombremoon.spellbound.util.SpellUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public class ThoughtstealSpell extends AnimatedSpell {
    private LivingEntity target;
    private SpellType<?> stolenSpell;

    public static Builder<ThoughtstealSpell> createThoughtstealBuilder() {
        return createSimpleSpellBuilder(ThoughtstealSpell.class)
                .castCondition((context, spell) -> {
                    if (context.getTarget() instanceof ISpellCaster caster) {
                        LivingEntity targetCaster = caster.getCaster();
                        var handler = SpellUtil.getSpellHandler(targetCaster);
                        spell.stolenSpell = handler.getSelectedSpell();
                        spell.target = targetCaster;
                        return spell.stolenSpell != null;
                    }

                    return false;
                });
    }

    public ThoughtstealSpell() {
        super(SBSpells.THOUGHTSTEAL.get(), createThoughtstealBuilder());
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

//        handler.setSelectedSpell();
    }

    @Override
    protected void onSpellStop(SpellContext context) {

    }

    @Override
    public boolean inTestingPhase() {
        return true;
    }
}

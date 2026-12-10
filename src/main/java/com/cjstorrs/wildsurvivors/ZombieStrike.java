package com.cjstorrs.wildsurvivors;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoZombie;

// The vanilla bite handler casts every human target to the local player class.
@Patch(className = "zombie.ai.states.AttackState", methodName = "triggerPlayerReaction", strictMatch = true)
public final class ZombieStrike {
    @Patch.OnEnter(skipOn = true)
    public static boolean intercept(@Patch.Argument(0) String reaction, @Patch.Argument(1) IsoGameCharacter attacker) {
        if (!(attacker instanceof IsoZombie zombie) || !(zombie.getTarget() instanceof WildSurvivor survivor)) return false;
        survivor.receiveBite(zombie);
        return true;
    }
}

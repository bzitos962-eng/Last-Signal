package lastsignal;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A mae de quem joga: so existe na casa dela, no final de quem escapa. No filme quem comanda e a cena. */
public class Mae extends Mob {
	/** so na tela: 0 a 1, o braco servindo o cafe, a mao no peito de quem se preocupa; e se o bule esta na mao */
	public float serveAntes, serve, afligeAntes, aflige;
	public boolean bule;

	public Mae(EntityType<? extends Mae> t, Level m) {
		super(t, m);
		setPersistenceRequired();
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10, 1));
	}

	@Override
	public boolean hurt(DamageSource s, float q) {
		return s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(s, q);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}
}

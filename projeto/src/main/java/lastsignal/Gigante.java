package lastsignal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** O que mora no fundo da lagoa. Nunca aparece inteiro: so um vulto passando, uma mao na beirada do poco, ou o olho la embaixo. */
public class Gigante extends Entity {
	public static final int VULTO = 0, MAO = 1, OLHO = 2;
	private static final EntityDataAccessor<Integer> TIPO = SynchedEntityData.defineId(Gigante.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SAI = SynchedEntityData.defineId(Gigante.class, EntityDataSerializers.BOOLEAN);
	/** onde fica a borda do poco: em cima do ultimo bloco do fundo */
	static final double BORDA = Mata.CHAO - 12;
	/** de que lado do poco ele sai (graus), e para que lado da a volta: negativo = ao contrario */
	private static final EntityDataAccessor<Float> VOLTA = SynchedEntityData.defineId(Gigante.class, EntityDataSerializers.FLOAT);
	/** o poco ainda esta fechado: o vulto vem da lama do lado mais longe, e nao do poco */
	private static final EntityDataAccessor<Boolean> PRESO = SynchedEntityData.defineId(Gigante.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> ABERTO = SynchedEntityData.defineId(Gigante.class, EntityDataSerializers.BOOLEAN);
	/** o vulto: quanto anda por tique, por onde a cabeca comeca, e o tamanho dele perto da malha */
	private static final double PASSO = 0.75, COMECO = 24;
	public static final float TAMANHO = 0.55F;
	private ServerPlayer quem;
	private int vida, saindo;
	private Vec3[] caminho;
	/** 0 = escondido, 1 = todo para fora; e o quanto o olho esta aberto (so na tela) */
	public float antes, agora, abriuAntes, abriu;

	public Gigante(EntityType<?> t, Level m) {
		super(t, m);
		noPhysics = true;
	}

	static Gigante qual(ServerLevel m, int tipo) {
		return m.getEntities(Coisas.GIGANTE.get(), o -> o.tipo() == tipo && !o.isRemoved()).stream().map(o -> (Gigante) o).findFirst().orElse(null);
	}

	static Gigante aparecer(ServerPlayer j, int tipo) {
		ServerLevel m = j.serverLevel();
		if (tipo == OLHO ? qual(m, OLHO) != null : qual(m, VULTO) != null || qual(m, MAO) != null)
			return null;
		Gigante o = new Gigante(Coisas.GIGANTE.get(), m);
		o.quem = j;
		o.entityData.set(TIPO, tipo);
		o.entityData.set(PRESO, Lugar.tampado(m));
		double px = Mata.LAGOA_X + 0.5, pz = Mata.LAGOA_Z + 0.5, a = Math.atan2(j.getZ() - pz, j.getX() - px);
		switch (tipo) {
			case VULTO -> {                                                         // sai do poco do outro lado, da a volta passando perto da pessoa e mergulha de novo
				float g = 360 + (float) Math.toDegrees(a + Math.PI);
				o.entityData.set(VOLTA, m.random.nextBoolean() ? g : -g);
				o.moveTo(o.onde(COMECO));
				m.playSound(null, j.blockPosition(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 1.4F, 0.5F);
			}
			case MAO -> {
				o.vida = 420;
				o.moveTo(px + 6.2 * Math.cos(a), BORDA + 0.9, pz + 6.2 * Math.sin(a), (float) Math.toDegrees(a) - 90, 0);
				m.playSound(null, o.blockPosition(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 1.6F, 0.5F);
				m.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState()), o.getX(), BORDA + 0.4, o.getZ(), 90, 1, 0.3, 1, 0.1);
			}
			default -> {
				o.entityData.set(SAI, true);
				o.moveTo(px, BORDA - 2.6, pz, 0, 0);
			}
		}
		m.addFreshEntity(o);
		return o;
	}

	public int tipo() {
		return entityData.get(TIPO);
	}

	/** o caminho do vulto, em pontos a cada quarto de bloco: reto do fundo do poco, uma volta por cima da parte funda, e de volta para dentro */
	private Vec3[] caminho() {
		if (caminho == null) {
			float g = entityData.get(VOLTA);
			double a = Math.toRadians(Math.abs(g)), lado = Math.signum(g), px = Mata.LAGOA_X + 0.5, pz = Mata.LAGOA_Z + 0.5;
			var p = new java.util.ArrayList<Vec3>();
			boolean preso = entityData.get(PRESO);
			for (int i = -4; preso && i <= 0; i++)
				p.add(new Vec3(px + (22 - 11 * i) * Math.cos(a), BORDA - 4 + 4 * i, pz + (22 - 11 * i) * Math.sin(a)));
			for (int i = -4; !preso && i < 0; i++)
				p.add(new Vec3(px, BORDA - 5 + 11 * i, pz));
			if (!preso) {
				p.add(new Vec3(px, BORDA - 5, pz));
				p.add(new Vec3(px + 2 * Math.cos(a), BORDA + 1.5, pz + 2 * Math.sin(a)));
			}
			for (int i = 1; i <= 8; i++) {
				double b = a + lado * i * Math.toRadians(38), r = i == 1 || i == 8 ? 0.8 : 1;
				p.add(new Vec3(px + 11.5 * r * Math.cos(b), BORDA + 4.2 + 0.7 * Math.sin(i * 1.7), pz + 10 * r * Math.sin(b)));
			}
			double b = a + lado * Math.toRadians(345);
			if (!preso)
				p.add(new Vec3(px + 2 * Math.cos(b), BORDA + 1.5, pz + 2 * Math.sin(b)));
			for (int i = 0; i > -6; i--)
				p.add(preso ? new Vec3(px + (22 - 11 * i) * Math.cos(b), BORDA - 4 + 4 * i, pz + (22 - 11 * i) * Math.sin(b)) : new Vec3(px, BORDA - 5 + 11 * i, pz));
			var l = new java.util.ArrayList<Vec3>();
			Vec3 ultimo = p.get(1);
			l.add(ultimo);
			for (int i = 1; i < p.size() - 2; i++)
				for (int k = 1; k <= 200; k++) {
					double t = k / 200.0;
					Vec3 v = curva(p.get(i - 1), p.get(i), p.get(i + 1), p.get(i + 2), t);
					if (v.distanceTo(ultimo) >= 0.25)
						l.add(ultimo = v);
				}
			caminho = l.toArray(Vec3[]::new);
		}
		return caminho;
	}

	private static Vec3 curva(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
		return b.scale(2).add(c.subtract(a).scale(t)).add(a.scale(2).subtract(b.scale(5)).add(c.scale(4)).subtract(d).scale(t * t)).add(b.scale(3).subtract(a).subtract(c.scale(3)).add(d).scale(t * t * t)).scale(0.5);
	}

	/** um ponto do caminho, em blocos andados */
	public Vec3 onde(double s) {
		Vec3[] c = caminho();
		double k = Mth.clamp(s * 4, 0, c.length - 1.001);
		return c[(int) k].lerp(c[(int) k + 1], k - (int) k);
	}

	/** por onde vai a cabeca do vulto */
	public double andou(float parte) {
		return COMECO + (tickCount + parte) * PASSO;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> o) {
		super.onSyncedDataUpdated(o);
		if (o.equals(VOLTA) || o.equals(PRESO))
			caminho = null;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			antes = agora;
			abriuAntes = abriu;
			float quer = entityData.get(SAI) ? 0 : 1;
			agora += Mth.clamp(quer - agora, tipo() == OLHO ? -0.016F : -0.05F, tipo() == OLHO ? 0.011F : 0.03F);
			abriu += Mth.clamp((entityData.get(ABERTO) ? 1 : 0) - abriu, -0.05F, 0.05F);
			if (tipo() == VULTO)
				setPos(onde(andou(0)));
			return;
		}
		if (quem == null || quem.isRemoved() || quem.level() != level()) {
			discard();
			return;
		}
		if (tipo() == OLHO) {
			olho((ServerLevel) level());
			return;
		}
		if (tickCount % 45 == 1)
			quem.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1, 0.6F);
		if (tipo() == VULTO) {                                                       // so acaba depois que o rabo tambem ja entrou no poco
			setPos(onde(andou(0)));
			if (andou(0) * 4 >= caminho().length - 1)
				discard();
			return;
		}
		if (--vida < 0 || quem.position().distanceTo(position()) < 6.5)
			entityData.set(SAI, true);
		if (entityData.get(SAI) && ++saindo > 26)
			discard();
	}

	/** o olho fica sempre no poco: fechado, aberto com o medalhao inteiro, e desce quando o corpo precisa passar ou quando tudo acaba */
	private void olho(ServerLevel m) {
		int e = Missao.dados(m.getServer()).etapa;
		entityData.set(ABERTO, vida > 0 || e >= Missao.SUBIR && e <= Missao.ESCOLHA || e == Missao.ENTREGOU);
		entityData.set(SAI, e >= Missao.JOGOU || vida <= 0 && (Lugar.tampado(m) || Missao.escondido()) || qual(m, VULTO) != null);
		if (vida > 0)
			vida--;
		if (e >= Missao.JOGOU && ++saindo > 100 || tickCount % 20 == 0 && quem.distanceToSqr(this) > 70 * 70)
			discard();
		if (!entityData.get(SAI))
			for (ServerPlayer j : m.players())                                       // ninguem passa por dentro dele
				if (j.getY() < BORDA + 0.4 && j.getY() > BORDA - 12 && Math.hypot(j.getX() - getX(), j.getZ() - getZ()) < 6.6) {
					j.setDeltaMovement(j.getDeltaMovement().multiply(0.5, 0, 0.5).add(0, 0.16, 0));
					j.hurtMarked = true;
				}
	}

	/** para as fotos de teste */
	static void posar(ServerPlayer j, int tipo) {
		ServerLevel m = j.serverLevel();
		m.getEntities(Coisas.GIGANTE.get(), o -> true).forEach(Entity::discard);
		if (tipo == OLHO)
			Lugar.tampar(m, false);
		aparecer(j, tipo).vida = 400;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(TIPO, 0);
		b.define(SAI, false);
		b.define(VOLTA, 0F);
		b.define(ABERTO, false);
		b.define(PRESO, false);
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(tipo() == VULTO ? 30 : 17);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 90 * 90;
	}

	@Override
	public boolean hurt(DamageSource s, float q) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag t) {
	}
}

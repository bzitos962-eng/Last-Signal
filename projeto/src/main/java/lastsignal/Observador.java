package lastsignal;

import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Um homem todo escuro que vigia de tras das arvores. Fica sempre do outro lado do tronco, inclina o corpo para espiar,
 * e some quando e olhado por muito tempo, iluminado, ou quando alguem chega perto.
 */
public class Observador extends Entity {
	/** 0 = escondido atras do tronco, 1 = espiando; negativo = pelo outro lado */
	private static final EntityDataAccessor<Float> ESPIA = SynchedEntityData.defineId(Observador.class, EntityDataSerializers.FLOAT);
	/** o tronco atras do qual ele esta: a mao dele se agarra ali */
	private static final EntityDataAccessor<BlockPos> TRONCO = SynchedEntityData.defineId(Observador.class, EntityDataSerializers.BLOCK_POS);
	/** esta correndo atras de alguem */
	private static final EntityDataAccessor<Boolean> CORRENDO = SynchedEntityData.defineId(Observador.class, EntityDataSerializers.BOOLEAN);
	/** 1 = de pe, em campo aberto; 2 = fugindo da lanterna */
	private static final EntityDataAccessor<Integer> MODO = SynchedEntityData.defineId(Observador.class, EntityDataSerializers.INT);
	/** 0 = nao; 1 a 2 = entrando pela janela da igreja, -1 a -2 = saindo */
	private static final EntityDataAccessor<Float> VAO = SynchedEntityData.defineId(Observador.class, EntityDataSerializers.FLOAT);
	private int iluminado;
	private Vec3 foge;
	private static final double PERTO = 9, LONGE = 46, LUZ = 40;
	private ServerPlayer quem;
	private double troncoX, troncoZ;
	private int lado = 1, visto, vida = 500;
	private boolean fugindo;
	private float espia;
	/** a cena em que ele pega a pessoa: comeca a correr, chega, levanta, abre a boca, e a tela fecha. So existe na tela de quem ve */
	public static final int CORRE = 40, CHEGA = 92, LEVANTA = 112, BOCA = 138, FECHA = 172;
	private static final double DE_ONDE = 17.5, PARA = 2.3;
	/** -1 = nao esta na cena; senao, o tique dela */
	public int cena = -1;
	/** na cena da fuga ele nao vem pela trilha: ja esta aqui, em cima da pessoa */
	public Vec3 fica;
	public float antes, agora;
	/** 0 a 1: a boca vai se abrindo enquanto alguem o encara (so do lado de quem ve) */
	public float bocaAntes, boca;

	/** correndo ou andando: quanto (0 a 1), em que ponto da passada, e quanto ele se endireitou (0 = curvado, 1 = inteiro, de bracos abertos) */
	public float andaAntes, anda, corridaAntes, corrida, cicloAntes, ciclo, ergueAntes, ergue;
	/** saindo de tras do tronco: 0 = ainda na pose de quem espia, 1 = ja anda solto */
	public float soltaAntes = 1, solta = 1;
	/** a cabeca deitando para o lado, na janela */
	public float inclina;
	/** as maos encostadas num vidro (0 = direita): onde, e quanto cada uma ja chegou */
	public final Vec3[] encosta = new Vec3[2];
	public final float[] maoAntes = new float[2], mao = new float[2];
	public final Vec3[] encostaAntes = new Vec3[2];
	/** a mao direita vira para a frente e atravessa o vidro */
	public float socoAntes, soco;
	/** onde cada pe esta no mundo (0 = direito): pisa e fica preso no chao ate a proxima passada */
	public final Vec3[] peAntes = new Vec3[2], pe = new Vec3[2];
	private final Vec3[] saiu = new Vec3[2];
	private final boolean[] noAr = new boolean[2];
	/** um pe acabou de bater no chao */
	public boolean pisou;
	private Vec3 ultimo, rumo = Vec3.ZERO;
	/** quanto ele avanca em duas passadas, andando e correndo */
	public static final double ANDANDO = 3.6, CORRENDO_LARGO = 6.6;
	/** quem comanda e a cena (Cena.java) */
	public boolean guiado;
	/** por onde a pessoa passou: ele vem pelo mesmo caminho, e nunca fica preso */
	private final java.util.ArrayDeque<Vec3> rastro = new java.util.ArrayDeque<>();
	private int parado;
	private double alvoX, alvoY, alvoZ;
	private float alvoGiro;
	private int falta;
	static final double PRESSA = 0.30, SOLTA = 34;

	public boolean solto() {
		return cena >= 0 || guiado || entityData.get(CORRENDO) || modo() > 0;
	}

	public int modo() {
		return entityData.get(MODO);
	}

	/** larga o esconderijo e corre para longe, dando a volta nas arvores */
	void fugir() {
		if (modo() == 2)
			return;
		entityData.set(MODO, 2);
		vida = 110;
		foge = null;
		level().playSound(null, blockPosition().above(4), SoundEvents.WARDEN_AGITATED, SoundSource.HOSTILE, 1.6F, 0.7F);
	}

	private boolean aberto(double x, double z) {
		if (Mata.lagoa(x, z) < 1)
			return false;
		int y = Mata.altura(Mth.floor(x), Mth.floor(z));
		for (int k = 1; k < 6; k++) {
			BlockPos p = new BlockPos(Mth.floor(x), y + k, Mth.floor(z));
			if (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty() && !level().getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES))
				return false;
		}
		return true;
	}

	private void escapar() {
		Vec3 longe = position().subtract(quem.position()).multiply(1, 0, 1).normalize(), vai = longe;
		double melhor = -9;
		for (int g = -100; g <= 100; g += 20) {
			Vec3 d = longe.yRot((float) Math.toRadians(g));
			double livre = 0;
			while (livre < 5 && aberto(getX() + d.x * (livre + 1), getZ() + d.z * (livre + 1)))
				livre++;
			double nota = livre - Math.abs(Math.abs(g) - 60) * 0.02 + (foge == null ? 0 : 1.6 * foge.dot(d));
			if (nota > melhor) {
				melhor = nota;
				vai = d;
			}
		}
		foge = foge == null ? vai : foge.lerp(vai, 0.3).normalize();
		double anda = Math.min(0.47, 0.10 + 0.035 * (110 - vida));
		Vec3 p = position().add(foge.scale(anda));
		setYRot((float) (Mth.atan2(foge.z, foge.x) * Mth.RAD_TO_DEG) - 90);
		setPos(p.x, chao(p.x, p.z), p.z);
		if (tickCount % 8 == 0)
			level().playSound(null, blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.1F, 0.6F);
		if (distanceTo(quem) > LONGE + 6 || --vida < 0)
			discard();
	}

	public boolean correndo() {
		return entityData.get(CORRENDO);
	}

	/** um passo da cena: para onde vai, para onde olha, e o jeito do corpo */
	public void guiar(Vec3 p, float giro, float quantoBoca, float quantoErgue) {
		ergueAntes = ergue;
		bocaAntes = boca;
		antes = agora;
		soltaAntes = solta;
		if (tronco().equals(BlockPos.ZERO))
			solta = 1;
		else {
			solta = Math.min(1, solta + 1 / 18F);
			if (soltaAntes >= 1)
				largar();
		}
		boca = quantoBoca;
		ergue = quantoErgue;
		setPos(p);
		setYRot(yRotO + Mth.wrapDegrees(giro - yRotO) * 0.22F);
		passos();
	}

	/** quanto da passada cada pe fica no chao: andando os dois se encontram, correndo ha um pulo entre um e outro */
	public static float apoio(float corrida) {
		return Mth.lerp(corrida, 0.63F, 0.40F);
	}

	/** onde quem lia o livro fica no filme da igreja, no corredor dos bancos */
	public static final Vec3 NAVE = new Vec3(156.5, Mata.CHAO + 1, -63.5);
	private static final double VAO_Z = -63.5;
	/** 0 a 1: o tronco dobrado para a frente, para caber no buraco da janela; e as maos agarradas na beirada, em vez de abertas no vidro */
	public float curvaAntes, curva;
	public boolean beirada;

	private static double reta(double k, double... p) {
		for (int i = 2; ; i += 2)
			if (k <= p[i] || i + 2 >= p.length)
				return Mth.lerp(Mth.clamp((k - p[i - 2]) / (p[i] - p[i - 2]), 0, 1), p[i - 1], p[i + 1]);
	}

	/** o corpo na janela da igreja: 0 = de pe do lado de fora, 1 = de pe la dentro. O peitoril fica dois blocos acima do chao */
	public static Vec3 corpo(double k) {
		return new Vec3(reta(k, 0, 165.95, 0.18, 165.7, 0.5, 164.7, 0.76, 163.3, 1, 162.5), Mata.CHAO + 1 + reta(k, 0, 0, 0.2, 0, 0.5, 1.05, 0.72, 0.95, 1, 0.5), VAO_Z);
	}

	/** o primeiro pe sobe no peitoril e o segundo passa por cima direto para dentro; depois o primeiro desce */
	private static Vec3 passo(double k, int i, double l) {
		double y = Mata.CHAO + 1, x = 165.95, h = 0;
		if (i == 0 && k > 0.12) {
			double u = Mth.clamp((k - 0.12) / 0.22, 0, 1), v = Mth.clamp((k - 0.76) / 0.21, 0, 1);
			x = v > 0 ? Mth.lerp(v, 164.5, 162.5) : Mth.lerp(u, 165.95, 164.5);
			h = v > 0 ? reta(v, 0, 2, 0.2, 2.3, 0.5, 2.3, 1, 0.5) : reta(u, 0, 0, 0.55, 2.4, 0.75, 2.4, 1, 2);
		} else if (i == 1 && k > 0.46) {
			double u = Mth.clamp((k - 0.46) / 0.29, 0, 1);
			x = Mth.lerp(u, 165.95, 162.5);
			h = reta(u, 0, 0, 0.28, 2.45, 0.72, 2.45, 1, 0.5);
		}
		return new Vec3(x, y + h, VAO_Z + l);
	}

	/** um tique dele passando pela janela da igreja, para dentro ou para fora, com uma mao em cada lado do buraco */
	public void atravessa(double q, boolean entra, float mao0, float mao1, float quantoBoca) {
		double k = entra ? q : 1 - q;
		ergueAntes = ergue;
		ergue *= 0.8F;
		bocaAntes = boca;
		boca = quantoBoca;
		antes = agora;
		soltaAntes = solta = 1;
		curvaAntes = curva;
		curva = (float) (Mth.smoothstep(Mth.clamp((k - 0.10) / 0.32, 0, 1)) * (1 - Mth.smoothstep(Mth.clamp((k - 0.74) / 0.24, 0, 1))));
		Vec3 p = corpo(k);
		setPos(p);
		setYRot(yRotO + Mth.wrapDegrees((entra ? 90 : -90) - yRotO) * 0.3F);
		andaAntes = anda;
		anda *= 0.7F;
		corridaAntes = corrida;
		corrida *= 0.7F;
		cicloAntes = ciclo;
		pisou = false;
		ultimo = p;
		rumo = Vec3.ZERO;
		beirada = true;
		float larga = (float) (entra ? 1 - Mth.smoothstep(Mth.clamp((k - 0.5) / 0.16, 0, 1)) : Mth.smoothstep(Mth.clamp((k - 0.45) / 0.2, 0, 1)));
		for (int i = 0; i < 2; i++) {
			int s = (i == 0 ? -1 : 1) * (entra ? 1 : -1);
			peAntes[i] = pe[i] == null || pe[i].distanceTo(p) > 5 ? passo(k, i, 0.33 * s) : pe[i];
			pe[i] = passo(k, i, 0.33 * s);
			noAr[i] = false;
			encostaAntes[i] = encosta[i];
			encosta[i] = new Vec3(entra ? 164.62 : 164.38, Mata.CHAO + (i == 0 ? 5.5 : 5.2), VAO_Z + 1.36 * s);      // no lado de dentro do buraco: o braco passa pelo vao, nunca pela parede
			maoAntes[i] = mao[i];
			mao[i] = (i == 0 ? mao0 : mao1) * larga;
		}
	}

	/** onde o pe fica quando ele esta parado */
	private Vec3 embaixo(int i) {
		double g = Math.toRadians(getYRot()), l = (i == 0 ? 1 : -1) * Mth.lerp(corrida, 0.33, 0.20);
		return piso(position().add(-Math.cos(g) * l, 0, -Math.sin(g) * l));
	}

	private Vec3 piso(Vec3 v) {
		int x = Mth.floor(v.x), z = Mth.floor(v.z), y = Mata.altura(x, z) + 1;
		return new Vec3(v.x, Mth.clamp(y + degrau(x, y, z), getY() - 0.8, getY() + 0.8), v.z);
	}

	/** meia laje no chao: o pe fica em cima dela */
	private double degrau(int x, int y, int z) {
		BlockPos p = new BlockPos(x, y, z);
		var f = level().getBlockState(p).getCollisionShape(level(), p);
		return f.isEmpty() || f.max(net.minecraft.core.Direction.Axis.Y) > 0.5 ? 0 : f.max(net.minecraft.core.Direction.Axis.Y);
	}

	/** um tique das pernas: o corpo anda, os pes decidem quando levantar e onde cair */
	private void passos() {
		Vec3 p = position(), v = ultimo == null ? Vec3.ZERO : p.subtract(ultimo).multiply(1, 0, 1);
		pisou = false;
		andaAntes = anda;
		corridaAntes = corrida;
		cicloAntes = ciclo;
		if (ultimo == null || v.length() > 2.5) {                                          // acabou de aparecer aqui
			v = rumo = Vec3.ZERO;
			for (int i = 0; i < 2; i++) {
				peAntes[i] = pe[i] = embaixo(i);
				noAr[i] = false;
			}
		}
		ultimo = p;
		rumo = rumo.lerp(v, 0.4);
		double corre = rumo.length();
		anda += ((float) Mth.clamp(corre / 0.07, 0, 1) - anda) * 0.35F;
		corrida += ((float) Mth.clamp((corre - 0.15) / 0.13, 0, 1) - corrida) * 0.25F;
		double largo = Mth.lerp(corrida, ANDANDO, CORRENDO_LARGO), avanca = v.length() / largo;
		if (avanca < 1 / 34.0 && (noAr[0] || noAr[1] || embaixo(0).distanceTo(pe[0]) > 0.4 || embaixo(1).distanceTo(pe[1]) > 0.4))
			avanca = Math.max(avanca, corre > 0.03 && !noAr[0] && !noAr[1] ? 0 : 1 / 34.0);        // parou no meio: termina a passada e junta os pes
		ciclo += (float) avanca;
		float fica = apoio(corrida), voa = 1 - fica;
		for (int i = 0; i < 2; i++) {
			peAntes[i] = pe[i];
			float f = Mth.frac(ciclo + 0.5F * i), u = f / voa;
			if (f >= voa && !noAr[i]) {
				if (embaixo(i).distanceTo(pe[i]) > 2.4)
					pe[i] = embaixo(i);
				continue;
			}
			if (!noAr[i]) {
				noAr[i] = true;
				saiu[i] = pe[i];
			}
			u = f >= voa ? 1 : u;
			Vec3 cai = piso(embaixo(i).add(rumo.scale(((1 - u) * voa + fica / 2) * largo / Math.max(corre, 0.06))));
			double k = Mth.smoothstep(u);
			pe[i] = saiu[i].lerp(cai, k).add(0, Mth.lerp(corrida, 0.34, 0.62) * Math.sin(Math.PI * Math.pow(u, 0.8)), 0);
			if (u >= 1) {
				pe[i] = cai;
				noAr[i] = false;
				pisou = true;
			}
		}
	}

	/** so na tela: espiando de tras daquele tronco */
	public void espiar(BlockPos tronco, Vec3 deOnde, float quanto) {
		antes = agora;
		agora = quanto;
		solta = soltaAntes = 0;
		posar(tronco, deOnde, quanto);
	}

	public void largar() {
		entityData.set(TRONCO, BlockPos.ZERO);
	}

	/** aparece no fim do rastro e vem correndo */
	static Observador perseguir(ServerPlayer j, List<Vec3> caminho, int espera) {
		ServerLevel m = j.serverLevel();
		m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(Entity::discard);
		Observador o = new Observador(Coisas.OBSERVADOR.get(), m);
		o.quem = j;
		o.vida = Integer.MAX_VALUE;
		o.parado = espera;
		o.entityData.set(CORRENDO, true);
		o.rastro.addAll(caminho);
		Vec3 p = o.rastro.isEmpty() ? j.position() : o.rastro.poll();
		o.moveTo(p.x, p.y, p.z, (float) (Mth.atan2(j.getZ() - p.z, j.getX() - p.x) * Mth.RAD_TO_DEG) - 90, 0);
		m.addFreshEntity(o);
		return o;
	}

	// ---------------------------------------------------------------- a caca: ele procura quem saiu correndo da igreja
	private Rota rota;
	private final java.util.ArrayDeque<Vec3> vai = new java.util.ArrayDeque<>();
	private double vao;
	private boolean entrando;
	private int semVer, cacando, ponto;
	private Vec3 alvo;
	private static final int DESISTE = 340, CANSA = 2400;
	private static final double[][] RUA = { { 143.5, -63.5 }, { 131.5, -63.5 }, { 126.5, -69.5 }, { 114.5, -63.5 }, { 113.5, -70.5 }, { 104.5, -63.5 }, { 120.5, -58.5 }, { 137.5, -58.5 } };

	static Observador cacar(ServerPlayer j, int espera) {
		ServerLevel m = j.serverLevel();
		m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(Entity::discard);
		Observador o = new Observador(Coisas.OBSERVADOR.get(), m);
		o.quem = j;
		o.vida = Integer.MAX_VALUE;
		o.parado = espera;
		o.rota = new Rota(m);
		o.entityData.set(MODO, 3);
		o.moveTo(162.5, Mata.CHAO + 1.5, VAO_Z, 90, 0);
		m.addFreshEntity(o);
		return o;
	}

	/** dentro da nave da igreja ou da entrada dela */
	static boolean naIgreja(Vec3 p) {
		return p.x > 145 && p.x < 165 && p.z > -69 && p.z < -58 && p.y < Mata.CHAO + 7;
	}

	/** ele enxerga quem esta na frente dele, sem parede no meio; abaixado, so de perto */
	boolean enxerga() {
		Vec3 olho = position().add(0, 5.3, 0), d = quem.getEyePosition().subtract(olho);
		double l = d.horizontalDistance();
		if (l > (quem.isCrouching() ? 12 : 24) || l > 5 && d.multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, getYRot())) < -0.2)
			return false;
		for (double k : new double[] { 0.4, 1.5 })
			if (level().clip(new net.minecraft.world.level.ClipContext(olho, quem.position().add(0, k, 0), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, quem)).getType() == net.minecraft.world.phys.HitResult.Type.MISS)
				return true;
		return false;
	}

	private void cacar() {
		if (vao > 0) {                                                                 // no meio da janela
			vao = Math.min(2, vao + 1 / 42.0);
			setPos(corpo(entrando ? vao - 1 : 2 - vao));
			setYRot(entrando ? 90 : -90);
			if (vao >= 2) {
				vao = 0;
				vai.clear();
				if (!entrando)
					level().playSound(null, blockPosition(), SoundEvents.WARDEN_AGITATED, SoundSource.HOSTILE, 2.5F, 0.6F);
			}
			entityData.set(VAO, (float) (entrando ? vao : -vao));
			return;
		}
		if (!quem.isAlive() || quem.isSpectator()) {
			Missao.escapou(quem);
			fugir();
			return;
		}
		if (parado-- > 0) {
			setYRot((float) (Mth.atan2(quem.getZ() - getZ(), quem.getX() - getX()) * Mth.RAD_TO_DEG) - 90);
			return;
		}
		boolean ve = enxerga(), dentro = naIgreja(position()), la = naIgreja(quem.position());
		double longe = quem.position().subtract(position()).horizontalDistance();
		cacando++;
		if (ve) {
			if (semVer > 60)
				level().playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.6F, 0.8F);
			semVer = 0;
			alvo = quem.position();
		} else if (!dentro)
			semVer++;
		if (!dentro && (semVer > DESISTE || longe > 60) || cacando > CANSA) {                 // perdeu a pessoa de vista: vai embora
			Missao.escapou(quem);
			fugir();
			return;
		}
		if (ve && longe < 1.8 && Math.abs(quem.getY() - getY()) < 4) {
			Missao.achou();
			return;
		}
		if (cacando % 10 == 1 || vai.isEmpty()) {
			if (dentro)
				alvo = la ? quem.position() : new Vec3(RUA[0][0], 0, RUA[0][1]);
			else if (alvo == null || !ve && alvo.subtract(position()).horizontalDistance() < 2.5 || !ve && vai.isEmpty()) {
				double[] p = RUA[ponto++ % RUA.length];
				alvo = new Vec3(p[0], 0, p[1]);
			}
			vai.clear();
			vai.addAll(rota.ir(position(), alvo));
		}
		double anda = ve ? 0.262 : dentro || semVer < 60 ? 0.24 : 0.15;
		Vec3 p = position();
		while (vai.size() > 1) {                                                       // corta as voltas a toa: vai reto ate onde da
			Vec3 a = vai.poll();
			if (Math.abs(vai.peek().x - a.x) > 2 || !rota.reto(p, vai.peek())) {
				vai.addFirst(a);
				break;
			}
		}
		while (!vai.isEmpty() && anda > 0) {
			Vec3 d = vai.peek().subtract(p).multiply(1, 0, 1);
			double l = d.length();
			if (l > 3.5 && Math.abs(d.z) < 0.6 && p.z > -64.2 && p.z < -62.8 && p.x > 162 && p.x < 167.2 && vai.peek().x > 162 && vai.peek().x < 167) {      // chegou na janela
				entrando = d.x < 0;
				vao = 1;
				break;
			}
			if (l > anda) {
				p = p.add(d.scale(anda / l));
				break;
			}
			anda -= l;
			p = p.add(d);
			vai.poll();
		}
		Vec3 d = p.subtract(position());
		if (d.horizontalDistance() > 0.02)
			setYRot(getYRot() + Mth.wrapDegrees((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90 - getYRot()) * 0.35F);
		int bx = Mth.floor(p.x), bz = Mth.floor(p.z);
		double y = chao(p.x, p.z) + degrau(bx, Mata.altura(bx, bz) + 1, bz);
		setPos(p.x, getY() + (y - getY()) * 0.4, p.z);
		if (d.horizontalDistance() > 0.05 && tickCount % (ve ? 11 : 17) == 0)
			level().playSound(null, blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.7F, 0.55F);
		if (tickCount % 110 == 5)
			level().playSound(null, blockPosition(), ve ? SoundEvents.WARDEN_AGITATED : SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 2.2F, 0.6F);
		if (tickCount % 24 == 0 && longe < 22)
			quem.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, (float) (1.2 - longe / 22), 0.9F);
	}

	/** o chao embaixo da pessoa: ele nunca voa, nem quando ela pula, sobe ou voa no criativo. Nulo = ali em cima nao ha por onde ele passar */
	private Vec3 embaixoDela() {
		Vec3 p = quem.position();
		if (quem.onGround())
			return p;
		if (quem.getAbilities().flying)
			return Lugar.construcao(Mth.floor(p.x), Mth.floor(p.z)) || !aberto(p.x, p.z) ? null : new Vec3(p.x, chao(p.x, p.z), p.z);
		var h = level().clip(new net.minecraft.world.level.ClipContext(p.add(0, 0.3, 0), p.add(0, -40, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, quem));
		return h.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? new Vec3(p.x, chao(p.x, p.z), p.z) : h.getLocation();
	}

	private void correr() {
		Vec3 aqui = quem.position(), pisa = embaixoDela();
		if (pisa != null && (rastro.isEmpty() || rastro.peekLast().distanceToSqr(pisa) > 0.6))
			rastro.add(pisa);
		if (!quem.isAlive() || quem.isSpectator() || --parado > 0)
			return;
		double longe = aqui.subtract(position()).horizontalDistance(), anda = PRESSA;
		while (longe > SOLTA && rastro.size() > 2) {                                      // ficou para tras: aparece mais perto, no mesmo caminho
			setPos(rastro.poll());
			longe = aqui.subtract(position()).horizontalDistance();
		}
		Vec3 p = position();
		while (!rastro.isEmpty() && anda > 0) {
			Vec3 d = rastro.peek().subtract(p);
			double l = d.horizontalDistance();
			if (l > anda) {
				p = p.add(d.x / l * anda, d.y * Math.min(1, anda / l), d.z / l * anda);
				break;
			}
			anda -= l;
			p = rastro.poll();
		}
		if (p.subtract(position()).horizontalDistance() > 0.02)
			setYRot((float) (Mth.atan2(p.z - getZ(), p.x - getX()) * Mth.RAD_TO_DEG) - 90);
		setPos(p.x, p.y, p.z);
		if (tickCount % 11 == 0)
			level().playSound(null, blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.6F, 0.55F);
		if (tickCount % 90 == 5)
			level().playSound(null, blockPosition(), SoundEvents.WARDEN_AGITATED, SoundSource.HOSTILE, 2.2F, 0.6F);
		if (tickCount % 24 == 0 && longe < 20)
			quem.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, (float) (1.2 - longe / 20), 0.9F);
		if (longe < 1.9 && Math.abs(aqui.y - getY()) < 4)
			Missao.alcancou(quem);
	}

	@Override
	public void lerpTo(double x, double y, double z, float giro, float olhar, int passos) {
		alvoX = x;
		alvoY = y;
		alvoZ = z;
		alvoGiro = giro;
		falta = correndo() || modo() > 0 ? 3 : 1;
	}

	public Observador(EntityType<?> t, Level m) {
		super(t, m);
		noPhysics = true;
	}

	/** um ponto da trilha na frente da cabana, a tantos blocos de onde a pessoa espera */
	public static Vec3 trilha(double d) {
		d += 4;
		int[][] t = Mata.TRILHA;
		for (int i = 0; ; i++) {
			double l = Math.hypot(t[i + 1][0] - t[i][0], t[i + 1][1] - t[i][1]);
			if (d <= l || i == t.length - 2) {
				double x = Mth.lerp(d / l, t[i][0], t[i + 1][0]) + 0.5, z = Mth.lerp(d / l, t[i][1], t[i + 1][1]) + 0.5;
				return new Vec3(x, chao(x, z), z);
			}
			d -= l;
		}
	}

	public static double chao(double x, double z) {                                 // liso, para ele nao subir aos trancos
		double a = x - 0.5, b = z - 0.5;
		int i = Mth.floor(a), k = Mth.floor(b);
		return 1 + Mth.lerp2(a - i, b - k, Mata.altura(i, k), Mata.altura(i + 1, k), Mata.altura(i, k + 1), Mata.altura(i + 1, k + 1));
	}

	/** quanto falta para ele chegar, naquele instante da cena */
	public static double falta(double t) {
		double q = Mth.clamp((t - CORRE) / (CHEGA - CORRE), 0, 1);
		return Mth.lerp(q * q * (1.6 - 0.6 * q), DE_ONDE, PARA);                       // arranca e acelera
	}

	/** escolhe um pinheiro entre as distancias, dentro ou fora do que a pessoa esta vendo */
	/** na frente de quem joga ele so comeca a espiar daqui para la, ja no meio da nevoa: nunca surge do nada na cara da pessoa */
	private static final double NA_FRENTE = 28;

	static Observador aparecer(ServerPlayer j, double de, double ate, boolean naFrente) {
		ServerLevel m = j.serverLevel();
		if (!m.getEntities(Coisas.OBSERVADOR.get(), o -> true).isEmpty())
			return null;
		Vec3 olha = j.getViewVector(1).multiply(1, 0, 1).normalize();
		int n = Mth.ceil(ate), x = j.getBlockX(), z = j.getBlockZ();
		var p = Mata.pinheiros(x - n, z - n, x + n, z + n).stream().filter(q -> !q.seco()).filter(q -> {
			Vec3 d = new Vec3(q.x() + 0.5 - j.getX(), 0, q.z() + 0.5 - j.getZ());
			double longe = d.length(), frente = d.normalize().dot(olha);
			return longe >= (naFrente ? Math.max(de, NA_FRENTE) : de) && longe <= ate && (naFrente ? frente > 0.5 && frente < 0.93 : frente < 0.2) && livre(m, j, q);
		}).min(Comparator.comparingDouble(q -> m.random.nextDouble()));
		if (p.isEmpty())
			return null;
		Observador o = new Observador(Coisas.OBSERVADOR.get(), m);
		o.quem = j;
		o.troncoX = p.get().x() + 0.5;
		o.troncoZ = p.get().z() + 0.5;
		o.lado = m.random.nextBoolean() ? 1 : -1;
		o.lugar();
		m.addFreshEntity(o);
		return o;
	}

	private static Observador novo(ServerPlayer j) {
		Observador o = new Observador(Coisas.OBSERVADOR.get(), j.serverLevel());
		o.quem = j;
		return o;
	}

	/** um lugar diferente a cada vez: do lado de fora da janela, na quina de uma construcao, ou parado olhando. As arvores ficam para quem chamou */
	static Observador espreitar(ServerPlayer j, boolean naFrente) {
		int n = j.getRandom().nextInt(10);
		if (Lugar.naCabana(j.blockPosition()))
			return parado(j);
		Observador o = n < 5 ? canto(j, 15, 34, naFrente) : null;
		return o == null && n < 7 ? parado(j) : o;
	}

	static boolean vazio(ServerLevel m, double x, int y, double z, int alto) {
		for (int k = 1; k <= alto; k++) {
			BlockPos p = new BlockPos(Mth.floor(x), y + k, Mth.floor(z));
			if (!m.getBlockState(p).getCollisionShape(m, p).isEmpty() || !m.getFluidState(p).isEmpty())
				return false;
		}
		return m.getBlockState(new BlockPos(Mth.floor(x), y, Mth.floor(z))).isSolid();
	}

	/** nada entre os olhos da pessoa e aquele ponto; vidro nao conta */
	private static boolean ve(ServerPlayer j, Vec3 p) {
		var h = j.level().clip(new net.minecraft.world.level.ClipContext(j.getEyePosition(), p, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, j));
		return h.getType() == net.minecraft.world.phys.HitResult.Type.MISS || h.getLocation().distanceTo(p) < 0.6;
	}

	private static boolean lado(Vec3 d, ServerPlayer j, boolean naFrente) {
		double f = d.dot(j.getViewVector(1).multiply(1, 0, 1).normalize());
		return naFrente ? f > 0.45 && f < 0.96 : f < 0.2;
	}

	/** espiando da quina de uma parede: a coluna esconde o corpo, e do lado dela e aberto */
	static Observador canto(ServerPlayer j, double de, double ate, boolean naFrente) {
		ServerLevel m = j.serverLevel();
		if (!m.getEntities(Coisas.OBSERVADOR.get(), o -> true).isEmpty())
			return null;
		var paredes = new java.util.ArrayList<BlockPos>();                             // todas as paredes em volta, em ordem sorteada, cada uma pelos dois lados
		for (int x = Mth.floor(j.getX() - ate); x <= j.getX() + ate; x++)
			for (int z = Mth.floor(j.getZ() - ate); z <= j.getZ() + ate; z++) {
				double r = Math.hypot(x + 0.5 - j.getX(), z + 0.5 - j.getZ());
				if (r >= de && r <= ate && Lugar.construcao(x, z))
					for (int s = -1; s < 2; s += 2)
						paredes.add(new BlockPos(x, s, z));
			}
		net.minecraft.Util.shuffle(paredes, m.random);
		for (BlockPos q : paredes) {
			int x = q.getX(), z = q.getZ(), s = q.getY();
			Vec3 c = new Vec3(x + 0.5, 0, z + 0.5), d = c.subtract(j.position()).multiply(1, 0, 1).normalize();
			if (!lado(d, j, naFrente))
				continue;
			int y = Mata.altura(x, z), alto = 0;
			while (alto < 5 && m.getBlockState(new BlockPos(x, y + 1 + alto, z)).isCollisionShapeFullBlock(m, new BlockPos(x, y + 1 + alto, z)))
				alto++;
			if (alto < 3)
				continue;
			Vec3 l = new Vec3(-d.z * s, 0, d.x * s), corpo = c.add(d.scale(0.78)).add(l.scale(0.95));
			if (!vazio(m, corpo.x, y, corpo.z, 6) || !vazio(m, c.x + l.x * 1.1, y, c.z + l.z * 1.1, 4) || !ve(j, new Vec3(corpo.x, y + 4.6, corpo.z)) || !ve(j, new Vec3(corpo.x, y + 3, corpo.z)))
				continue;
			Observador o = novo(j);
			o.troncoX = c.x;
			o.troncoZ = c.z;
			o.lado = s;
			o.lugar();
			m.addFreshEntity(o);
			return o;
		}
		return null;
	}

	/** de pe, sem se esconder: no meio da mata, ou do outro lado da janela da cabana. Sempre fora da vista: quem joga se vira, e ele ja estava la */
	static Observador parado(ServerPlayer j) {
		ServerLevel m = j.serverLevel();
		if (!m.getEntities(Coisas.OBSERVADOR.get(), o -> true).isEmpty())
			return null;
		boolean dentro = Lugar.naCabana(j.blockPosition());
		double de = dentro ? 4 : 18, ate = dentro ? 16 : m.isNight() ? 28 : 34;
		var chaos = new java.util.ArrayList<BlockPos>();
		for (int x = Mth.floor(j.getX() - ate); x <= j.getX() + ate; x++)
			for (int z = Mth.floor(j.getZ() - ate); z <= j.getZ() + ate; z++) {
				Vec3 d = new Vec3(x + 0.5 - j.getX(), 0, z + 0.5 - j.getZ());
				double f = d.normalize().dot(j.getViewVector(1).multiply(1, 0, 1).normalize());
				if (d.length() >= de && d.length() <= ate && f < 0.2)
					chaos.add(new BlockPos(x, 0, z));
			}
		net.minecraft.Util.shuffle(chaos, m.random);
		int px = j.getBlockX(), pz = j.getBlockZ(), n = Mth.ceil(ate) + 5;
		var troncos = dentro ? null : Mata.pinheiros(px - n, pz - n, px + n, pz + n);
		for (int vez = 0; vez < (dentro ? 2 : 1); vez++)                               // o rosto a vista; pela janela, se nao der, serve o corpo
		for (BlockPos q : chaos) {
			double x = q.getX() + 0.5, z = q.getZ() + 0.5;
			int y = Mata.altura(q.getX(), q.getZ());
			if (troncos != null && troncos.stream().noneMatch(p -> Math.hypot(p.x() + 0.5 - x, p.z() + 0.5 - z) < 4.5))      // fora da cabana, so entre os pinheiros
				continue;
			if (Mata.lagoa(x, z) < 1.1 || Lugar.naCabana(new BlockPos(Mth.floor(x), Mata.CHAO + 4, Mth.floor(z))))
				continue;
			if (Lugar.construcao(Mth.floor(x), Mth.floor(z)) && !m.canSeeSky(new BlockPos(Mth.floor(x), y + 2, Mth.floor(z))))
				continue;
			if (!vazio(m, x, y, z, 7) || !vazio(m, x + 0.6, y, z, 7) || !vazio(m, x - 0.6, y, z, 7) || !vazio(m, x, y, z + 0.6, 7) || !vazio(m, x, y, z - 0.6, 7) || !ve(j, new Vec3(x, y + (vez == 0 ? 6.5 : 4.4), z)) || !ve(j, new Vec3(x, y + (vez == 0 ? 5.4 : 3.6), z)))
				continue;
			Observador o = novo(j);
			o.entityData.set(MODO, 1);
			o.moveTo(x, chao(x, z), z, (float) (Mth.atan2(j.getZ() - z, j.getX() - x) * Mth.RAD_TO_DEG) - 90, 0);
			m.addFreshEntity(o);
			return o;
		}
		return null;
	}

	/** a lanterna acesa esta em cima dele? */
	private boolean naLuz() {
		if (!quem.isHolding(Coisas.LANTERNA.get()) || Missao.APAGADAS.contains(quem.getUUID()))
			return false;
		Vec3 olho = quem.getEyePosition(), olha = quem.getViewVector(1);
		for (double k : new double[] { 1.2, 3, 4.6, 5.7 }) {
			Vec3 p = position().add(0, k, 0), d = p.subtract(olho);
			if (d.length() < LUZ && d.normalize().dot(olha) > 0.965) {
				var h = level().clip(new net.minecraft.world.level.ClipContext(olho, p, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, quem));
				if (h.getType() == net.minecraft.world.phys.HitResult.Type.MISS || h.getLocation().distanceTo(p) < 1.6)
					return true;
			}
		}
		return false;
	}

	/** ele grita e a vidraca da igreja estoura para dentro */
	static void estoura(ServerLevel m) {
		for (BlockPos v : Lugar.vidraca())
			if (!m.getBlockState(v).isAir()) {
				m.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, m.getBlockState(v)), v.getX() + 0.2, v.getY() + 0.5, v.getZ() + 0.5, 14, 0.1, 0.3, 0.3, 0.2);
				m.removeBlock(v, false);
			}
		for (ServerPlayer q : m.players()) {
			q.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1, 0.75F);
			q.playNotifySound(SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1, 0.55F);
			q.playNotifySound(SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1, 0.5F);
			q.playNotifySound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1, 0.5F);
		}
	}

	/** da para ver a beirada daquele tronco daqui? */
	private static boolean livre(ServerLevel m, ServerPlayer j, Mata.Pinheiro q) {
		return livre(m, j, q, 2) && livre(m, j, q, 5);                              // o meio do corpo e a cabeca
	}

	private static boolean livre(ServerLevel m, ServerPlayer j, Mata.Pinheiro q, int alto) {
		int y = Mata.altura(q.x(), q.z()) + alto;
		Vec3 alvo = new Vec3(q.x() + 0.5, y + 0.4, q.z() + 0.5), d = alvo.subtract(j.getEyePosition());
		var h = m.clip(new net.minecraft.world.level.ClipContext(j.getEyePosition(), alvo.subtract(d.normalize().scale(1.2)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, j));
		return h.getType() == net.minecraft.world.phys.HitResult.Type.MISS && m.getBlockState(new BlockPos(q.x(), y, q.z())).is(net.minecraft.tags.BlockTags.LOGS);
	}

	private void lugar() {
		atras(quem.position(), Mata.altura(Mth.floor(troncoX), Mth.floor(troncoZ)) + 1);
	}

	private void atras(Vec3 quem, double y) {
		Vec3 d = new Vec3(troncoX - quem.x, 0, troncoZ - quem.z).normalize(), s = new Vec3(-d.z, 0, d.x);
		double x = troncoX + d.x * 0.78 + s.x * espia * 0.52, z = troncoZ + d.z * 0.78 + s.z * espia * 0.52;
		moveTo(x, y, z, (float) (Mth.atan2(quem.z - z, quem.x - x) * Mth.RAD_TO_DEG) - 90, 0);
		setYHeadRot(getYRot());
		entityData.set(ESPIA, espia);
		entityData.set(TRONCO, BlockPos.containing(troncoX, getY(), troncoZ));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide && guiado)
			return;
		if (level().isClientSide && falta > 0) {
			double k = 1.0 / falta--;
			setPos(Mth.lerp(k, getX(), alvoX), Mth.lerp(k, getY(), alvoY), Mth.lerp(k, getZ(), alvoZ));
			setYRot(yRotO + Mth.wrapDegrees(alvoGiro - yRotO) * (float) k);
		}
		float vao = level().isClientSide ? entityData.get(VAO) : 0;
		if (vao != 0) {                                                                // passando pela janela da igreja
			atravessa(Math.abs(vao) - 1, vao > 0, 1, 1, 0.3F);
			return;
		}
		if (level().isClientSide && modo() > 0) {
			ergueAntes = ergue;
			ergue *= 0.85F;
			curvaAntes = curva;
			curva *= 0.8F;
			maoAntes[0] = mao[0] = maoAntes[1] = mao[1] = 0;
			antes = agora;
			soltaAntes = solta;
			solta = Math.min(1, solta + 1 / 9F);
			bocaAntes = boca;
			passos();
			boca += ((modo() == 2 ? 0.35F : 0.05F) - boca) * 0.08F;
			return;
		}
		if (level().isClientSide && correndo()) {
			bocaAntes = boca;
			passos();
			boca += (0.95F - boca) * 0.05F;
			return;
		}
		if (level().isClientSide && cena >= 0) {
			cena++;
			bocaAntes = boca;
			boca = Mth.clamp(boca + (cena > BOCA ? 0.06F : cena > CORRE && boca < 0.75F ? 0.05F : 0), 0, 1);
			if (fica != null) {
				setPos(fica);
				passos();
				return;
			}
			Vec3 v = trilha(falta(cena)), q = trilha(falta(cena) - 0.6);
			float g = (float) (Mth.atan2(q.z - v.z, q.x - v.x) * Mth.RAD_TO_DEG) - 90;
			setPos(v);
			setYRot(yRotO + Mth.wrapDegrees(g - yRotO) * (cena < 2 ? 1 : 0.35F));
			passos();
			return;
		}
		if (level().isClientSide) {
			antes = agora;
			agora += (entityData.get(ESPIA) - agora) * 0.4F;
			bocaAntes = boca;
			Player j = level().getNearestPlayer(this, 64);
			boolean encara = j != null && position().add(0, 5.2, 0).subtract(j.getEyePosition()).normalize().dot(j.getViewVector(1)) > 0.93;
			boca = Mth.clamp(boca + (tronco().equals(BlockPos.ZERO) ? 0.09F : encara ? 0.022F : -0.03F), 0, 1);
			return;
		}
		if (quem == null || quem.isRemoved() || quem.level() != level() || --vida < 0 && Math.abs(espia) < 0.02) {
			discard();
			return;
		}
		if (correndo()) {
			correr();
			return;
		}
		if (modo() == 2) {
			escapar();
			return;
		}
		if (modo() == 3) {
			cacar();
			return;
		}
		iluminado = naLuz() ? iluminado + 1 : 0;
		if (iluminado > 7) {                                           // a luz bateu nele: sai correndo
			fugir();
			return;
		}
		if (modo() == 1) {
			double perto = position().subtract(quem.position()).horizontalDistance();
			if (position().add(0, 4.5, 0).subtract(quem.getEyePosition()).normalize().dot(quem.getViewVector(1)) > 0.93)
				visto++;
			setYRot((float) (Mth.atan2(quem.getZ() - getZ(), quem.getX() - getX()) * Mth.RAD_TO_DEG) - 90);
			if (visto > 90 || perto < (Lugar.naCabana(quem.blockPosition()) ? 3 : PERTO) || perto > LONGE || vida < 20)
				fugir();
			return;
		}
		Vec3 d = position().add(0, 5.2, 0).subtract(quem.getEyePosition());
		double longe = d.length(), mira = d.normalize().dot(quem.getViewVector(1));
		if (mira > 0.9)
			visto++;
		if (visto == 1)
			vida = Math.max(vida, 100);
		if (!fugindo && (visto > 70 || longe < PERTO || longe > LONGE || vida < 20)) {
			fugindo = true;
			if (visto > 10 || longe < PERTO)
				quem.playNotifySound(SoundEvents.WARDEN_NEARBY_CLOSER, SoundSource.HOSTILE, 0.7F, 0.5F);
		}
		// sai devagar, como quem nao quer ser percebido; volta para tras do tronco de uma vez
		espia = fugindo ? espia * 0.72F : Mth.clamp(espia + lado * 0.022F, -1, 1);
		if (fugindo && Math.abs(espia) < 0.03) {
			discard();
			return;
		}
		lugar();
	}

	/** para as fotos de teste: fica parado atras daquele tronco, visto dali */
	public void posar(BlockPos tronco, Vec3 deOnde, float quanto) {
		troncoX = tronco.getX() + 0.5;
		troncoZ = tronco.getZ() + 0.5;
		espia = quanto;
		atras(deOnde, tronco.getY());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> o) {
		super.onSyncedDataUpdated(o);
		if (o.equals(MODO) && level().isClientSide && modo() == 2 && !tronco().equals(BlockPos.ZERO))
			solta = soltaAntes = 0;                                                    // da pose de quem espia para a corrida, sem pulo
	}

	public BlockPos tronco() {
		return entityData.get(TRONCO);
	}

	public boolean sendoVisto() {
		return visto > 0;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(ESPIA, 0F);
		b.define(TRONCO, BlockPos.ZERO);
		b.define(CORRENDO, false);
		b.define(MODO, 0);
		b.define(VAO, 0F);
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
	public boolean canBeCollidedWith() {
		return false;
	}

	@Override
	public void playerTouch(Player j) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag t) {
	}
}

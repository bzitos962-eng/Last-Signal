package lastsignal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * O final de quem devolve o medalhao: o Sr. Miller manda uma mensagem, sai de tras das arvores e se mostra inteiro; quem joga corre ate a porteira,
 * entra no proprio carro e vai embora. Os filmes estao em cliente/Cena.java.
 */
public class Fuga {
	/** quanto dura cada filme, em tiques */
	public static final int MOSTRA = 226, PARTIDA = 1050, MAE = 862 + CasaMae.SENTOU;
	private static final int FALAS = 3, AVISA = 60;
	/** no estacionamento, ao lado do carro, onde quem joga comeca */
	public static final Vec3 CHEGOU = new Vec3(53.6, Mata.CHAO + 1, 135.9);
	public static final BlockPos PORTEIRA = Lugar.PORTEIRA;
	/** maior que 0 = ha quantos tiques o filme do carro comecou */
	static int filme;
	private static int sumiu;

	/** arvore = de tras de onde ele sai; meio = onde ele para, na trilha; pessoa = onde quem joga esta; volta = na vila, o caminho em volta da casa */
	public record Cenario(BlockPos arvore, Vec3 meio, Vec3 pessoa, List<Vec3> volta) {
	}

	/** um ponto da trilha, a tantos blocos do fim dela */
	static Vec3 doFim(int[][] t, double d) {
		for (int i = t.length - 1; ; i--) {
			double l = Math.hypot(t[i - 1][0] - t[i][0], t[i - 1][1] - t[i][1]);
			if (d <= l || i == 1) {
				double x = Mth.lerp(d / l, t[i][0], t[i - 1][0]) + 0.5, z = Mth.lerp(d / l, t[i][1], t[i - 1][1]) + 0.5;
				return new Vec3(x, Observador.chao(x, z), z);
			}
			d -= l;
		}
	}

	/** 0 = trilha da lagoa, 1 = trilha da vila. O mesmo dos dois lados, porque a mata e sempre igual */
	public static Cenario cenario(int qual) {
		int[][] t = qual == 0 ? Mata.TRILHA_LAGOA : Mata.TRILHA_VILA;
		for (double d = 5; d < 90; d += 0.5) {
			Vec3 q = doFim(t, d), de = doFim(t, d + 15);
			int x = Mth.floor(q.x), z = Mth.floor(q.z);
			for (var p : Mata.pinheiros(x - 4, z - 4, x + 4, z + 4))
				if (!p.seco() && Math.hypot(p.x() - x, p.z() - z) < 4.6 && limpo(de, p))
					return new Cenario(new BlockPos(p.x(), Mata.altura(p.x(), p.z()) + 1, p.z()), q, de, List.of());
		}
		throw new IllegalStateException("nenhuma arvore perto da trilha " + qual);
	}

	/** na vila: o caminho dele, de tras de uma casa ate a frente da pessoa */
	public static Cenario daqui(Vec3 pessoa, List<Vec3> volta) {
		return new Cenario(BlockPos.containing(volta.get(0)), volta.get(volta.size() - 1), pessoa, volta);
	}

	/** de onde ele sai, visto de onde a pessoa esta; nada = nenhum lugar serve. Sempre na vila: a fuga comeca nela */
	private static Cenario perto(ServerPlayer j, Vec3 p, Rota r) {
		ServerLevel m = j.serverLevel();
		if (Math.abs(p.z + 64) > 9 || p.x < 98 || p.x > 144 || !m.canSeeSky(BlockPos.containing(p.add(0, 1.2, 0))))
			return null;
		var c = r.detras(m, v -> livre(j, p, v), p);
		return c.isEmpty() ? null : daqui(p, c);
	}

	private static boolean livre(ServerPlayer j, Vec3 de, Vec3 ate) {
		return j.level().clip(new net.minecraft.world.level.ClipContext(de.add(0, 1.62, 0), ate, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, j)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	/** da para ver os dois lados do tronco, sem outra arvore na frente? */
	private static boolean limpo(Vec3 de, Mata.Pinheiro p) {
		double dx = p.x() + 0.5 - de.x, dz = p.z() + 0.5 - de.z, l = Math.hypot(dx, dz);
		for (var o : Mata.pinheiros((int) Math.min(de.x, p.x()) - 4, (int) Math.min(de.z, p.z()) - 4, (int) Math.max(de.x, p.x()) + 4, (int) Math.max(de.z, p.z()) + 4)) {
			double ox = o.x() + 0.5 - de.x, oz = o.z() + 0.5 - de.z, frente = (ox * dx + oz * dz) / l;
			if ((o.x() != p.x() || o.z() != p.z()) && frente > 0 && frente < l + 1.5 && Math.abs(ox * dz - oz * dx) / l < 2.9)
				return false;
		}
		return true;
	}

	static int qual(ServerPlayer j) {
		return j.getX() > 40 ? 1 : 0;
	}

	/** quando a mensagem acaba de aparecer na tela */
	static int leu() {
		int t = AVISA;
		for (int i = 1; i <= FALAS; i++)
			t += Missao.dura(Language.getInstance().getOrDefault("lastsignal.fala.jogou." + i));
		return t + 12;
	}

	static void zerar() {
		filme = sumiu = 0;
	}

	private static Cenario lugar;

	static void tique(MinecraftServer s, ServerLevel m, Missao.Dados d, List<ServerPlayer> todos, int relogio) {
		if (d.etapa == Missao.JOGOU) {
			int fim = leu();
			if (relogio == AVISA)
				todos.forEach(j -> Rede.avisar(j, "conversa:jogou:r:" + FALAS));
			if (relogio == fim) {
				ServerPlayer um = todos.get(0);
				int lado = qual(um);
				Rota rota = lado == 0 ? null : new Rota(m);
				lugar = lado == 0 ? cenario(0) : perto(um, um.position(), rota);
				for (int k = 0; lado == 1 && lugar == null && k < 32; k++) {                    // daqui nao se ve nenhuma quina boa: um ou dois passos para o lado resolvem
					Vec3 v = um.position().add((1 + k / 8) * 1.2 * Math.cos(k * Math.PI / 4), 0, (1 + k / 8) * 1.2 * Math.sin(k * Math.PI / 4));
					if (Observador.vazio(m, v.x, Mata.CHAO, v.z, 2))
						lugar = perto(um, new Vec3(v.x, Mata.CHAO + 1, v.z), rota);
				}
				for (int k = 0; lugar == null && k < 40; k++)                                    // entrou numa casa ou ja foi embora: a cena e na rua, em volta do poco
					lugar = perto(um, new Vec3(Lugar.POCO.getX() + 2.5 - k % 8 * (k % 2 == 0 ? 1.5 : -1.5), Mata.CHAO + 1, Lugar.POCO.getZ() + 2.5 - k / 8), rota);
				if (lugar == null)
					lugar = cenario(1);
				Cenario c = lugar;
				m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
				todos.forEach(j -> {
					por(j, m, c.pessoa, c.meio);
					Rede.avisar(j, "cena:mostra:" + lado + ":" + c.arvore.getX() + ":" + c.arvore.getZ() + ":" + c.pessoa.x + ":" + c.pessoa.y + ":" + c.pessoa.z + ":" + c.volta.stream().map(v -> v.x + ";" + v.z).collect(java.util.stream.Collectors.joining(",")));
				});
			}
			if (relogio >= fim + MOSTRA) {
				Missao.passo(s, Missao.FUGA);
				Lugar.porteira(m, true);
				Cenario c = lugar == null ? cenario(qual(todos.get(0))) : lugar;
				var caminho = new ArrayList<>(List.of(c.meio));
				caminho.add(c.pessoa);
				Observador.perseguir(todos.get(0), caminho, 44 + (int) (4 * Math.max(0, 15 - c.meio.distanceTo(c.pessoa))));      // de perto, ele espera mais
			}
			return;
		}
		if (d.etapa != Missao.FUGA)
			return;
		if (filme > 0) {
			filme++;
			if (filme == PARTIDA - 260)
				CasaMae.chamar(m);
			if (filme == PARTIDA)
				chegar(m, todos);
			if (filme == PARTIDA + CasaMae.ABRE)
				CasaMae.porta(m, true);
			if (filme == PARTIDA + CasaMae.SENTA)
				todos.forEach(q -> sentar(q, m));
			if (filme == PARTIDA + CasaMae.SENTA + 6)
				CasaMae.porta(m, false);
			if (filme >= PARTIDA + MAE)
				acabou(s, m, todos);
			return;
		}
		if (Missao.pegando())
			return;
		if (todos.stream().anyMatch(q -> q.getX() < -300)) {                                     // saiu do mundo no meio do filme e voltou: ja tinha escapado
			acabou(s, m, todos);
			return;
		}
		if (relogio % 40 == 1) {
			Lugar.porteira(m, true);
			todos.forEach(j -> j.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0, true, false, false)));
		}
		// morreu, ou saiu do mundo e voltou: ele demora um pouco e vem de novo
		ServerPlayer j = todos.stream().filter(q -> q.isAlive() && !q.isSpectator()).findFirst().orElse(null);
		if (j == null)
			return;
		sumiu = m.getEntities(Coisas.OBSERVADOR.get(), Observador::correndo).isEmpty() ? sumiu + 1 : 0;
		if (sumiu > 160) {
			sumiu = 0;
			Vec3 v = j.getViewVector(1).multiply(-1, 0, -1).normalize().scale(26).add(j.position());
			Observador.perseguir(j, List.of(new Vec3(v.x, Observador.chao(v.x, v.z), v.z)), 10);
			j.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.7F, 0.7F);
		}
		BlockPos g = Lugar.PORTEIRA;
		for (ServerPlayer q : todos) {
			double x = Math.abs(q.getX() - g.getX() - 0.5), falta = g.getZ() - q.getZ();
			if ((x < 45 && falta < -0.6 || Math.hypot(q.getX() - Carro.PARA, q.getZ() - Carro.VAGA) < 7.5) && q.isAlive()) {
				partir(m, todos);
				return;
			}
		}
	}

	/** chegou no carro (ou passou da porteira): o resto e filme */
	private static void partir(ServerLevel m, List<ServerPlayer> todos) {
		filme = 1;
		CasaMae.chamar(m);
		m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		m.getEntities(Coisas.CARRO.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		todos.forEach(j -> {
			por(j, m, new Vec3(60.5, Observador.chao(60.5, 122), 122), new Vec3(55, 0, 131));
			j.removeEffect(MobEffects.MOVEMENT_SPEED);
			Rede.avisar(j, "cena:partida:0");
		});
	}

	/** a pessoa chegou na casa da mae: de manha, com a mesa posta */
	private static void chegar(ServerLevel m, List<ServerPlayer> todos) {
		CasaMae.chamar(m);
		CasaMae.fazer(m);
		var perto = new net.minecraft.world.phys.AABB(CasaMae.CADEIRA, CasaMae.CADEIRA).inflate(24);
		m.getEntitiesOfClass(Mae.class, perto).forEach(net.minecraft.world.entity.Entity::discard);
		m.getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class, perto).forEach(net.minecraft.world.entity.Entity::discard);
		m.setDayTime(Missao.MANHA_FIM);
		todos.forEach(j -> {
			por(j, m, CasaMae.DESCE, CasaMae.PORTA);
			Rede.avisar(j, "cena:mae:0");
		});
	}

	/** a cadeira: um enfeite invisivel que segura a pessoa sentada */
	private static void sentar(ServerPlayer j, ServerLevel m) {
		var c = net.minecraft.world.entity.EntityType.ITEM_DISPLAY.create(m);
		c.moveTo(CasaMae.CADEIRA.x, CasaMae.CADEIRA.y + 0.02, CasaMae.CADEIRA.z, 0, 0);
		m.addFreshEntity(c);
		j.startRiding(c, true);
	}

	private static void acabou(MinecraftServer s, ServerLevel m, List<ServerPlayer> todos) {
		filme = 0;
		var cadeiras = todos.stream().map(net.minecraft.world.entity.Entity::getVehicle).filter(java.util.Objects::nonNull).toList();
		Missao.emCasa(m, todos);                                                               // como em todos os finais: acorda na cabana, atras da tela preta
		cadeiras.forEach(net.minecraft.world.entity.Entity::discard);
		Missao.passo(s, Missao.FUGIU);
		m.setDayTime(Missao.MANHA_FIM);
		Lugar.porteira(m, false);
		todos.forEach(j -> Rede.avisar(j, "fim:2"));
	}

	private static void por(ServerPlayer j, ServerLevel m, Vec3 p, Vec3 olha) {
		j.stopRiding();
		j.closeContainer();
		j.fallDistance = 0;
		j.teleportTo(m, p.x, p.y, p.z, (float) (Mth.atan2(olha.z - p.z, olha.x - p.x) * Mth.RAD_TO_DEG) - 90, 0);
	}
}

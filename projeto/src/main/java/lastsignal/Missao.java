package lastsignal;

import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A historia: quatro dias de contrato (campo, casa, vila e lagoa) e dois finais (o de quem devolve o medalhao continua em Fuga.java). */
@EventBusSubscriber(modid = LastSignal.ID)
public class Missao {
	/** o comeco: do carro, na estrada, ate a cabana */
	static final int ESTRADA = -1;
	static final int ATENDER = 0, EQUIPAR = 1, MOEDAS = 2, CELULAR = 3, ESTRANHO = 4, VOLTAR = 5, NUMERO = 6, CELULAR_2 = 7, ENTREGAR = 8, FIM = 9,
			// o segundo dia: a ligacao, o caminho ate a casa, a chave no quintal e a segunda noite
			ACORDOU = 10, CASA = 11, CHAVE = 12, NOITE_2 = 13,
			// o terceiro dia: a vila velha, a igreja, o livro e a metade do medalhao
			ACORDOU_2 = 14, VILA = 15, IGREJA = 16, LIVRO = 17, METADE = 18, CELULAR_3 = 19, NOITE_3 = 20,
			ACORDOU_3 = 21, COMPRAR = 22, LAGOA = 23, CILINDRO = 24, FUNDO = 25, SUBIR = 26, NUMERO_2 = 27, ESCOLHA = 28, ENTREGOU = 29, JOGOU = 30, FUGA = 31, FUGIU = 32, PEGO = 33;
	/** a hora em que o ultimo dia amanhece */
	static final int MANHA_FIM = 900;
	private static final int MANHA = 1500, TARDE = 12600;
	/** hora do dia em cada moeda achada (0 a 5) e na volta */
	static final int[] HORAS = { 9500, 11300, 12200, 12800, 13400, 14200, 17000 };
	/** quanto tempo a fala fica na tela: as compridas ficam mais, para dar para ler com calma */
	public static int dura(String fala) {
		return 90 + fala.length() * 6 / 5;
	}

	public static final int PAGA = 1500, FORTUNA = 100000;
	/** a cirurgia do Pipoca: tres trabalhos ainda nao pagam, quatro pagam */
	public static final int CIRURGIA = 5500;

	/** o que a loja do celular vende, na ordem da tela; preco 0 = ainda nao esta a venda */
	public static final int[] PRECOS = { 120, 250 };
	/** na lagoa, da outra metade ate a tela apagar */
	private static final int SOME = 170;
	/** da compra ate a caixa aparecer na varanda: na hora */
	private static final int DEMORA = 1;

	public static net.minecraft.world.item.Item produto(int i) {
		return (i == 0 ? Coisas.DETECTOR_SINAIS : Coisas.DETECTOR_AGUA).get();
	}

	/** quem fala e quantas falas; os textos estao em gerar_textos.py */
	enum Conversa {
		CONTRATO("m", 7), CINCO("m", 4), AGUA("d", 5), CAIXA("m", 4), CASA("m", 5), VILA("m", 5), LIVRO("l", 6), PAGOU("m", 4), LAGOA("m", 5), ESCOLHA("d", 6);

		final String quem;
		final int falas;

		Conversa(String quem, int falas) {
			this.quem = quem;
			this.falas = falas;
		}
	}

	/** o que esta enterrado: moeda, sucata, ou o sinal estranho (o ultimo) */
	record Alvo(int x, int z, String o) {
	}

	private static final Alvo[] ALVOS = { new Alvo(-8, -91, "moeda"), new Alvo(13, -99, "moeda"), new Alvo(-19, -107, "moeda"), new Alvo(9, -114, "moeda"), new Alvo(-5, -119, "moeda"),
			new Alvo(4, -95, "prego"), new Alvo(-124, -55, "lata"), new Alvo(-117, -51, "ferradura"), new Alvo(16, -119, "foto"), new Alvo(-114, -55, "chave"),
			new Alvo(149, -78, "fivela"), new Alvo(152, -83, "colher"), new Alvo(158, -82, "metade"), new Alvo(-40, 95, "anzol"), new Alvo(-58, 99, "relogio"), new Alvo(-45, 112, "metade") };
	private static final int PREGO = 5, LATA = 6, FERRADURA = 7, FOTO = 8, ENTERRADA = 9, FIVELA = 10, COLHER = 11, METADE_1 = 12, ANZOL = 13, RELOGIO = 14, METADE_2 = 15;

	/** o que o detector mostra agora: primeiro a sucata, depois o que se procura. No campo, um prego e entao todas as moedas; no quintal, a lata, a ferradura e a chave */
	private static boolean vale(Dados d, int i) {
		return !d.achou(i) && switch (i) {
			case PREGO -> d.etapa == MOEDAS && d.moedas() == 0;
			case LATA -> d.etapa == CHAVE;
			case FERRADURA -> d.etapa == CHAVE && d.achou(LATA);
			case ENTERRADA -> d.etapa == CHAVE && d.achou(LATA) && d.achou(FERRADURA);
			case FOTO -> d.etapa == ESTRANHO;
			case FIVELA -> d.etapa == METADE;
			case COLHER -> d.etapa == METADE && d.achou(FIVELA);
			case METADE_1 -> d.etapa == METADE && d.achou(COLHER);
			case ANZOL -> d.etapa == FUNDO;
			case RELOGIO -> d.etapa == FUNDO && d.achou(ANZOL);
			case METADE_2 -> d.etapa == FUNDO && d.achou(RELOGIO);
			default -> d.etapa == MOEDAS && (d.achou(PREGO) || d.moedas() > 0);
		};
	}

	/** quem esta com a lanterna apagada; ela comeca acesa a cada vez que se entra */
	static final java.util.Set<java.util.UUID> APAGADAS = new java.util.HashSet<>();

	static class Dados extends SavedData {
		int etapa, versao, achados, creditos;
		/** loja: um bit para cada produto comprado; o que esta para chegar (0 = nada, senao produto + 1) e quanto falta (0 = ja esta na varanda) */
		int compras, pedido, falta;
		/** fotos dos moradores ja pegas, um bit para cada (Coisas.RETRATOS) */
		int fotos;
		/** ja viu o filme da chegada; e a porteira ja se fechou atras dela */
		boolean veio, fechou;
		/** na noite do cemiterio, ja entrou na cabana: so entao o Sr. Miller manda trancar a porta */
		boolean emCasa;
		/** mensagens e e-mails ja abertos, um bit para cada */
		long lidas;

		static Dados ler(CompoundTag t, HolderLookup.Provider p) {
			Dados d = new Dados();
			d.etapa = t.getInt("etapa");
			d.versao = t.getInt("versao");
			d.achados = t.getInt("achados");
			d.creditos = t.getInt("creditos");
			d.lidas = t.getLong("lidas");
			d.compras = t.getInt("compras");
			d.pedido = t.getInt("pedido");
			d.falta = t.getInt("falta");
			d.fotos = t.getInt("fotos");
			d.veio = t.getBoolean("veio");
			d.fechou = t.getBoolean("fechou");
			d.emCasa = t.getBoolean("emCasa");
			return d;
		}

		@Override
		public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
			t.putInt("etapa", etapa);
			t.putInt("versao", versao);
			t.putInt("achados", achados);
			t.putInt("creditos", creditos);
			t.putLong("lidas", lidas);
			t.putInt("compras", compras);
			t.putInt("pedido", pedido);
			t.putInt("falta", falta);
			t.putInt("fotos", fotos);
			t.putBoolean("veio", veio);
			t.putBoolean("fechou", fechou);
			t.putBoolean("emCasa", emCasa);
			return t;
		}

		int moedas() {
			return Integer.bitCount(achados & 31);
		}

		boolean achou(int i) {
			return (achados >> i & 1) == 1;
		}
	}

	// o que esta acontecendo agora; se o mundo fechar no meio, o telefone toca de novo
	private static Conversa conversa;
	private static int falando, relogio, engano, golpes, vigia = 900, batidas, batendo, silencio, badaladas, fundo, oque, sumido, entrada, desaba, chegando;
	/** maior que 0 = ele procura a pessoa que saiu correndo da igreja: 1 = ate ela se esconder; 2 = achou, a cena passa e ele recomeca */
	private static int caca;
	/** o filme em que ele entra pela janela da igreja: quanto dura, e quando a vidraca estoura */
	public static final int ENTRADA = 226, ESTOURA = 32;
	private static BlockPos buraco;

	static Dados dados(MinecraftServer s) {
		return s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Dados::new, Dados::ler), LastSignal.ID);
	}

	static void zerar() {
		conversa = null;
		engano = golpes = batidas = batendo = silencio = relogio = badaladas = fundo = sumido = entrada = caca = desaba = chegando = vindo = 0;
		vigia = 900;
		buraco = null;
		Fuga.zerar();
	}

	/** o filme em que ele pega a pessoa esta rodando */
	static boolean pegando() {
		return pega > 0;
	}

	/** a pessoa sumiu da vista dele por tempo bastante */
	static void escapou(ServerPlayer j) {
		caca = 0;
		vigia = 900;
		j.server.getPlayerList().getPlayers().forEach(q -> Rede.avisar(q, "esconda:0"));
		if (j.isAlive())
			pensar(j.server, "escondeu");
	}

	/** ele achou a pessoa: agarra ali mesmo, a tela escurece, e ela volta para a igreja para tentar de novo */
	static void achou() {
		if (pega == 0 && caca == 1) {
			caca = 2;
			pega = VEM - 1;
		}
	}

	/** o filme da janela, e depois ele solto na vila */
	private static void igreja(ServerLevel m, List<ServerPlayer> todos) {
		if (caca == 1 && relogio % 20 == 0)
			todos.forEach(j -> Rede.avisar(j, "esconda:1"));
		if (entrada == 0)
			return;
		if (entrada == 1) {
			m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
			for (ServerPlayer j : todos) {
				naNave(m, j, -90);
				Rede.avisar(j, "cena:igreja:0");
			}
		}
		if (entrada == ESTOURA)
			Observador.estoura(m);
		if (entrada == ENTRADA - 12)
			todos.forEach(j -> Rede.avisar(j, "esconda:1"));
		if (++entrada > ENTRADA) {
			entrada = 0;
			comecaCaca(todos, 34);
		}
	}

	private static void naNave(ServerLevel m, ServerPlayer j, float giro) {
		j.stopRiding();
		j.closeContainer();
		j.fallDistance = 0;
		j.teleportTo(m, Observador.NAVE.x, Observador.NAVE.y, Observador.NAVE.z, giro, 0);
	}

	private static void comecaCaca(List<ServerPlayer> todos, int espera) {
		if (todos.isEmpty())
			return;
		caca = 1;
		vigia = 900;
		todos.forEach(j -> Rede.avisar(j, "esconda:1"));
		Observador.cacar(todos.get(0), espera);
	}

	/** na fuga, ele chegou perto demais */
	static void alcancou(ServerPlayer j) {
		if (pega == 0 && Fuga.filme == 0)
			pega = VEM - 1;
	}

	@SubscribeEvent
	public static void outroMundo(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) {
		zerar();
		pega = 0;
	}

	/** o lugar muda um pouco de mundo para mundo */
	static BlockPos alvo(ServerLevel m, int i) {
		if (ALVOS[i].o.equals("metade"))                                              // estes tem lugar certo: na frente da pedra preta e na beirada do poco
			return new BlockPos(ALVOS[i].x, Mata.altura(ALVOS[i].x, ALVOS[i].z), ALVOS[i].z);
		long s = m.getSeed() * 31 + i * 7919L;
		int x = ALVOS[i].x + (int) Math.floorMod(s >> 7, 5L) - 2, z = ALVOS[i].z + (int) Math.floorMod(s >> 17, 5L) - 2;
		return new BlockPos(x, Mata.altura(x, z), z);
	}

	static void passo(MinecraftServer s, int etapa) {
		Dados d = dados(s);
		d.etapa = etapa;
		d.emCasa = false;
		d.setDirty();
		relogio = 0;
	}

	private static void conversar(MinecraftServer s, Conversa c) {
		conversa = c;
		falando = 20;                                                             // uma folga, para o celular acabar de falar antes
		for (int i = 1; i <= c.falas; i++)
			falando += dura(net.minecraft.locale.Language.getInstance().getOrDefault("lastsignal.fala." + c.name().toLowerCase() + "." + i));
		for (ServerPlayer j : s.getPlayerList().getPlayers())
			Rede.avisar(j, "conversa:" + c.name().toLowerCase() + ":" + c.quem + ":" + c.falas);
	}

	private static void pensar(MinecraftServer s, String o) {
		for (ServerPlayer j : s.getPlayerList().getPlayers())
			Rede.avisar(j, "conversa:" + o + ":q:" + (o.equals("porteira") ? 2 : 1));
	}

	/** acabou a ligacao: a historia anda */
	static void desligou(MinecraftServer s) {
		Conversa c = conversa;
		conversa = null;
		switch (c) {
			case CONTRATO -> passo(s, EQUIPAR);
			case CINCO -> {
				passo(s, ESTRANHO);
				pensar(s, "de_novo");
			}
			case AGUA -> {
				passo(s, CELULAR_2);
				batidas = 60;
			}
			case CAIXA -> {
				passo(s, ENTREGAR);
				Lugar.luzes(s.overworld(), true);
			}
			case CASA -> passo(s, CASA);
			case VILA -> passo(s, VILA);
			case LIVRO -> {
				if (dados(s).etapa != LIVRO)                                          // so estava relendo
					return;
				passo(s, METADE);
				Lugar.velas(s.overworld(), true);
				pensar(s, "velas");
				entrada = 1;                                                            // fechou o livro: o filme dele entrando comeca na hora
			}
			case ESCOLHA -> passo(s, ESCOLHA);
			case PAGOU -> {
				Dados d = dados(s);
				d.creditos += PAGA;
				passo(s, NOITE_3);
			}
			case LAGOA -> passo(s, COMPRAR);
		}
	}

	/** a porta da igreja: diz se ficou fechada */
	static boolean trancada(ServerPlayer j) {
		Dados d = dados(j.server);
		if (d.etapa > IGREJA)
			return false;
		if (d.etapa < IGREJA || !Coisas.tem(j, Coisas.CHAVE.get())) {
			j.serverLevel().playSound(null, Lugar.IGREJA, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 0.7F);
			if (conversa == null)
				Rede.avisar(j, "conversa:trancada:q:1");
			return true;
		}
		j.serverLevel().playSound(null, Lugar.IGREJA, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 0.6F);
		passo(j.server, LIVRO);
		return false;
	}

	static void livro(ServerPlayer j) {
		if (conversa == null && dados(j.server).etapa >= LIVRO)
			conversar(j.server, Conversa.LIVRO);
	}

	/** caixa de equipamento ou caixa de entrega */
	static void mexeu(ServerPlayer j, Block b, BlockPos p) {
		MinecraftServer s = j.server;
		Dados d = dados(s);
		if (conversa != null)
			return;
		int foto = Coisas.retrato(b);
		if (foto >= 0) {
			ServerLevel m = j.serverLevel();
			m.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			m.playSound(null, p, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1, 0.8F);
			d.fotos |= 1 << foto;
			d.setDirty();
			Coisas.dar(j, Coisas.FOTOS.get(foto).toStack());
			Rede.avisar(j, "mostra:" + Coisas.RETRATOS.get(foto));
			Rede.avisar(j, "conversa:" + Coisas.RETRATOS.get(foto) + ":q:1");
		} else if (b == Coisas.EQUIPAMENTO.get()) {
			if (p.equals(Lugar.CILINDRO)) {
				if (d.etapa < LAGOA || Coisas.tem(j, Coisas.CILINDRO.get()) && Coisas.tem(j, Coisas.OCULOS.get()))
					return;
				ter(j, Coisas.CILINDRO, true);
				ter(j, Coisas.OCULOS, true);
				j.serverLevel().setBlock(p, j.serverLevel().getBlockState(p).setValue(Coisas.Aparelho.LIGADO, false), Block.UPDATE_ALL);
				j.serverLevel().playSound(null, p, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.8F, 0.8F);
				if (d.etapa <= CILINDRO)
					passo(s, FUNDO);
				return;
			}
			if (d.etapa == ATENDER) {
				Rede.avisar(j, "conversa:atende_antes:q:1");
				return;
			}
			Coisas.equipar(j);
			j.serverLevel().setBlock(p, j.serverLevel().getBlockState(p).setValue(Coisas.Aparelho.LIGADO, false), Block.UPDATE_ALL);
			j.serverLevel().playSound(null, p, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.8F, 0.8F);
			if (d.etapa == EQUIPAR)
				passo(s, MOEDAS);
		} else if (b == Coisas.PACOTE.get()) {
			Lugar.pacote(j.serverLevel(), false);
			j.serverLevel().playSound(null, p, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1, 0.7F);
			j.serverLevel().sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
			if (d.pedido > 0)
				Coisas.dar(j, new ItemStack(produto(d.pedido - 1)));
			d.pedido = 0;
			d.setDirty();
		} else if (b == Coisas.ENTREGA.get() && d.etapa == ENTREGAR) {
			tirar(j, Coisas.MOEDA.get());
			d.creditos += PAGA;
			j.serverLevel().playSound(null, p, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.7F);
			passo(s, FIM);
		} else if (b == Coisas.ENTREGA.get() && d.etapa == ESCOLHA && Coisas.tem(j, Coisas.MEDALHAO.get())) {       // o final do contrato
			tirar(j, Coisas.MEDALHAO.get());
			d.creditos += FORTUNA;
			j.serverLevel().playSound(null, p, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.9F, 0.5F);
			passo(s, ENTREGOU);
			pega = 1;
		}
	}

	/** maior que 0 = ha quantos tiques o medalhao foi entregue: as luzes se apagam, ele vem correndo pela trilha e pega a pessoa */
	static int pega;
	static final int ESCURO = 26, VEM = 70;
	/** quanto dura a tela preta de quem entregou (7 segundos), e quando a pessoa ja esta de volta na cabana, atras da tela de final */
	public static final int PRETO = 140;
	private static final int TELA = VEM + Observador.FECHA + 6, ACORDA = TELA + 20;

	static void pegar(MinecraftServer s, ServerLevel m, Dados d, List<ServerPlayer> todos) {
		if (pega == 0)
			return;
		pega++;
		boolean fugindo = d.etapa == FUGA;
		if (caca == 2 && pega == TELA) {
			todos.forEach(j -> {
				naNave(m, j, 90);
				Rede.avisar(j, "fim:0");
			});
			return;
		}
		if (caca == 2 && pega > TELA) {
			if (pega > TELA + 60) {
				pega = 0;
				comecaCaca(todos, 50);
			}
			return;
		}
		if (pega == ESCURO) {
			Lugar.luzes(m, false);
			m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
			todos.forEach(j -> j.playNotifySound(SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.8F, 0.5F));
		}
		if (pega == VEM && (fugindo || caca == 2))
			agarrar(m, todos);
		else if (pega == VEM)
			for (ServerPlayer j : todos) {
				j.stopRiding();
				j.closeContainer();
				var v = Observador.trilha(0);
				var o = Observador.trilha(8);
				j.teleportTo(m, v.x, v.y, v.z, (float) (Mth.atan2(o.z - v.z, o.x - v.x) * Mth.RAD_TO_DEG) - 90, 0);
				Rede.avisar(j, "cena");
			}
		if (pega == TELA)
			todos.forEach(j -> Rede.avisar(j, fugindo ? "fim:3" : "fim:1"));
		if (pega == ACORDA) {
			emCasa(m, todos);
			if (fugindo) {
				Fuga.zerar();
				m.getEntities(Coisas.CARRO.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
				Lugar.porteira(m, false);
				passo(s, PEGO);
			}
		}
		if (pega >= TELA + PRETO)
			pega = 0;
	}

	/** na fuga ele agarra a pessoa ali mesmo: a cena pula a corrida e comeca no bote */
	private static void agarrar(ServerLevel m, List<ServerPlayer> todos) {
		var o = m.getEntities(Coisas.OBSERVADOR.get(), q -> true).stream().findFirst().orElse(null);
		for (ServerPlayer j : todos) {
			j.stopRiding();
			j.closeContainer();
			j.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
			double dx = o == null ? 0 : o.getX() - j.getX(), dz = o == null ? 0 : o.getZ() - j.getZ();
			int lado = dx * dx + dz * dz < 0.01 ? (int) j.getYRot() : (int) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
			Rede.avisar(j, "cena:agarra:" + lado);
		}
		m.getEntities(Coisas.OBSERVADOR.get(), q -> true).forEach(net.minecraft.world.entity.Entity::discard);
		pega += Observador.CHEGA - 3;
	}

	/** final 1: quem entregou o medalhao nao morre; aparece dentro da cabana ja com a tela de final, e a historia acaba ali */
	static void emCasa(ServerLevel m, List<ServerPlayer> todos) {
		m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		m.setDayTime(MANHA);
		m.setWeatherParameters(1000000, 0, false, false);
		Lugar.luzes(m, true);
		for (ServerPlayer j : todos) {
			j.stopRiding();
			j.closeContainer();
			j.fallDistance = 0;
			j.teleportTo(m, Lugar.CAMA.getX() + 0.5, Lugar.CAMA.getY(), Lugar.CAMA.getZ() + 0.5, 180, 0);
		}
	}

	private static void tirar(ServerPlayer j, net.minecraft.world.item.Item o) {
		for (int i = 0; i < j.getInventory().getContainerSize(); i++)
			if (j.getInventory().getItem(i).is(o))
				j.getInventory().setItem(i, ItemStack.EMPTY);
	}

	/** o que a pessoa fez na tela do celular: atender, recusar, desligar, ou "leu:numeros" */
	static void pediu(ServerPlayer j, String o) {
		MinecraftServer s = j.server;
		Dados d = dados(s);
		if (o.startsWith("lanterna:")) {
			if (o.endsWith("0"))
				APAGADAS.add(j.getUUID());
			else
				APAGADAS.remove(j.getUUID());
			return;
		}
		if (o.equals("vinda")) {
			if (vindo == 1)
				vindo = 2;
			return;
		}
		if (o.startsWith("compra:")) {
			comprar(j, d, o.equals("compra:0") ? 0 : o.equals("compra:1") ? 1 : -1);
			return;
		}
		if (o.startsWith("leu:")) {
			try {
				d.lidas |= Long.parseLong(o.substring(4));
				if (d.etapa == ATENDER)
					relogio = Math.max(relogio, LIGA - ABRIU);
				d.setDirty();
			} catch (NumberFormatException e) {
				return;
			}
		} else if (o.equals("desligar") && conversa != null)
			for (ServerPlayer q : s.getPlayerList().getPlayers())
				Rede.avisar(q, "cala");
		if (o.equals("desligar") && conversa != null)
			desligou(s);
		if (!tocando(d.etapa) || !Coisas.tem(j, Coisas.CELULAR.get()))
			return;
		if (o.equals("recusar"))
			silencio = 180;                                                          // ele liga de novo
		else if (o.equals("atender"))
			conversar(s, ligacao(d.etapa));
	}

	/** so uma entrega de cada vez, e so com dinheiro na conta */
	private static void comprar(ServerPlayer j, Dados d, int i) {
		if (i < 0 || Coisas.tem(j, produto(i)) || PRECOS[i] == 0 || d.creditos < PRECOS[i] || d.pedido > 0 || (d.compras >> i & 1) == 1)
			return;
		d.creditos -= PRECOS[i];
		d.compras |= 1 << i;
		d.pedido = i + 1;
		d.falta = DEMORA;
		d.setDirty();
	}

	/** a caixa aparece na varanda, e alguem bate na porta para avisar */
	static void entregar(ServerLevel m, Dados d) {
		if (d.pedido == 0 || d.falta == 0 || --d.falta > 0)
			return;
		d.setDirty();
		Lugar.pacote(m, true);
		if (batidas == 0 && conversa == null)
			batidas = 1;
	}

	static Conversa ligacao(int e) {
		return switch (e) {
			case ATENDER -> Conversa.CONTRATO;
			case CELULAR -> Conversa.CINCO;
			case NUMERO -> Conversa.AGUA;
			case CELULAR_2 -> Conversa.CAIXA;
			case ACORDOU -> Conversa.CASA;
			case ACORDOU_2 -> Conversa.VILA;
			case CELULAR_3 -> Conversa.PAGOU;
			case NUMERO_2 -> Conversa.ESCOLHA;
			case ACORDOU_3 -> Conversa.LAGOA;
			default -> null;
		};
	}

	/** a primeira ligacao: 10 segundos depois de a pessoa abrir a mensagem do Sr. Miller; sem abrir, um minuto */
	static final int LIGA = 1200, ABRIU = 200;

	static boolean tocando(int e) {
		return conversa == null && silencio == 0 && batidas == 0 && ligacao(e) != null && relogio > (e == ATENDER ? LIGA : e == NUMERO ? 30 : 70);
	}

	/** um golpe de pa: no terceiro o chao abre */
	static void cavou(ServerPlayer j, BlockPos p) {
		golpes = p.equals(buraco) ? golpes + 1 : 1;
		buraco = p;
		if (golpes < 3)
			return;
		golpes = 0;
		ServerLevel m = j.serverLevel();
		m.setBlock(p, Coisas.REMEXIDA.get().defaultBlockState(), Block.UPDATE_ALL);
		Dados d = dados(j.server);
		int i = perto(m, d, p.getX() + 0.5, p.getZ() + 0.5);
		if (i < 0 || distancia(m, i, p.getX() + 0.5, p.getZ() + 0.5) > 2.3)
			return;
		var o = switch (ALVOS[i].o) {
			case "moeda" -> Coisas.MOEDA;
			case "prego" -> Coisas.PREGO;
			case "lata" -> Coisas.LATA;
			case "ferradura" -> Coisas.FERRADURA;
			case "chave" -> Coisas.CHAVE;
			case "fivela" -> Coisas.FIVELA;
			case "colher" -> Coisas.COLHER;
			case "anzol" -> Coisas.ANZOL;
			case "relogio" -> Coisas.RELOGIO;
			case "metade" -> i == METADE_2 ? Coisas.MEDALHAO : Coisas.METADE;
			default -> Coisas.FOTO;
		};
		if (i >= ANZOL) {                                                             // na agua as coisas boiam para longe: vai direto para a mao
			if (i == METADE_2)
				tirar(j, Coisas.METADE.get());
			Coisas.dar(j, new ItemStack(o.get()));
		} else
			cair(m, p, new ItemStack(o.get()));
		m.sendParticles(ParticleTypes.WAX_ON, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 8, 0.25, 0.2, 0.25, 0.5);
		m.playSound(null, p, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
		int antes = d.moedas();
		d.achados |= 1 << i;
		d.setDirty();
		if (i == FOTO) {
			passo(j.server, VOLTAR);
			pensar(j.server, "foto");
			vigia = 160;
		} else if (i == ENTERRADA) {
			passo(j.server, NOITE_2);
			d.creditos += PAGA;
			boolean aberta = Lugar.casaAberta(m);                                   // a porta da casa mexe sozinha: aberta, ela bate; fechada, ela se abre
			Lugar.portaDaCasa(m, !aberta);
			pensar(j.server, aberta ? "chave" : "chave_abriu");
			vigia = 120;
		} else if (i == METADE_1) {
			passo(j.server, CELULAR_3);
			badaladas = 7 * Sino.BATE;                                                       // o sino toca sete vezes, e a torre esta vazia
			relogio = 50 - badaladas;                                                         // e o Sr. Miller liga assim que o sino se cala
			pensar(j.server, "sino");
			vigia = 90;
		} else if (i == METADE_2) {
			d.creditos += PAGA;
			passo(j.server, SUBIR);
			pensar(j.server, "juntas");
			desaba = 1;
		} else if (i == ANZOL || i == RELOGIO) {
			pensar(j.server, i == ANZOL ? "anzol" : "relogio");
			fundo = 70;
			oque = i == ANZOL ? Gigante.VULTO : Gigante.MAO;
		} else if (d.moedas() > antes)
			moeda(j, d.moedas());
		else
			pensar(j.server, i == FERRADURA ? "sucata_2" : i == COLHER ? "colher" : i == FIVELA ? "fivela" : "sucata");
	}

	private static void cair(ServerLevel m, BlockPos p, ItemStack o) {
		ItemEntity caido = new ItemEntity(m, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, o, 0, 0.22, 0);
		caido.setPickUpDelay(12);
		caido.setUnlimitedLifetime();
		m.addFreshEntity(caido);
	}

	private static void moeda(ServerPlayer j, int n) {
		ServerLevel m = j.serverLevel();
		switch (n) {
			case 1 -> vigia = 200;
			case 2 -> pensar(j.server, "estalo");
			case 3 -> engano = 200;                                                 // o detector apita sem nada enterrado, cada vez mais perto
			case 4 -> {
				Lugar.espantalho(m, Lugar.ESPANTALHO, Direction.SOUTH, false);
				vigia = 260;
			}
			case 5 -> passo(j.server, CELULAR);
			default -> {
			}
		}
	}

	private static double distancia(ServerLevel m, int i, double x, double z) {
		BlockPos p = alvo(m, i);
		return Math.hypot(p.getX() + 0.5 - x, p.getZ() + 0.5 - z);
	}

	/** o alvo mais perto que ainda esta enterrado; o estranho so existe na hora dele */
	private static int perto(ServerLevel m, Dados d, double x, double z) {
		int melhor = -1;
		for (int i = 0; i < ALVOS.length; i++)
			if (vale(d, i) && (melhor < 0 || distancia(m, i, x, z) < distancia(m, melhor, x, z)))
				melhor = i;
		return melhor;
	}

	/** forca do sinal, de 0 a 100: chia de longe (ate 24 blocos, quase o campo todo), fica forte a menos de 6 */
	static int sinal(ServerLevel m, Dados d, double x, double z) {
		int i = perto(m, d, x, z);
		double longe = i < 0 ? 99 : distancia(m, i, x, z);
		return longe > 24 ? 0 : longe > 6 ? (int) (4 + 26 * (24 - longe) / 18) : (int) Math.min(100, 30 + 75 * (6 - longe) / 5);
	}

	/** para os testes: finge que o tempo passou */
	static void esperar(int n) {
		relogio += n;
		silencio = Math.max(0, silencio - n);
	}

	@SubscribeEvent
	public static void tique(ServerTickEvent.Post event) {
		MinecraftServer s = event.getServer();
		ServerLevel m = s.overworld();
		List<ServerPlayer> todos = s.getPlayerList().getPlayers();
		if (todos.isEmpty() || !Lugar.aqui(m))
			return;
		Dados d = dados(s);
		relogio++;
		if (conversa != null && --falando < 0)
			desligou(s);
		tempo(m, d);
		if (silencio > 0)
			silencio--;
		if (tocando(d.etapa) && relogio % 84 == 1) {
			boolean estranho = d.etapa == NUMERO;
			todos.forEach(j -> {
				Coisas.tocar(j, "toque", estranho ? 0.48F : 0.32F, estranho ? 0.72F : 1);
				Coisas.tocar(j, "celular", 0.32F, estranho ? 0.8F : 1);
			});
		}
		if (relogio % 100 == 0 && ligacao(d.etapa) != null && todos.stream().noneMatch(j -> Coisas.tem(j, Coisas.CELULAR.get())))      // perdeu o celular: a historia nao pode parar
			Coisas.dar(todos.get(0), Coisas.CELULAR.toStack());
		boolean aberta = m.getBlockState(Lugar.PORTA).getOptionalValue(net.minecraft.world.level.block.DoorBlock.OPEN).orElse(true);
		if (batidas > 0 && --batidas == 0 && !aberta) {
			Coisas.tocar(m, Lugar.PORTA, "batidas", 1.6F, 1);
			batendo = 90;
		}
		if (batendo > 0 && (--batendo == 0 || aberta)) {                          // abriu a porta: as batidas param na hora, e nao ha ninguem
			if (aberta)
				todos.forEach(j -> j.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(LastSignal.id("batidas"), null)));
			batendo = 0;
		}
		entregar(m, d);
		if (engano > 0 && --engano == 0)
			Observador.aparecer(todos.get(0), 22, 34, false);
		for (ServerPlayer j : todos)
			if ((d.etapa == VOLTAR) && Lugar.naCabana(j.blockPosition())) {
				passo(s, NUMERO);
				break;
			}
		if (d.etapa == VOLTAR)
			caminho(m, todos.get(0));
		chegouEmCasa(d, todos);
		for (ServerPlayer j : todos)
			if (d.etapa == CASA && j.level() == m && Math.hypot(j.getX() - Lugar.CASA.getX(), j.getZ() - Lugar.CASA.getZ()) < 15) {
				passo(s, CHAVE);
				pensar(s, "chegou_casa");
				vigia = 300;
				break;
			}
		estrada(s, m, d, todos);
		vila(s, m, d, todos);
		pegar(s, m, d, todos);
		lagoa(s, m, d, todos);
		Fuga.tique(s, m, d, todos, relogio);
		vigiar(d, todos.get(m.random.nextInt(todos.size())));
		if (s.getTickCount() % 4 == 0)
			todos.forEach(j -> estado(m, d, j));
	}

	static void chegouEmCasa(Dados d, List<ServerPlayer> todos) {
		boolean sim = d.etapa == NOITE_3 && (d.emCasa || todos.stream().anyMatch(j -> Lugar.naCabana(j.blockPosition())));
		if (sim != d.emCasa) {
			d.emCasa = sim;
			d.setDirty();
		}
	}

	/** quanto dura a viagem, em que quem joga conta a historia do Pipoca, e o filme inteiro do comeco, ate estacionar */
	public static final int VIAGEM = 1130, VINDA = VIAGEM + 266;
	private static int vindo, espera;

	/** o comeco: o filme do carro, a porteira, e a caminhada ate a cabana. E o carro, que fica estacionado la na frente a historia toda */
	static void estrada(MinecraftServer s, ServerLevel m, Dados d, List<ServerPlayer> todos) {
		if (d.etapa == ESTRADA && !d.veio) {
			d.veio = true;
			d.setDirty();
			vindo = 1;
			espera = 0;
			m.getEntities(Coisas.CARRO.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
			Lugar.folhas(m, false);
			todos.forEach(j -> {
				naEstrada(j);
				Rede.avisar(j, "cena:estrada:0");
			});
		}
		if (vindo > 0) {
			if (vindo == 1 && ++espera < 900)                                              // a tela avisa quando a mata chegou e o filme comecou
				return;
			if (++vindo == VIAGEM + 50)                                                                // a porteira se abre sozinha na frente do carro
				Lugar.folhas(m, true);
			if (vindo == VINDA - 60)                                                      // ja fica la quando o filme acaba; durante o filme so se ve o da cena
				Carro.estacionar(m);
			if (vindo > VINDA)
				vindo = 0;
			return;
		}
		if (relogio % 20 == 0 && Fuga.filme == 0 && d.etapa != FUGIU && m.isLoaded(BlockPos.containing(Carro.PARA, Mata.CHAO + 1, Carro.VAGA)) && m.getEntities(Coisas.CARRO.get(), o -> true).isEmpty())
			Carro.estacionar(m);
		if (d.etapa != ESTRADA)
			return;
		if (semDetector(s)) {                                                           // sem o detector nao adianta ir para a cabana
			for (ServerPlayer j : todos) {
				double x = j.getX() - Carro.PARA, z = j.getZ() - Carro.VAGA, l = Math.hypot(x, z);
				if (l < 14 || j.level() != m || j.isSpectator())
					continue;
				double k = l > 40 ? 5 / l : 13.2 / l, nx = l > 40 ? Fuga.CHEGOU.x : Carro.PARA + x * k, nz = l > 40 ? Fuga.CHEGOU.z : Carro.VAGA + z * k;
				j.connection.teleport(nx, Observador.chao(nx, nz), nz, j.getYRot(), j.getXRot());
				if (conversa == null && relogio - lembrou > 100 || lembrou > relogio) {
					lembrou = relogio;
					pensar(s, "sem_detector");
				}
			}
			return;
		}
		if (relogio % 20 == 0 && !d.fechou && todos.stream().allMatch(j -> j.getZ() < Lugar.PORTEIRA.getZ() - 18)) {      // ja entrou no terreno: a porteira se fecha sozinha
			d.fechou = true;
			d.setDirty();
			Lugar.folhas(m, false);
			for (ServerPlayer j : todos) {
				m.playSound(null, j.getX(), j.getY(), j.getZ() + 14, SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 1.4F, 0.5F);
				m.playSound(null, j.getX(), j.getY(), j.getZ() + 14, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1, 0.5F);
			}
			pensar(s, "porteira");
		}
		if (todos.stream().anyMatch(j -> j.level() == m && Lugar.naCabana(j.blockPosition())))
			passo(s, ATENDER);                                                              // entrou na cabana: chegam as mensagens do Sr. Miller, e depois ele liga
	}

	private static int lembrou;

	/** o detector e de quem joga: veio dentro do carro, e ainda esta la */
	static boolean semDetector(MinecraftServer s) {
		return dados(s).etapa == ESTRADA && s.getPlayerList().getPlayers().stream().noneMatch(j -> Coisas.tem(j, Coisas.DETECTOR.get()));
	}

	/** mexeu no carro: no comeco, para pegar o detector; depois, antes da hora */
	static void noCarro(ServerPlayer j, Carro c) {
		if (dados(j.server).etapa == ESTRADA && !Coisas.tem(j, Coisas.DETECTOR.get())) {
			c.abrir();
			Coisas.dar(j, Coisas.DETECTOR.toStack());
			j.serverLevel().playSound(null, j.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 0.8F);
			pensar(j.server, "com_detector");
			return;
		}
		if (dados(j.server).etapa < FUGA && conversa == null)
			pensar(j.server, "carro");
	}

	/** quanto dura o filme da chegada na vila, em tiques */
	public static final int CHEGADA = 250;

	static void vila(MinecraftServer s, ServerLevel m, Dados d, List<ServerPlayer> todos) {
		if (badaladas > 0 && badaladas-- % Sino.BATE == 0)
			Sino.tocar(m);
		igreja(m, todos);
		if (d.etapa == VILA && todos.stream().anyMatch(j -> j.level() == m && Math.hypot(j.getX() - 125, j.getZ() + 64) < 27)) {
			passo(s, IGREJA);
			chegando = 1;
			vigia = 260 + CHEGADA;
			m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
			todos.stream().filter(j -> j.level() == m).forEach(j -> Rede.avisar(j, "cena:vila:0"));
		}
		if (chegando > 0) {
			if (chegando == 150)                                                          // a torre aparece e o sino bate sozinho
				badaladas = 3 * Sino.BATE;
			if (++chegando > CHEGADA + 6) {
				chegando = 0;
				pensar(s, "chegou_vila");
			}
		}
		if (d.etapa == IGREJA && relogio % 100 == 0 && todos.stream().noneMatch(j -> Coisas.tem(j, Coisas.CHAVE.get())))        // perdeu a chave: ela volta
			Coisas.dar(todos.get(0), Coisas.CHAVE.toStack());
	}

	static void lagoa(MinecraftServer s, ServerLevel m, Dados d, List<ServerPlayer> todos) {
		for (ServerPlayer j : todos)                                                    // com o cilindro, o ar dura oito vezes mais
			if (j.isUnderWater() && j.tickCount % 8 != 0 && j.getAirSupply() < j.getMaxAirSupply() && Coisas.tem(j, Coisas.CILINDRO.get()))
				j.setAirSupply(j.getAirSupply() + 1);
		if (d.etapa < COMPRAR || d.etapa > ESCOLHA)
			return;
		if (d.etapa == COMPRAR && todos.stream().anyMatch(j -> Coisas.tem(j, Coisas.DETECTOR_AGUA.get())))
			passo(s, LAGOA);
		if (d.etapa == LAGOA && todos.stream().anyMatch(j -> j.level() == m && Math.hypot(j.getX() - Lugar.LAGOA.getX(), j.getZ() - Lugar.LAGOA.getZ()) < 14)) {
			passo(s, CILINDRO);
			pensar(s, "chegou_lagoa");
			if (todos.stream().anyMatch(j -> Coisas.tem(j, Coisas.CILINDRO.get())))
				passo(s, FUNDO);
		}
		if (d.etapa > COMPRAR && d.etapa <= FUNDO && relogio % 100 == 0 && todos.stream().noneMatch(j -> Coisas.tem(j, Coisas.DETECTOR_AGUA.get())))
			Coisas.dar(todos.get(0), Coisas.DETECTOR_AGUA.toStack());
		if (fundo > 0 && --fundo == 0) {
			ServerPlayer j = todos.stream().filter(net.minecraft.world.entity.Entity::isInWater).findFirst().orElse(null);
			if (j == null)
				fundo = d.etapa > SUBIR ? 0 : 20;
			else {
				Gigante.aparecer(j, oque);
			}
		}
		olho(m, d, todos);
		if (d.etapa == SUBIR && relogio > 100 && todos.stream().anyMatch(j -> !j.isInWater() && j.onGround() && j.getY() >= Mata.CHAO))
			passo(s, NUMERO_2);
		if (d.etapa < SUBIR)
			return;
		// o final de quem devolve: serve o poco da lagoa e o da vila, que e o mesmo buraco por baixo
		for (var onde : List.of(new net.minecraft.world.phys.AABB(Mata.LAGOA_X, 40, Mata.LAGOA_Z, Mata.LAGOA_X, Mata.CHAO + 1, Mata.LAGOA_Z).inflate(9, 0, 9), new net.minecraft.world.phys.AABB(Lugar.POCO).inflate(0.3, 0, 0.3).expandTowards(0, -6, 0)))
			for (ItemEntity i : m.getEntitiesOfClass(ItemEntity.class, onde, q -> q.getItem().is(Coisas.MEDALHAO.get())))
				if (d.etapa == ESCOLHA && i.isInWater()) {
					m.sendParticles(ParticleTypes.BUBBLE_POP, i.getX(), i.getY() + 0.6, i.getZ(), 60, 0.4, 0.3, 0.4, 0.02);
					m.sendParticles(ParticleTypes.SPLASH, i.getX(), i.getY() + 0.8, i.getZ(), 90, 0.4, 0.2, 0.4, 0.2);
					m.playSound(null, i.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 1.5F, 0.6F);
					m.playSound(null, i.blockPosition(), SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 3, 0.5F);
					i.discard();
					passo(s, JOGOU);
					Lugar.velas(m, false);
					return;
				}
		sumido = todos.stream().anyMatch(j -> Coisas.tem(j, Coisas.MEDALHAO.get())) ? 0 : sumido + 1;
		if (sumido > 120) {                                                             // largou em outro lugar: ele volta sozinho para o bolso
			sumido = 0;
			m.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class), q -> q.getItem().is(Coisas.MEDALHAO.get())).forEach(net.minecraft.world.entity.Entity::discard);
			Coisas.dar(todos.get(0), Coisas.MEDALHAO.toStack());
			if (conversa == null)
				pensar(s, "voltou");
		}
	}

	/** tiques ate o olho abrir, depois que as metades se juntam */
	private static int olho;

	/** o olho mora no poco desde o comeco, fechado; abre quando o medalhao fica inteiro, e a pessoa se vira para ele */
	/** o fundo se abre: a pedra racha, cai do meio para a beirada, e o olho sobe la de baixo */
	static final int FILME = 44, RACHA = FILME + 32, CAIU = RACHA + 62, SOBE = CAIU - 22, DESABOU = FILME + 178;

	static boolean escondido() {
		return desaba > 0 && desaba < SOBE;
	}

	static void desabar(ServerLevel m, List<ServerPlayer> todos) {
		if (desaba == 0)
			return;
		int t = desaba++;
		todos.stream().filter(net.minecraft.world.entity.Entity::isInWater).forEach(j -> j.setAirSupply(j.getMaxAirSupply()));     // ninguem se afoga vendo o filme
		var meio = new net.minecraft.world.phys.Vec3(Mata.LAGOA_X + 0.5, Gigante.BORDA, Mata.LAGOA_Z + 0.5);
		if (t == FILME)
			for (ServerPlayer j : todos)
				if (j.level() == m && j.position().distanceTo(meio) < 45)
					Rede.avisar(j, "cena:desaba:0");
		var po = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState());
		if (t > FILME + 6 && t < CAIU && t % 3 == 0) {
			double a = m.random.nextDouble() * Math.PI * 2, r = 6.2 * m.random.nextDouble();
			m.sendParticles(po, meio.x + r * Math.cos(a), meio.y + 0.2, meio.z + r * Math.sin(a), 14, 0.7, 0.1, 0.7, 0.1);
			m.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, meio.x + r * Math.cos(a), meio.y + 0.3, meio.z + r * Math.sin(a), 8, 0.3, 0.1, 0.3, 0.1);
		}
		if (t == FILME + 8 || t == FILME + 19 || t == FILME + 27)
			m.playSound(null, net.minecraft.core.BlockPos.containing(meio), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3, 0.5F);
		if (t == RACHA || t == RACHA + 20 || t == RACHA + 42)
			m.playSound(null, net.minecraft.core.BlockPos.containing(meio), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3, 0.5F);
		if (t >= RACHA && t <= CAIU)
			for (var p : Lugar.tampa()) {
				double d = Math.hypot(p.getX() - Mata.LAGOA_X, p.getZ() - Mata.LAGOA_Z), quando = RACHA + d * 7.2 + Math.floorMod(p.getX() * 7 + p.getZ() * 13, 11);
				var e = m.getBlockState(p);
				if ((t >= quando || t == CAIU) && !e.is(net.minecraft.world.level.block.Blocks.WATER)) {
					m.setBlock(p, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 18);
					if (p.getY() == (int) Gigante.BORDA - 3 || e.is(net.minecraft.world.level.block.Blocks.CHAIN))
						continue;
					var c = net.minecraft.world.entity.item.FallingBlockEntity.fall(m, p, e);         // cai de verdade, e some la no fundo
					m.setBlock(p, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 18);
					c.disableDrop();
					c.setDeltaMovement((m.random.nextDouble() - 0.5) * 0.08, -0.05, (m.random.nextDouble() - 0.5) * 0.08);
				}
			}
		if (t == SOBE + 24)
			for (ServerPlayer j : todos)
				j.playNotifySound(SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1, 0.5F);
		if (t == SOBE + 62)
			for (ServerPlayer j : todos)
				j.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.8F, 0.5F);
		if (t >= DESABOU) {
			desaba = 0;
			pensar(m.getServer(), "buraco");
		}
	}

	private static void olho(ServerLevel m, Dados d, List<ServerPlayer> todos) {
		desabar(m, todos);
		if (olho > 0 && --olho == 0)
			todos.stream().filter(j -> j.isInWater()).forEach(j -> {
				j.playNotifySound(SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1, 0.5F);
				j.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.8F, 0.5F);
				Rede.avisar(j, "olhe:" + (Mata.LAGOA_X + 0.5) + ":" + (Gigante.BORDA - 2.5) + ":" + (Mata.LAGOA_Z + 0.5));
			});
		if (relogio % 10 != 0)
			return;
		ServerPlayer perto = todos.stream().filter(j -> j.level() == m && Math.hypot(j.getX() - Mata.LAGOA_X, j.getZ() - Mata.LAGOA_Z) < 45).findFirst().orElse(null);
		if (perto != null && desaba == 0 && d.etapa < SUBIR != Lugar.tampado(m))                 // mundos antigos, ou quem saiu no meio do desabamento
			Lugar.tampar(m, d.etapa < SUBIR);
		if (perto != null && Gigante.qual(m, Gigante.OLHO) == null)
			Gigante.aparecer(perto, Gigante.OLHO);
	}

	/** antes de a pessoa enxergar a cabana, a luz ja se apagou e o espantalho esta na frente dela */
	private static void caminho(ServerLevel m, ServerPlayer j) {
		if (relogio < 5 || j.getZ() < -62 && relogio > 5 || m.getBlockState(Lugar.VARANDA.above(2)).is(net.minecraft.world.level.block.Blocks.CARVED_PUMPKIN))
			return;
		Lugar.luzes(m, false);
		Lugar.espantalho(m, Lugar.VARANDA, Direction.SOUTH, true);
	}

	/** o homem escuro aparece de tempos em tempos, cada vez mais */
	private static void vigiar(Dados d, ServerPlayer j) {
		if (pega > 0 || entrada > 0 || caca > 0 || d.etapa < MOEDAS || d.etapa == ACORDOU || d.etapa == ACORDOU_2 || d.etapa == ACORDOU_3 || d.etapa >= ENTREGOU || j.isInWater() || conversa != null || --vigia > 0 || j.isSpectator())
			return;
		boolean noite = d.moedas() > 2;
		boolean frente = d.etapa == VOLTAR || j.getRandom().nextInt(3) > 0;
		var o = d.etapa <= VOLTAR ? null : Observador.espreitar(j, frente);                     // ate o fim do campo, so de tras das arvores
		if (o == null)
			o = Observador.aparecer(j, noite ? 20 : 24, noite ? 36 : 38, frente);
		vigia = o == null ? 40 : d.etapa == VOLTAR ? 260 + j.getRandom().nextInt(200) : 900 + j.getRandom().nextInt(900) - 100 * d.moedas();
	}

	private static boolean noite(int e) {
		return e == FIM || e == NOITE_2 || e == NOITE_3;
	}

	/** a hora do dia de cada passo */
	private static int hora(int e, int moedas) {
		return switch (e) {
			case ESTRADA, ATENDER, EQUIPAR -> HORAS[0];
			case MOEDAS, CELULAR, ESTRANHO -> HORAS[moedas];
			case ACORDOU, CASA, ACORDOU_2, ACORDOU_3, COMPRAR -> MANHA;
			case CHAVE, LIVRO -> TARDE;
			case VILA, CILINDRO -> 8500;
			case IGREJA, FUNDO -> 11500;
			case METADE -> 13800;
			case CELULAR_3 -> 14500;
			case LAGOA -> 6000;
			case ENTREGOU -> pega > 0 && pega < ACORDA ? HORAS[6] : MANHA;
			case PEGO -> MANHA;
			case FUGA -> Fuga.filme > Fuga.PARTIDA ? MANHA_FIM : HORAS[6];
			case FUGIU -> MANHA_FIM;                                                  // amanhece
			default -> HORAS[6];
		};
	}

	static void tempo(ServerLevel m, Dados d) {
		if (d.etapa == FIM)
			return;
		int quer = hora(d.etapa, d.moedas());
		long agora = m.getDayTime();
		if (agora != quer)
			m.setDayTime(agora + Mth.clamp(quer - agora, -300, noite(d.etapa) ? 16 : 6));
		boolean chove = d.etapa >= CELULAR && d.etapa < FIM || d.etapa >= SUBIR && d.etapa < FUGIU && Fuga.filme < Fuga.PARTIDA - 130 && (d.etapa != ENTREGOU || pega > 0 && pega < ACORDA);
		if (m.getLevelData().isRaining() != chove)
			m.setWeatherParameters(0, chove ? 1000000 : 0, chove, false);
	}

	static boolean estranhoNaAgua(ServerLevel m, Dados d, int qual, double x, double z) {
		return qual == METADE_2 && distancia(m, qual, x, z) < 3;
	}

	private static void estado(ServerLevel m, Dados d, ServerPlayer j) {
		boolean agua = j.isHolding(Coisas.DETECTOR_AGUA.get()), usa = j.level() == m && (d.etapa >= COMPRAR ? agua : j.isHolding(Coisas.DETECTOR.get()));
		int sinal = usa ? sinal(m, d, j.getX(), j.getZ()) : 0;
		int qual = sinal > 0 ? perto(m, d, j.getX(), j.getZ()) : -1;
		boolean estranho = qual == FOTO;
		BlockPos metal = qual < 0 ? new BlockPos(0, -1, 0) : alvo(m, qual);
		if (usa && !agua && engano > 0) {
			sinal = Mth.clamp((200 - engano) * 100 / 170, 5, 100);
			estranho = true;
			metal = new BlockPos(0, -1, 0);                                         // nao ha nada: o detector nao sabe para onde apontar
		}
		if (estranhoNaAgua(m, d, qual, j.getX(), j.getZ())) {                           // em cima da outra metade, e so ali: apita depressa e nao aponta para nada
			sinal = 96;
			estranho = true;
			metal = new BlockPos(0, -1, 0);
		}
		if (j.isHolding(Coisas.DETECTOR_SINAIS.get()) && j.level() == m) {              // este nao acha metal: acha quem esta espiando
			sinal = 0;
			for (var o : m.getEntities(Coisas.OBSERVADOR.get(), q -> q.distanceTo(j) < 60)) {
				sinal = (int) Mth.clamp(105 - 1.6 * o.distanceTo(j), 6, 100);
				estranho = true;
				metal = o.blockPosition();
			}
		}
		Rede.mandar(j, new Rede.Estado(d.etapa, d.moedas(), d.creditos, rumo(d), sinal, metal, estranho, tocando(d.etapa) ? ligacao(d.etapa).quem : "", d.lidas, d.compras, d.pedido == 0 ? 0 : d.falta > 0 ? 1 : 2, d.fotos, d.emCasa));
	}

	private static final BlockPos VAGA = BlockPos.containing(Carro.PARA + 3.5, Mata.CHAO + 1, Carro.VAGA + 1);

	/** o lugar que o mapa do celular mostra; y negativo = nenhum */
	private static BlockPos rumo(Dados d) {
		return switch (d.etapa) {
			case ESTRADA -> semDetector(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()) ? VAGA : Lugar.PORTA;
			case EQUIPAR -> Lugar.EQUIPAMENTO;
			case MOEDAS, ESTRANHO -> Lugar.CAMPO;
			case VOLTAR -> Lugar.PORTA;
			case ENTREGAR -> Lugar.ENTREGA;
			case FIM, NOITE_2, NOITE_3 -> Lugar.CAMA;
			case CASA, CHAVE -> Lugar.CASA;
			case VILA, IGREJA, LIVRO, METADE -> Lugar.VILA;
			case LAGOA, CILINDRO, FUNDO, SUBIR -> Lugar.LAGOA;
			case FUGA -> VAGA;
			default -> new BlockPos(0, -1, 0);
		};
	}

	/** quem chega ja traz o celular na mao */
	@SubscribeEvent
	public static void chegou(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
		APAGADAS.remove(event.getEntity().getUUID());
		if (event.getEntity() instanceof ServerPlayer j && Lugar.aqui(j.level()) && !Coisas.tem(j, Coisas.CELULAR.get()))
			Coisas.dar(j, Coisas.CELULAR.toStack());
		if (event.getEntity() instanceof ServerPlayer j && Lugar.aqui(j.level()) && dados(j.server).etapa == ESTRADA && !dados(j.server).veio)
			naEstrada(j);
	}

	/** onde a viagem comeca, na estrada, bem longe da porteira */
	private static final double LONGE = 902;

	private static void naEstrada(ServerPlayer j) {
		j.teleportTo(j.server.overworld(), LONGE, Mata.CHAO + 1, Carro.FAIXA, 90, 0);
	}

	@SubscribeEvent
	public static void dormir(CanPlayerSleepEvent event) {
		if (event.getEntity() instanceof ServerPlayer j && Lugar.aqui(j.level()) && !noite(dados(j.server).etapa))
			event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
	}

	@SubscribeEvent
	public static void acordou(PlayerWakeUpEvent event) {
		if (event.getEntity() instanceof ServerPlayer j && Lugar.aqui(j.level()) && !event.updateLevel()) {                       // updateLevel = so levantou da cama, nao dormiu
			ServerLevel m = j.serverLevel();
			int e = dados(j.server).etapa;
			if (!noite(e))
				return;
			m.setDayTime(MANHA);
			m.setWeatherParameters(1000000, 0, false, false);
			if (e == FIM) {
				Lugar.espantalho(m, Lugar.VARANDA, Direction.SOUTH, false);                 // de manha ele nao esta mais la
				passo(j.server, ACORDOU);
			} else
				passo(j.server, e == NOITE_2 ? ACORDOU_2 : ACORDOU_3);
		}
	}

	/** para testar: poe a historia num passo, com tudo o que ja teria acontecido */
	static void ir(MinecraftServer s, int e) {
		ServerLevel m = s.overworld();
		Dados d = dados(s);
		zerar();
		pega = olho = 0;
		m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		d.achados = e > MOEDAS ? 31 | 1 << PREGO | (e > ESTRANHO ? 1 << FOTO : 0) | (e > CHAVE ? 1 << LATA | 1 << FERRADURA | 1 << ENTERRADA : 0) | (e > METADE ? 7 << FIVELA : 0) | (e > FUNDO ? 7 << ANZOL : 0) : 0;
		d.veio = d.fechou = e > ESTRADA;
		if (e < 1) {
			d.lidas = 0;                                                             // o que ja foi lido continua lido
			d.fotos = 0;
			s.getPlayerList().getPlayers().forEach(j -> Coisas.FOTOS.forEach(f -> tirar(j, f.get())));
		}
		Lugar.retratos(m, d.fotos);
		d.creditos = (e >= FIM ? PAGA : 0) + (e >= NOITE_2 ? PAGA : 0) + (e >= NOITE_3 ? PAGA : 0) + (e >= SUBIR ? PAGA : 0) - (e >= LAGOA ? PRECOS[1] : 0) + (e == ENTREGOU ? FORTUNA : 0);
		d.pedido = d.falta = 0;
		d.compras = e >= LAGOA ? 2 : 0;
		m.getEntities(Coisas.GIGANTE.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		Lugar.velas(m, e > LIVRO && e < JOGOU);
		if (e <= LIVRO)
			Lugar.fecharIgreja(m);
		Lugar.pacote(m, false);
		passo(s, e);
		m.getEntities(Coisas.CARRO.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		Lugar.porteira(m, e == FUGA || e == FUGIU);
		m.setDayTime(hora(e, e > MOEDAS ? 5 : 0));
		Lugar.luzes(m, e < NUMERO || e >= ENTREGAR);
		Lugar.espantalho(m, Lugar.ESPANTALHO, Direction.SOUTH, e <= MOEDAS);
		Lugar.espantalho(m, Lugar.VARANDA, Direction.SOUTH, e > VOLTAR && e <= FIM);
		Lugar.portaDaCasa(m, e < NOITE_2);
		for (ServerPlayer j : s.getPlayerList().getPlayers()) {
			Rede.avisar(j, "cala");
			if (!Coisas.tem(j, Coisas.CELULAR.get()))
				Coisas.dar(j, Coisas.CELULAR.toStack());
			if (e > EQUIPAR)
				Coisas.equipar(j);
			if (e > MOEDAS && e < FIM && !Coisas.tem(j, Coisas.MOEDA.get()))
				Coisas.dar(j, new ItemStack(Coisas.MOEDA.get(), 5));
			if (e > ESTRANHO && !Coisas.tem(j, Coisas.FOTO.get()))
				Coisas.dar(j, Coisas.FOTO.toStack());
			ter(j, Coisas.CHAVE, e > CHAVE);
			ter(j, Coisas.METADE, e > METADE && e <= FUNDO);
			ter(j, Coisas.DETECTOR_AGUA, e > COMPRAR);
			ter(j, Coisas.DETECTOR, e > ESTRADA);
			ter(j, Coisas.MEDALHAO, e > FUNDO && e <= ESCOLHA);
			ter(j, Coisas.CILINDRO, e > CILINDRO);
			ter(j, Coisas.OCULOS, e > CILINDRO);
		}
	}

	private static void ter(ServerPlayer j, net.neoforged.neoforge.registries.DeferredItem<?> o, boolean tem) {
		if (!tem)
			tirar(j, o.get());
		else if (!Coisas.tem(j, o.get()))
			Coisas.dar(j, o.toStack());
	}

	private static void evento(ServerPlayer j, String o) {
		ServerLevel m = j.serverLevel();
		switch (o) {
			case "observador" -> {
				m.getEntities(Coisas.OBSERVADOR.get(), q -> true).forEach(net.minecraft.world.entity.Entity::discard);
				Observador.aparecer(j, 9.5, 38, true);
			}
			case "espia", "parado" -> {                                                     // na quina de uma construcao, ou de pe em campo aberto
				m.getEntities(Coisas.OBSERVADOR.get(), q -> true).forEach(net.minecraft.world.entity.Entity::discard);
				if ((o.equals("espia") ? Observador.canto(j, 9.5, 30, true) : Observador.parado(j)) == null)
					j.sendSystemMessage(Component.literal("nenhum lugar bom daqui"));
			}
			case "chegada" -> {
				ir(j.server, VILA);
				j.teleportTo(m, 100.5, Mata.altura(100, -64) + 1, -63.5, -90, 0);
			}
			case "desaba" -> {
				ir(j.server, SUBIR);
				Lugar.tampar(m, true);
				j.teleportTo(m, Mata.LAGOA_X + 7.5, Mata.altura(-45, 112) + 1, Mata.LAGOA_Z + 8.5, 138, 20);
				pensar(j.server, "juntas");
				desaba = 1;
			}
			case "batidas" -> batidas = 5;
			case "engano" -> engano = 200;
			case "janela" -> {
				ir(j.server, LIVRO);
				passo(j.server, METADE);
				Lugar.velas(m, true);
				entrada = 1;
			}
			case "pega" -> {
				passo(j.server, ENTREGOU);
				pega = ESCURO - 2;
			}
			case "alcanca" -> {                                                           // ele alcanca a pessoa na fuga
				passo(j.server, FUGA);
				pega = VEM - 1;
			}
			case "mostra" -> {
				passo(j.server, JOGOU);
				if (Fuga.qual(j) == 1 && j.distanceToSqr(Lugar.POCO.getCenter()) > 900 || j.getX() < 40 && j.distanceToSqr(Lugar.LAGOA.getCenter()) > 3600)      // longe dos dois pocos: vai para o da vila
					j.teleportTo(m, Lugar.POCO.getX() + 2.5, Mata.CHAO + 1, Lugar.POCO.getZ() + 2.5, 90, 0);
				relogio = Fuga.leu() - 2;
			}
			case "carro" -> {
				m.getEntities(Coisas.CARRO.get(), q -> true).forEach(net.minecraft.world.entity.Entity::discard);
				j.teleportTo(m, Fuga.CHEGOU.x, Fuga.CHEGOU.y, Fuga.CHEGOU.z, 60, 0);
			}
			case "partida" -> {
				ir(j.server, FUGA);
				j.teleportTo(m, Lugar.PORTEIRA.getX() + 0.5, Mata.CHAO + 1, Lugar.PORTEIRA.getZ() + 2, 0, 0);
			}
			case "mae" -> {                                                               // so a casa da mae
				ir(j.server, FUGA);
				CasaMae.chamar(m);
				Fuga.filme = Fuga.PARTIDA - 40;
			}
			case "vinda" -> ir(j.server, ESTRADA);
			case "sino" -> badaladas = 7 * Sino.BATE;
			case "vulto" -> Gigante.posar(j, Gigante.VULTO);
			case "mao" -> Gigante.posar(j, Gigante.MAO);
			case "olho" -> Gigante.posar(j, Gigante.OLHO);
			case "luz" -> Lugar.luzes(m, !m.getBlockState(Lugar.LAMPIOES[0]).getValue(Coisas.Aparelho.LIGADO));
			default -> j.sendSystemMessage(Component.literal("observador | espia | parado | chegada | desaba | batidas | engano | luz | janela | sino | pega | vulto | mao | olho | mostra | carro | partida | alcanca | mae | vinda"));
		}
	}

	@SubscribeEvent
	public static void comandos(RegisterCommandsEvent event) {
		event.getDispatcher().register(Commands.literal("sinal").requires(c -> c.hasPermission(2)).then(Commands.literal("etapa").then(Commands.argument("n", IntegerArgumentType.integer(ESTRADA, PEGO)).executes(c -> {
			ir(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "n"));
			return 1;
		}))).then(Commands.literal("evento").then(Commands.argument("qual", StringArgumentType.word()).suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("observador", "espia", "parado", "chegada", "desaba", "batidas", "engano", "luz", "janela", "sino", "pega", "vulto", "mao", "olho", "mostra", "carro", "partida", "alcanca", "mae", "vinda"), b)).executes(c -> {
			evento(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "qual"));
			return 1;
		}))));
	}

}

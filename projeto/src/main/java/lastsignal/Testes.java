package lastsignal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Testes que rodam sem abrir o jogo: .\gradle.ps1 runTestes */
@GameTestHolder(LastSignal.ID)
@PrefixGameTestTemplate(false)
public class Testes {
	@GameTest(template = "vazio")
	public static void mundo(GameTestHelper t) {
		var r = t.getLevel().registryAccess();
		var preset = r.registryOrThrow(Registries.WORLD_PRESET).get(LastSignal.id("mata"));
		t.assertTrue(preset != null, "falta o tipo de mundo");
		var chao = preset.createWorldDimensions().get(LevelStem.OVERWORLD).orElseThrow();
		t.assertTrue(chao.type().is(LastSignal.id("mata")) && chao.generator() instanceof Mata, "o mundo nao e a mata");
		t.succeed();
	}

	/** mata fechada, trilha livre e caminhavel, clareiras planas */
	@GameTest(template = "vazio")
	public static void mata(GameTestHelper t) {
		int n = Mata.pinheiros(100, 20, 199, 119).size();
		t.assertTrue(n > 280, "mata rala: " + n);
		for (int[][] trilha : new int[][][] { Mata.TRILHA, Mata.TRILHA_CASA, Mata.TRILHA_VILA, Mata.TRILHA_LAGOA, Mata.TRILHA_SAIDA, Mata.TRILHA_FUGA })
			for (int i = 1; i < trilha.length; i++)
				for (int k = 0; k < 60; k++) {
					double u = k / 60.0, v = (k + 1) / 60.0;
					int[] a = trilha[i - 1], b = trilha[i];
					int x = (int) Math.round(a[0] + (b[0] - a[0]) * u), z = (int) Math.round(a[1] + (b[1] - a[1]) * u), x2 = (int) Math.round(a[0] + (b[0] - a[0]) * v), z2 = (int) Math.round(a[1] + (b[1] - a[1]) * v);
					t.assertTrue(Math.abs(Mata.altura(x, z) - Mata.altura(x2, z2)) <= 1, "degrau alto na trilha em " + x + " " + z);
					t.assertTrue(Mata.pinheiros(x - 1, z - 1, x + 1, z + 1).isEmpty(), "pinheiro na trilha em " + x + " " + z);
				}
		for (int x = -150; x < 230; x += 7)
			for (int z = -5; z <= 5; z++)
				t.assertTrue(Mata.altura(x, Mata.RUA + z) == Mata.CHAO, "estrada torta em " + x);
		for (int k = 0; k < 2; k++) {
			var c = Fuga.cenario(k);
			t.assertTrue(c.meio().distanceTo(c.pessoa()) > 10 && Math.hypot(c.arvore().getX() - c.meio().x, c.arvore().getZ() - c.meio().z) < 6, "cenario ruim " + c);
		}
		for (int i = 0; i < 16; i++) {
			BlockPos p = Missao.alvo(t.getLevel(), i);
			t.assertTrue(Mata.clareira(p.getX(), p.getZ()) < 0.92 && (i > 12 ? p.getY() < Mata.CHAO - 6 : p.getY() == Mata.CHAO), "alvo fora do lugar: " + i + " " + p);
		}
		t.succeed();
	}

	/** do primeiro telefonema ate a entrega, com uma pessoa de mentira na cabana de verdade */
	@GameTest(template = "vazio", timeoutTicks = 400)
	public static void historia(GameTestHelper t) {
		var m = t.getLevel();
		var s = m.getServer();
		var d = Missao.dados(s);
		Missao.zerar();
		d.achados = d.creditos = d.compras = d.pedido = d.falta = 0;
		d.lidas = 0;                                              // o mundo dos testes fica guardado entre uma vez e outra
		if (m.getFluidState(new BlockPos(-52, Mata.AGUA, 104)).isEmpty()) {              // o mundo dos testes e antigo, como o de quem ja jogava: refaz a vila e a lagoa
			long comeco = System.currentTimeMillis();
			Mata.refazer(m, true);
			System.out.println("SAIDA refez em " + (System.currentTimeMillis() - comeco) + " ms");
		}
		if (!m.getBlockState(new BlockPos(58, Mata.CHAO, Mata.RUA + 5)).is(Blocks.LIGHT_GRAY_CONCRETE) && !m.getBlockState(new BlockPos(58, Mata.CHAO, Mata.RUA + 3)).is(Blocks.GRAY_CONCRETE)) {
			long comeco = System.currentTimeMillis();
			Mata.refazer(m, false);
			System.out.println("SAIDA fez a estrada em " + (System.currentTimeMillis() - comeco) + " ms");
		}
		if (!java.util.List.of(Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT).contains(m.getBlockState(new BlockPos(50, Mata.CHAO, 136)).getBlock())) {
			long comeco = System.currentTimeMillis();
			Mata.refazer(m, false);
			System.out.println("SAIDA fez o estacionamento em " + (System.currentTimeMillis() - comeco) + " ms");
		}
		t.assertTrue(Lugar.montar(m), "a cabana nao foi montada");
		Lugar.folhas(m, true);
		for (int x = 49; x < 64; x++)                                                 // por onde o carro anda, da vaga ate o asfalto, nao tem nada
			for (int z = x < 57 ? 131 : 127; z < (x < 57 ? 136 : 149); z++)
				for (int y = 1; y < 4; y++)
					if (x < 57 || x > 57)
						t.assertTrue(m.getBlockState(new BlockPos(x, Mata.CHAO + y, z)).getCollisionShape(m, new BlockPos(x, Mata.CHAO + y, z)).isEmpty() && m.getBlockState(new BlockPos(x, Mata.CHAO, z)).isCollisionShapeFullBlock(m, new BlockPos(x, Mata.CHAO, z)), "tem coisa no caminho do carro em " + x + " " + z + " " + m.getBlockState(new BlockPos(x, Mata.CHAO + y, z)));
		Lugar.folhas(m, false);
		t.assertTrue(m.getBlockState(Lugar.EQUIPAMENTO).is(Coisas.EQUIPAMENTO.get()) && m.getBlockState(Lugar.ENTREGA).is(Coisas.ENTREGA.get()), "falta um aparelho");
		for (BlockPos p : Lugar.LAMPIOES)
			t.assertTrue(m.getBlockState(p).is(Coisas.LAMPADA.get()), "falta lampada em " + p);
		for (int x = 41; x < 80; x++)                                                 // a cerca do terreno nao tem buraco, fora a porteira fechada
			t.assertTrue(!m.getBlockState(new BlockPos(x, Mata.CHAO + 1, 140)).getCollisionShape(m, new BlockPos(x, Mata.CHAO + 1, 140)).isEmpty(), "buraco na cerca em " + x);
		t.assertTrue(m.getBlockState(Lugar.PORTA).is(Coisas.PORTA_CABANA.get()), "falta a porta");
		t.assertTrue(m.getBlockState(Lugar.CAMA).isAir() && m.getBlockState(Lugar.CAMA.above()).isAir() && !m.getBlockState(Lugar.CAMA.below()).isAir(), "o lugar de nascer nao serve");
		t.assertTrue(m.getBlockState(Lugar.ESPANTALHO.above(2)).is(Blocks.CARVED_PUMPKIN), "falta o espantalho");
		var j = t.makeMockServerPlayerInLevel();
		j.setGameMode(GameType.SURVIVAL);
		j.moveTo(0.5, Mata.CHAO + 2, 0.5);
		d.etapa = Missao.ESTRADA;                                                     // o comeco: o detector esta no carro, e sem ele ninguem vai embora dali
		d.veio = true;
		d.fechou = false;
		j.moveTo(60.5, Mata.CHAO + 1, 116);
		Missao.estrada(s, m, d, java.util.List.of(j));
		t.assertTrue(Missao.semDetector(s) && Math.hypot(j.getX() - Carro.PARA, j.getZ() - Carro.VAGA) < 14, "foi embora sem o detector: " + j.position());
		Carro meu = Carro.estacionar(m);
		t.assertTrue(meu.getBoundingBox().getXsize() > 4, "nao da para clicar no carro todo");
		Missao.noCarro(j, meu);
		t.assertTrue(Coisas.tem(j, Coisas.DETECTOR.get()) && !Coisas.tem(j, Coisas.PA.get()), "o carro nao deu so o detector");
		j.moveTo(60.5, Mata.CHAO + 1, 110);
		Missao.estrada(s, m, d, java.util.List.of(j));
		t.assertTrue(j.getZ() < 111 && d.etapa == Missao.ESTRADA, "com o detector na mao ele ainda nao pode ir");
		j.moveTo(0.5, Mata.CHAO + 2, 0.5);
		Missao.estrada(s, m, d, java.util.List.of(j));
		t.assertTrue(d.etapa == Missao.ATENDER, "entrou na cabana e a historia nao andou");
		meu.discard();
		d.fotos = 0;                                                                   // as fotos dos moradores: estao no lugar, apoiadas, com espaco na frente, e cada uma so se pega uma vez
		Lugar.retratos(m, 0);
		for (int i = 0; i < Lugar.RETRATOS.length; i++) {
			BlockPos f = Lugar.RETRATOS[i];
			t.assertTrue(Coisas.retrato(m.getBlockState(f).getBlock()) == i, "falta a foto " + Coisas.RETRATOS.get(i) + ": " + m.getBlockState(f));
			BlockPos ante = f.relative(m.getBlockState(f).getValue(Coisas.Aparelho.LADO));
			t.assertTrue(!m.getBlockState(f.below()).isAir() && m.getBlockState(ante).getCollisionShape(m, ante).isEmpty(), "foto sem apoio ou tapada: " + Coisas.RETRATOS.get(i) + " " + m.getBlockState(f.below()) + " " + m.getBlockState(ante));
			Missao.mexeu(j, m.getBlockState(f).getBlock(), f);
			t.assertTrue(Coisas.tem(j, Coisas.FOTOS.get(i).get()) && m.getBlockState(f).isAir(), "nao pegou a foto " + i);
		}
		Lugar.retratos(m, d.fotos);
		t.assertTrue(d.fotos == 31 && m.getBlockState(Lugar.RETRATOS[0]).isAir(), "a foto pega voltou");
		Coisas.FOTOS.forEach(f -> j.getInventory().clearOrCountMatchingItems(i -> i.is(f.get()), -1, j.inventoryMenu.getCraftSlots()));
		d.fotos = 0;
		Lugar.retratos(m, 0);
		Missao.passo(s, Missao.ATENDER);
		Missao.mexeu(j, Coisas.EQUIPAMENTO.get(), Lugar.EQUIPAMENTO);
		t.assertTrue(!Coisas.tem(j, Coisas.PA.get()), "deu o equipamento antes da hora");
		Coisas.dar(j, Coisas.CELULAR.toStack());
		Missao.pediu(j, "atender");
		Missao.pediu(j, "desligar");
		t.assertTrue(d.etapa == Missao.ATENDER, "atendeu antes de o celular tocar");
		Missao.esperar(400);
		t.assertTrue(!Missao.tocando(d.etapa), "ligou antes de a pessoa abrir a mensagem");
		Missao.pediu(j, "leu:1");
		d.lidas = 0;
		Missao.esperar(190);
		t.assertTrue(!Missao.tocando(d.etapa), "ligou logo depois da mensagem");
		Missao.esperar(20);
		t.assertTrue(Missao.tocando(d.etapa), "nao ligou 10 segundos depois da mensagem");
		Missao.pediu(j, "recusar");
		t.assertTrue(!Missao.tocando(d.etapa), "recusou e continuou tocando");
		Missao.esperar(200);
		Missao.pediu(j, "atender");
		Missao.pediu(j, "leu:5");
		Missao.pediu(j, "leu:abc");
		t.assertTrue(d.lidas == 5, "nao guardou o que foi lido");
		Missao.pediu(j, "desligar");
		Missao.mexeu(j, Coisas.EQUIPAMENTO.get(), Lugar.EQUIPAMENTO);
		t.assertTrue(d.etapa == Missao.MOEDAS && Coisas.tem(j, Coisas.PA.get()) && Coisas.tem(j, Coisas.CELULAR.get()) && j.isHolding(Coisas.LANTERNA.get()), "faltou equipamento");
		for (int k = 0; k < 3; k++)
			Missao.cavou(j, Missao.alvo(m, 0));
		t.assertTrue(d.moedas() == 0, "a moeda saiu antes da sucata");
		for (int i : new int[] { 5, 0, 1, 2, 3, 4 })
			cavar(t, j, i);
		t.assertTrue(d.moedas() == 5 && d.etapa == Missao.CELULAR, "as moedas nao contaram: " + d.moedas() + ", passo " + d.etapa);
		t.assertTrue(m.getBlockState(Lugar.ESPANTALHO.above(2)).isAir(), "o espantalho nao sumiu");
		cavar(t, j, 0);
		t.assertTrue(d.moedas() == 5, "a mesma moeda saiu duas vezes");
		t.assertTrue(Missao.sinal(m, d, Missao.alvo(m, 8).getX(), Missao.alvo(m, 8).getZ()) == 0, "o sinal estranho apareceu cedo");
		var caidos = m.getEntitiesOfClass(ItemEntity.class, new AABB(-40, 60, -140, 40, 100, -70));
		t.assertTrue(caidos.stream().filter(i -> i.getItem().is(Coisas.MOEDA.get())).count() == 5, "nao cairam cinco moedas");
		caidos.forEach(ItemEntity::discard);
		Missao.passo(s, Missao.ESTRANHO);
		cavar(t, j, 8);
		t.assertTrue(d.etapa == Missao.VOLTAR, "a foto nao saiu");
		Missao.passo(s, Missao.NUMERO);
		Missao.esperar(200);
		Missao.pediu(j, "atender");
		Missao.pediu(j, "desligar");
		t.assertTrue(d.etapa == Missao.CELULAR_2, "a agua nao levou ao celular");
		Missao.passo(s, Missao.ENTREGAR);
		Coisas.dar(j, new ItemStack(Coisas.MOEDA.get(), 5));
		Missao.mexeu(j, Coisas.ENTREGA.get(), Lugar.ENTREGA);
		t.assertTrue(d.etapa == Missao.FIM && d.creditos == Missao.PAGA && !Coisas.tem(j, Coisas.MOEDA.get()), "a entrega nao pagou");
		t.assertTrue(m.getBlockState(Lugar.CASA_PORTA).is(Coisas.PORTA_CASA.get()), "falta a porta da casa");      // segundo dia
		d.creditos = 120;                                                              // so da para o detector mais barato
		Missao.pediu(j, "compra:1");
		t.assertTrue(d.pedido == 0, "vendeu sem ter dinheiro");
		Missao.pediu(j, "compra:0");
		Missao.pediu(j, "compra:0");
		t.assertTrue(d.creditos == 0 && d.pedido == 1, "a compra nao saiu da conta uma vez so");
		for (int i = 0; i < 700; i++)
			Missao.entregar(m, d);
		t.assertTrue(m.getBlockState(Lugar.PACOTE).is(Coisas.PACOTE.get()), "a caixa nao chegou na varanda");
		Missao.mexeu(j, Coisas.PACOTE.get(), Lugar.PACOTE);
		t.assertTrue(Coisas.tem(j, Coisas.DETECTOR_SINAIS.get()) && m.getBlockState(Lugar.PACOTE).isAir() && d.pedido == 0, "a caixa nao deu o detector");
		Missao.zerar();
		Missao.passo(s, Missao.ACORDOU);
		Missao.esperar(200);
		Missao.pediu(j, "atender");
		Missao.pediu(j, "desligar");
		t.assertTrue(d.etapa == Missao.CASA, "a ligacao da manha nao levou a casa");
		Missao.passo(s, Missao.CHAVE);
		for (int k = 0; k < 3; k++)
			Missao.cavou(j, Missao.alvo(m, 9));
		t.assertTrue(d.etapa == Missao.CHAVE, "a chave saiu antes da sucata");
		for (int i : new int[] { 6, 7, 9 })
			cavar(t, j, i);
		t.assertTrue(d.etapa == Missao.NOITE_2 && !m.getBlockState(Lugar.CASA_PORTA).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "a chave nao saiu ou a porta nao bateu");
		d.achados &= ~(1 << 9);                                                       // de novo, com a porta fechada: agora ela se abre
		Missao.passo(s, Missao.CHAVE);
		cavar(t, j, 9);
		t.assertTrue(d.etapa == Missao.NOITE_2 && Lugar.casaAberta(m), "a porta fechada nao se abriu");
		d.creditos -= Missao.PAGA;
		Lugar.portaDaCasa(m, false);
		m.setDayTime(8000);
		for (int k = 0; k < 700; k++)                                                 // e na volta para a cabana anoitece
			Missao.tempo(m, d);
		t.assertTrue(m.getDayTime() == Missao.HORAS[6], "ainda e dia na hora de dormir: " + m.getDayTime());
		terceiroDia(t, j, d);
		quartoDia(t, j, d);
		fuga(t, d);
		Missao.zerar();
		s.getPlayerList().remove(j);
		t.succeed();
	}

	private static void atender(net.minecraft.server.level.ServerPlayer j) {
		Missao.esperar(600);
		Missao.pediu(j, "atender");
		Missao.pediu(j, "desligar");
	}

	private static void terceiroDia(GameTestHelper t, net.minecraft.server.level.ServerPlayer j, Missao.Dados d) {
		var m = t.getLevel();
		var s = m.getServer();
		t.assertTrue(m.getBlockState(Lugar.IGREJA).is(Coisas.PORTA_CASA.get()) && m.getBlockState(Lugar.LIVRO).is(Blocks.LECTERN) && m.getBlockState(Lugar.SINO).is(Coisas.SINO.get()) && m.getBlockEntity(Lugar.SINO) instanceof Sino.Corpo, "a igreja esta incompleta");
		Missao.zerar();
		Missao.passo(s, Missao.ACORDOU_2);
		atender(j);
		t.assertTrue(d.etapa == Missao.VILA && Missao.trancada(j), "a ligacao nao levou a vila, ou a igreja ja estava aberta");
		Missao.passo(s, Missao.IGREJA);
		t.assertTrue(Missao.trancada(j), "a igreja abriu sem a chave");
		Coisas.dar(j, Coisas.CHAVE.toStack());
		t.assertTrue(!Missao.trancada(j) && d.etapa == Missao.LIVRO, "a chave nao abriu a igreja");
		Missao.livro(j);
		Missao.pediu(j, "desligar");
		t.assertTrue(d.etapa == Missao.METADE && m.getBlockState(new BlockPos(163, Mata.CHAO + 2, -64)).getValue(net.minecraft.world.level.block.CandleBlock.LIT), "o livro nao acendeu as velas");
		j.moveTo(160.5, Mata.CHAO + 1, -63.5);
		var todos_ = java.util.List.of(j);
		var pane = m.getBlockState(Lugar.JANELA);
		t.assertTrue(pane.getValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH) && pane.getValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH) && !pane.getValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST), "a vidraca da igreja esta em cruz");
		for (int k = 0; k < Missao.ESTOURA + 3; k++)
			Missao.vila(s, m, d, todos_);
		t.assertTrue(m.getBlockState(Lugar.JANELA).isAir(), "a vidraca nao estourou");
		for (int k = 0; k < Missao.ENTRADA; k++)
			Missao.vila(s, m, d, todos_);
		var bicho = m.getEntities(Coisas.OBSERVADOR.get(), o -> true);
		t.assertTrue(bicho.size() == 1 && bicho.get(0).modo() == 3 && Observador.naIgreja(bicho.get(0).position()), "ele nao entrou na igreja: " + bicho);
		var ele = bicho.get(0);
		j.moveTo(118.5, Mata.CHAO + 1, -90.5);                                                  // saiu e se escondeu longe: ele sai da igreja, procura e desiste
		boolean saiu = false;
		int preso = 0;
		for (int k = 0; k < 2600 && ele.modo() == 3; k++) {
			ele.tick();
			saiu |= !Observador.naIgreja(ele.position());
			if (ele.modo() == 3 && Math.abs(ele.getX() - 164.5) > 2.6) {
				BlockPos q = ele.blockPosition();
				for (int y = 1; y < 5; y++)
					if (m.getBlockState(q.above(y)).isCollisionShapeFullBlock(m, q.above(y)))
						preso++;
			}
		}
		t.assertTrue(saiu && ele.modo() == 2, "ele nao saiu da igreja, ou nao desistiu: " + ele.position() + " " + ele.modo());
		t.assertTrue(preso == 0, "ele passou por dentro de blocos: " + preso);
		m.getEntities(Coisas.OBSERVADOR.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		Missao.zerar();
		j.moveTo(160.5, Mata.CHAO + 1, -63.5);
		for (int k = 0; k < 3; k++)
			Missao.cavou(j, Missao.alvo(m, 12));
		t.assertTrue(d.etapa == Missao.METADE, "a metade saiu antes da sucata");
		for (int i : new int[] { 10, 11, 12 }) {
			BlockPos p = Missao.alvo(m, i);
			t.assertTrue(p.getX() > 146 && p.getX() < 160 && p.getZ() > -86 && p.getZ() < -73, "a busca saiu do cemiterio: " + p);
		}
		for (int i : new int[] { 10, 11, 12 })
			cavar(t, j, i);
		t.assertTrue(d.etapa == Missao.CELULAR_3, "a metade nao saiu");
		int antes = d.creditos;
		atender(j);
		t.assertTrue(d.etapa == Missao.NOITE_3 && d.creditos == antes + 1500, "a ligacao nao pagou a metade");
		Missao.chegouEmCasa(d, java.util.List.of(j));
		t.assertTrue(!d.emCasa, "mandou trancar a porta com a pessoa ainda no cemiterio");
		var onde = j.position();
		j.moveTo(0.5, Mata.CHAO + 2, 0.5);
		Missao.chegouEmCasa(d, java.util.List.of(j));
		t.assertTrue(d.emCasa, "chegou em casa e a mensagem nao veio");
		j.moveTo(onde.x, onde.y, onde.z);
	}

	/** ele acha onde espiar perto da cabana, de dentro dela, na casa e na vila; e a lanterna o poe para correr */
	private static void espreita(GameTestHelper t, net.minecraft.server.level.ServerPlayer j) {
		var m = t.getLevel();
		var antes = j.position();
		double y = Mata.CHAO + 1;
		// em volta da casa e da cabana o mundo dos testes nao tem chao: essas so se conferem no jogo
		double[][] l = { { 0.5, y, -22.5 }, { -14.5, y, 4.5 }, { -118.5, y, -50.5 }, { 125.5, y, -64.5 }, { 0.5, y + 1, 0.5 } };
		for (int i = 0; i < l.length; i++) {
			int cantos = 0, parados = 0;
			for (int k = 0; k < 24; k++) {
				j.moveTo(l[i][0], i == 4 ? l[i][1] : Mata.altura((int) Math.floor(l[i][0]), (int) Math.floor(l[i][2])) + 1, l[i][2], k * 15, 0);
				j.setYHeadRot(k * 15);
				for (int q = 0; q < 2; q++) {
					var o = q == 0 ? Observador.canto(j, 15, 34, true) : Observador.parado(j);
					if (o == null)
						continue;
					if (q == 0)
						cantos++;
					else
						parados++;
					t.assertTrue(i == 4 || j.distanceTo(o) > 13, "nasceu perto demais: " + j.distanceTo(o));
					t.assertTrue(q == 0 || o.position().subtract(j.position()).multiply(1, 0, 1).normalize().dot(j.getViewVector(1).multiply(1, 0, 1).normalize()) < 0.25, "surgiu na frente de quem joga");
					o.discard();
				}
			}
			System.out.println("SAIDA espreita " + i + " cantos " + cantos + " parados " + parados);
			t.assertTrue(i == 2 || i == 4 || cantos + parados > 5, "nao ha de onde espiar em " + i);
		}
		j.moveTo(0.5, Mata.altura(0, -23) + 1, -22.5, 180, 0);
		Observador o = null;
		for (int k = 0; o == null && k < 24; k++) {
			j.setYHeadRot(k * 15);
			o = Observador.parado(j);
		}
		var de = o.position();
		var guarda = j.getMainHandItem();
		j.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Coisas.LANTERNA.toStack());
		j.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, de.add(0, 4.6, 0));
		j.setYHeadRot(j.getYRot());
		double longe = j.distanceTo(o);
		for (int k = 0; k < 40 && !o.isRemoved(); k++)
			o.tick();
		t.assertTrue(o.modo() == 2 && j.distanceTo(o) > longe + 6, "a lanterna nao espantou: " + o.modo() + " " + longe + " " + j.distanceTo(o));
		o.discard();
		j.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, guarda);
		j.moveTo(antes.x, antes.y, antes.z);
	}

	private static void quartoDia(GameTestHelper t, net.minecraft.server.level.ServerPlayer j, Missao.Dados d) {
		var m = t.getLevel();
		var s = m.getServer();
		t.assertTrue(m.getBlockState(Lugar.CILINDRO).is(Coisas.EQUIPAMENTO.get()), "falta a caixa do pier");
		t.assertTrue(m.getFluidState(new BlockPos(-52, Mata.AGUA, 104)).isSource() && m.getFluidState(new BlockPos(-52, 45, 104)).isSource(), "a lagoa esta seca");
		t.assertTrue(d.creditos >= 250, "nao sobrou dinheiro para o detector de agua: " + d.creditos);
		Missao.zerar();
		Missao.passo(s, Missao.ACORDOU_3);
		atender(j);
		Missao.pediu(j, "compra:1");
		t.assertTrue(d.etapa == Missao.COMPRAR && d.pedido == 2, "a compra do detector de agua falhou");
		Missao.entregar(m, d);
		t.assertTrue(m.getBlockState(Lugar.PACOTE).is(Coisas.PACOTE.get()), "a caixa nao chegou na hora");
		Missao.mexeu(j, Coisas.PACOTE.get(), Lugar.PACOTE);
		t.assertTrue(Coisas.tem(j, Coisas.DETECTOR_AGUA.get()), "a caixa nao trouxe o detector de agua");
		int resta = d.creditos;
		d.compras = 0;
		d.creditos = 500;
		Missao.pediu(j, "compra:1");
		t.assertTrue(d.creditos == 500 && d.pedido == 0, "vendeu um detector que a pessoa ja tem");
		d.creditos = resta;
		for (int x = 2; x < 15; x++)
			t.assertTrue(m.getBlockState(Lugar.CANTO.offset(x, 4, 2)).isAir(), "a varanda continua baixa");
		Missao.passo(s, Missao.CILINDRO);
		Missao.mexeu(j, Coisas.EQUIPAMENTO.get(), Lugar.CILINDRO);
		var ali = Missao.alvo(m, 15);                                                  // o detector de agua so estranha em cima da outra metade
		t.assertTrue(Missao.estranhoNaAgua(m, d, 15, ali.getX() + 1, ali.getZ()) && !Missao.estranhoNaAgua(m, d, 15, ali.getX() + 8, ali.getZ()) && !Missao.estranhoNaAgua(m, d, 13, Missao.alvo(m, 13).getX(), Missao.alvo(m, 13).getZ()), "o detector de agua apita estranho no lugar errado");
		t.assertTrue(d.etapa == Missao.FUNDO && Coisas.tem(j, Coisas.CILINDRO.get()) && Coisas.tem(j, Coisas.OCULOS.get()), "a caixa do pier nao deu o cilindro e os oculos");
		var mao = j.getMainHandItem();
		for (var i : java.util.List.of(Coisas.OCULOS, Coisas.CILINDRO)) {                    // vestem com o botao direito, e vestidos continuam valendo
			var onde = i == Coisas.OCULOS ? net.minecraft.world.entity.EquipmentSlot.HEAD : net.minecraft.world.entity.EquipmentSlot.CHEST;
			t.assertTrue(i.toStack().canEquip(onde, j), "nao cabe no lugar da armadura: " + i);
			for (int k = 0; k < j.getInventory().getContainerSize(); k++)
				if (j.getInventory().getItem(k).is(i.get()))
					j.getInventory().setItem(k, net.minecraft.world.item.ItemStack.EMPTY);
			j.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, i.toStack());
			i.get().use(m, j, net.minecraft.world.InteractionHand.MAIN_HAND);
			t.assertTrue(j.getItemBySlot(onde).is(i.get()) && Coisas.tem(j, i.get()), "nao vestiu: " + i);
		}
		j.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mao);
		Coisas.dar(j, Coisas.METADE.toStack());
		for (int i : new int[] { 13, 14, 15 }) {
			t.assertTrue(m.getBlockState(Missao.alvo(m, i)).is(net.minecraft.tags.BlockTags.DIRT) || m.getBlockState(Missao.alvo(m, i)).is(Blocks.GRAVEL), "nao da para cavar em " + i);
			cavar(t, j, i);
		}
		t.assertTrue(d.etapa == Missao.SUBIR && Coisas.tem(j, Coisas.MEDALHAO.get()) && !Coisas.tem(j, Coisas.METADE.get()), "as metades nao se juntaram");
		t.assertTrue(Lugar.tampado(m), "o poco comecou aberto");
		var preso = Gigante.aparecer(j, Gigante.VULTO);                                       // com o poco fechado ele vem da lama: o que aparece esta sempre na agua, e nunca em cima da tampa de pedra
		int fora = 0;
		for (double q = 24; q < 220; q += 0.5) {
			var v = preso.onde(q);
			if (v.y > Mata.altura((int) Math.floor(v.x), (int) Math.floor(v.z)) + 1) {
				fora++;
				t.assertTrue(Mata.lagoa(v.x, v.z) < 0.85 && v.y < Mata.AGUA - 2, "o vulto saiu da agua em " + v);
			}
		}
		t.assertTrue(fora > 60, "o vulto mal aparece: " + fora);
		preso.discard();
		for (int i = 0; i < Missao.DESABOU + 2; i++)
			Missao.desabar(m, java.util.List.of(j));
		t.assertTrue(!Lugar.tampado(m) && Lugar.tampa().stream().allMatch(b -> m.getBlockState(b).is(Blocks.WATER)), "o fundo nao desabou inteiro");
		m.getEntities(net.minecraft.world.entity.EntityType.FALLING_BLOCK, o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		espreita(t, j);
		for (int k = 0; k < 3; k++) {                                                 // os tres pedacos da criatura nascem
			var g = Gigante.aparecer(j, k);
			t.assertTrue(g != null && g.tipo() == k, "nao apareceu: " + k);
			if (k == Gigante.VULTO)                                                       // ele nunca encosta na beirada: sempre dentro da agua funda ou do poco
				for (double q = 24; q < 200; q += 0.5) {
					var v = g.onde(q);
					boolean noPoco = Math.hypot(v.x + 51.5, v.z - 104.5) < 4;
					t.assertTrue(noPoco || Mata.lagoa(v.x, v.z) < 0.6 && v.y - 1.6 > Mata.altura((int) Math.floor(v.x), (int) Math.floor(v.z)), "o vulto saiu da agua funda em " + v);
				}
			g.discard();
		}
		Missao.zerar();
		Missao.passo(s, Missao.NUMERO_2);
		atender(j);
		t.assertTrue(d.etapa == Missao.ESCOLHA, "a ligacao nao levou a escolha");
		for (BlockPos p : new BlockPos[] { new BlockPos(-50, 70, 104), Lugar.POCO }) {               // o poco da lagoa e o da vila
			Missao.passo(s, Missao.ESCOLHA);
			t.assertTrue(m.getFluidState(p).isSource(), "poco sem agua em " + p);
			var i = new ItemEntity(m, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, Coisas.MEDALHAO.toStack());
			m.addFreshEntity(i);
			i.tick();
			Missao.lagoa(s, m, d, java.util.List.of(j));
			t.assertTrue(d.etapa == Missao.JOGOU && i.isRemoved(), "o medalhao no poco nao fez nada em " + p);
		}
		Missao.zerar();
		Missao.passo(s, Missao.ESCOLHA);
		int antes = d.creditos;
		Missao.mexeu(j, Coisas.ENTREGA.get(), Lugar.ENTREGA);
		t.assertTrue(d.etapa == Missao.ENTREGOU && d.creditos == antes + 100000 && 4 * Missao.PAGA - Missao.PRECOS[0] - Missao.PRECOS[1] >= Missao.CIRURGIA && 3 * Missao.PAGA < Missao.CIRURGIA && !Coisas.tem(j, Coisas.MEDALHAO.get()), "o final da entrega falhou");
		for (int k = 0; k < 640; k++)
			Missao.pegar(s, m, d, java.util.List.of(j));
		t.assertTrue(j.isAlive() && !Missao.pegando() && j.blockPosition().equals(Lugar.CAMA) && !Missao.tocando(d.etapa), "quem entregou nao acordou na cabana: " + j.position());
	}

	private static void fuga(GameTestHelper t, Missao.Dados d) {
		var m = t.getLevel();
		var s = m.getServer();
		var j = t.makeMockServerPlayerInLevel();
		j.setGameMode(GameType.SURVIVAL);
		var todos = java.util.List.of(j);
		Missao.zerar();
		j.moveTo(-50, Mata.CHAO + 1, 78);
		Missao.passo(s, Missao.JOGOU);
		Lugar.porteira(m, false);
		t.assertTrue(!m.getBlockState(Lugar.PORTEIRA).isAir(), "a porteira ja estava aberta");
		for (int k = 1; d.etapa == Missao.JOGOU && k < 2000; k++)
			Fuga.tique(s, m, d, todos, k);
		var bicho = m.getEntities(Coisas.OBSERVADOR.get(), Observador::correndo);
		t.assertTrue(d.etapa == Missao.FUGA && bicho.size() == 1, "ele nao saiu correndo atras");
		for (int x = -3; x < 4; x++)
			t.assertTrue(m.getBlockState(Lugar.PORTEIRA.offset(x, 0, 0)).isAir() && m.getBlockState(Lugar.PORTEIRA.offset(x, 1, 0)).isAir(), "a porteira nao abriu");
		int acesos = (int) Lugar.lampioesDaSaida().stream().filter(p -> m.isLoaded(p) && m.getBlockState(p.above(2)).is(Blocks.LANTERN)).count(), perto = (int) Lugar.lampioesDaSaida().stream().filter(m::isLoaded).count();
		t.assertTrue(perto > 3 && acesos * 3 > perto * 2, "a trilha da estrada esta escura: " + acesos + " de " + perto);
		double antes = bicho.get(0).distanceTo(j);
		net.minecraft.world.phys.Vec3 terra = j.position();
		j.getAbilities().flying = true;                                                         // voando no criativo: ele vem pelo chao
		for (int k = 0; k < 30; k++) {
			j.moveTo(terra.x, terra.y + 12, terra.z);
			bicho.get(0).tick();
			t.assertTrue(bicho.get(0).getY() < Observador.chao(bicho.get(0).getX(), bicho.get(0).getZ()) + 1.6, "ele voou: " + bicho.get(0).position());
		}
		j.getAbilities().flying = false;
		j.moveTo(terra.x, terra.y, terra.z);
		for (int k = 0; k < 70; k++)
			bicho.get(0).tick();
		t.assertTrue(bicho.get(0).distanceTo(j) < antes - 4, "ele nao corre: " + antes + " " + bicho.get(0).distanceTo(j));
		for (int k = 0; k < 200 && !Missao.pegando(); k++)
			bicho.get(0).tick();
		t.assertTrue(Missao.pegando(), "ele alcancou a pessoa parada e nada aconteceu");
		for (int k = 0; k < 330; k++)
			Missao.pegar(s, m, d, todos);
		t.assertTrue(d.etapa == Missao.PEGO && j.isAlive() && !Missao.pegando() && j.blockPosition().equals(Lugar.CAMA), "ser pego na fuga nao acabou a historia: " + d.etapa + " " + j.position());
		Missao.passo(s, Missao.FUGA);
		Missao.zerar();
		Missao.pega = 0;
		m.getEntities(Coisas.CARRO.get(), o -> true).forEach(net.minecraft.world.entity.Entity::discard);
		var carro = Carro.estacionar(m);
		t.assertTrue(carro.desligado() && Math.abs(carro.getX() - Carro.PARA) < 0.2 && carro.getZ() < Lugar.PORTEIRA.getZ() - 4, "o carro nao esta no estacionamento: " + carro.position());
		j.moveTo(56, Mata.CHAO + 1, 129.5);                                                 // chegou perto do carro, ainda dentro do terreno
		boolean desceu = false, sentou = false, abriu = false;
		for (int k = 3; k < Fuga.PARTIDA + Fuga.MAE + 5; k++) {
			Fuga.tique(s, m, d, todos, k);
			var q = m.getBlockState(new BlockPos(CasaMae.X + 2, CasaMae.Y, CasaMae.Z));
			desceu |= !j.isPassenger() && j.position().distanceTo(CasaMae.DESCE) < 0.1;
			sentou |= j.isPassenger() && j.position().distanceTo(CasaMae.CADEIRA) < 1.5;
			if (q.getOptionalValue(net.minecraft.world.level.block.DoorBlock.OPEN).orElse(false) && !abriu) {
				abriu = true;
				for (double t0 = 0; t0 < CasaMae.SENTA; t0 += 0.5) {                          // do carro ate a cadeira, sem atravessar nada (a porta conta a partir de quando abre)
					var p = CasaMae.entrando(t0);
					t.assertTrue(m.noCollision(j.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(p.add(0, 0.07, 0))), "a pessoa atravessa um bloco em " + p);
				}
			}
		}
		t.assertTrue(desceu && abriu && sentou && !CasaMae.PORTA.equals(CasaMae.DESCE), "a chegada na casa da mae falhou: " + desceu + abriu + sentou);
		t.assertTrue(d.etapa == Missao.FUGIU, "a fuga nao acabou");
		t.assertTrue(j.blockPosition().equals(Lugar.CAMA) && !j.isPassenger() && m.getBlockState(new BlockPos(CasaMae.X, CasaMae.Y + 1, CasaMae.Z + 5)).is(Coisas.CAFE.get()), "o final da mae nao acabou na cabana: " + j.position() + " " + j.isPassenger() + " " + m.getBlockState(new BlockPos(CasaMae.X, CasaMae.Y + 1, CasaMae.Z + 5)));
		Missao.zerar();                                                                         // no poco da vila: a cena e onde a pessoa esta
		for (double[] onde : new double[][] { { 127.5, -61.5 }, { 122.5, -64.5 }, { 125.5, -61.5 }, { 125.5, -66.5 }, { 128.5, -64.5 } }) {
			j.moveTo(onde[0], Mata.CHAO + 1, onde[1]);
			Missao.passo(s, Missao.JOGOU);
			for (int k = 1; d.etapa == Missao.JOGOU && k < 2000; k++)
				Fuga.tique(s, m, d, todos, k);
			var ele = m.getEntities(Coisas.OBSERVADOR.get(), Observador::correndo);
			for (int y = 1; y < 5; y++)
				t.assertTrue(!m.getBlockState(ele.get(0).blockPosition().above(y)).isCollisionShapeFullBlock(m, ele.get(0).blockPosition().above(y)), "ele esta dentro de um bloco no poco: " + ele.get(0).position());
			t.assertTrue(Math.hypot(j.getX() - onde[0], j.getZ() - onde[1]) < 4.9 && ele.size() == 1 && ele.get(0).distanceTo(j) < 26, "a pessoa saiu do lado do poco: de " + onde[0] + " " + onde[1] + " para " + j.position() + " " + ele);
		}
		for (int i = 1; i < Mata.TRILHA_FUGA.length; i++)                                       // o caminho ate o carro esta livre
			for (int k = 0; k <= 40; k++) {
				int[] a = Mata.TRILHA_FUGA[i - 1], b = Mata.TRILHA_FUGA[i];
				BlockPos p = BlockPos.containing(net.minecraft.util.Mth.lerp(k / 40.0, a[0], b[0]) + 0.5, 0, net.minecraft.util.Mth.lerp(k / 40.0, a[1], b[1]) + 0.5);
				p = p.atY(Mata.altura(p.getX(), p.getZ()) + 1);
				if (!m.isLoaded(p))
					m.getChunk(p);
				t.assertTrue(m.getBlockState(p).getCollisionShape(m, p).isEmpty() && m.getBlockState(p.above()).getCollisionShape(m, p.above()).isEmpty(), "caminho da fuga tapado em " + p + " " + m.getBlockState(p) + " " + m.getBlockState(p.above()));
			}
		s.getPlayerList().remove(j);
	}

	private static void cavar(GameTestHelper t, net.minecraft.server.level.ServerPlayer j, int i) {
		var m = t.getLevel();
		BlockPos p = Missao.alvo(m, i);
		var d = Missao.dados(m.getServer());
		if (!d.achou(i))
			t.assertTrue(Missao.sinal(m, d, p.getX() + 0.5, p.getZ() + 0.5) == 100, "sinal fraco em cima do alvo " + i);
		for (int k = 0; k < 3; k++)
			Missao.cavou(j, p);
	}
}

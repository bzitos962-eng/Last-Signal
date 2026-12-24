package lastsignal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Os lugares: a cabana (onde se nasce) e o campo esquecido. */
@EventBusSubscriber(modid = LastSignal.ID)
public class Lugar {
	private static final ResourceKey<DimensionType> TIPO = ResourceKey.create(Registries.DIMENSION_TYPE, LastSignal.id("mata"));
	/** canto da cabana; os outros pontos contam a partir dele (ferramentas/gerar_cabana.py) */
	static final BlockPos CANTO = new BlockPos(-8, Mata.CHAO, -8), CAMA = CANTO.offset(8, 2, 8), EQUIPAMENTO = CANTO.offset(12, 2, 5), ENTREGA = CANTO.offset(12, 2, 3), PORTA = CANTO.offset(8, 2, 4), PACOTE = CANTO.offset(6, 2, 3);
	static final BlockPos[] LAMPIOES = { CANTO.offset(5, 5, 8), CANTO.offset(11, 5, 8), CANTO.offset(10, 4, 3) };
	/** o espantalho no campo, e onde ele aparece depois: na frente da varanda, olhando para a porta */
	static final BlockPos ESPANTALHO = new BlockPos(6, Mata.CHAO + 1, -106), VARANDA = new BlockPos(0, Mata.CHAO + 1, -12);
	static final BlockPos CAMPO = new BlockPos(0, Mata.CHAO + 1, -84);
	/** a casa sozinha: canto, porta e o meio do quintal */
	static final BlockPos CASA_CANTO = new BlockPos(-125, Mata.CHAO, -71), CASA_PORTA = CASA_CANTO.offset(6, 2, 10), CASA = new BlockPos(-118, Mata.CHAO + 1, -56);
	/** a vila velha (ferramentas/gerar_vila.py): canto, a rua, a igreja, o livro no altar e o sino */
	static final BlockPos VILA_CANTO = new BlockPos(92, Mata.CHAO, -94), VILA = new BlockPos(120, Mata.CHAO + 1, -64), IGREJA = new BlockPos(145, Mata.CHAO + 1, -64), LIVRO = new BlockPos(161, Mata.CHAO + 1, -64), SINO = new BlockPos(147, Mata.CHAO + 16, -64), JANELA = new BlockPos(164, Mata.CHAO + 5, -64), POCO = new BlockPos(125, Mata.CHAO, -64);
	/** a lagoa: o comeco do pier e a caixa na ponta dele */
	static final BlockPos LAGOA = new BlockPos(-47, Mata.CHAO + 1, 77), CILINDRO = new BlockPos(-46, Mata.CHAO + 1, 92);
	/** a saida do terreno: o meio da porteira, na beira da estrada */
	static final BlockPos PORTEIRA = new BlockPos(60, Mata.CHAO + 1, 140);
	private static final int VERSAO = 10, QUIETO = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	static boolean aqui(Level m) {
		return m.dimensionTypeRegistration().is(TIPO);
	}

	@SubscribeEvent
	public static void lugarDeNascer(LevelEvent.CreateSpawnPosition event) {
		if (!(event.getLevel() instanceof ServerLevel m) || !aqui(m))
			return;
		event.getSettings().setSpawn(CAMA, 180);
		var s = m.getServer();
		var g = m.getGameRules();
		g.getRule(GameRules.RULE_SPAWN_RADIUS).set(0, s);
		for (var r : java.util.List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_DOINSOMNIA, GameRules.RULE_DO_PATROL_SPAWNING, GameRules.RULE_DO_TRADER_SPAWNING))
			g.getRule(r).set(false, s);
		g.getRule(GameRules.RULE_KEEPINVENTORY).set(true, s);
		m.setDayTime(Missao.HORAS[0]);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public static void comecou(ServerStartedEvent event) {
		ServerLevel m = event.getServer().overworld();
		if (!aqui(m))
			return;
		var d = Missao.dados(event.getServer());
		if (d.versao < VERSAO)
			atualizar(m, d);
		retratos(m, d.fotos);
		cerca(m);
		for (BlockPos p : LAMPIOES)                                                     // mundos antigos: a cabana agora tem luz eletrica
			if (m.getBlockState(p).is(Coisas.LAMPIAO.get()))
				por(m, p, Coisas.LAMPADA.get().defaultBlockState().setValue(Coisas.Aparelho.LIGADO, m.getBlockState(p).getValue(Coisas.Aparelho.LIGADO)));
	}

	private static void atualizar(ServerLevel m, Missao.Dados d) {
		int antes = d.versao;
		d.versao = VERSAO;
		if (antes < 1)
			d.etapa = Missao.ESTRADA;
		d.setDirty();
		if (antes < 1)
			montar(m);
		else {
			if (antes < 2)
				casa(m);
			if (antes < 4) {
				Mata.refazer(m, true);
				vila(m);
				lagoa(m);
			}
			if (antes < 5) {
				torre(m);
				varanda(m);
				poco(m);
			}
			if (antes >= 4)
				Mata.refazer(m, false);
			semTroncos(m);
			rua(m);
			saida(m);
		}
		portas(m);
	}

	/** onde fica cada foto dos moradores (Coisas.RETRATOS), em cima de um movel; a ultima, no chao, do lado da cama dele */
	static final BlockPos[] RETRATOS = { VILA_CANTO.offset(32, 2, 14), VILA_CANTO.offset(17, 2, 16), VILA_CANTO.offset(30, 2, 44), CASA_CANTO.offset(7, 3, 3), CASA_CANTO.offset(10, 2, 3) };

	/** poe de volta os porta-retratos que ninguem pegou ainda, virados para dentro do comodo */
	static void retratos(ServerLevel m, int pegas) {
		for (int i = 0; i < RETRATOS.length; i++)
			if ((pegas >> i & 1) == 0 && m.getBlockState(RETRATOS[i]).isAir())
				por(m, RETRATOS[i], Coisas.MOLDURAS.get(i).get().defaultBlockState().setValue(Coisas.Aparelho.LADO, i == 2 ? Direction.NORTH : Direction.SOUTH));
	}

	static boolean montar(ServerLevel m) {
		var modelo = m.getStructureManager().get(LastSignal.id("cabana"));
		boolean foi = modelo.isPresent() && modelo.get().placeInWorld(m, CANTO, CANTO, new StructurePlaceSettings().setKnownShape(true), m.getRandom(), QUIETO);
		campo(m);
		boolean tudo = casa(m) & vila(m) && foi;
		poco(m);
		rua(m);
		lagoa(m);
		saida(m);
		portas(m);
		return tudo;
	}

	private static boolean casa(ServerLevel m) {
		var modelo = m.getStructureManager().get(LastSignal.id("casa"));
		return modelo.isPresent() && modelo.get().placeInWorld(m, CASA_CANTO, CASA_CANTO, new StructurePlaceSettings().setKnownShape(true), m.getRandom(), QUIETO);
	}

	private static boolean vila(ServerLevel m) {
		var modelo = m.getStructureManager().get(LastSignal.id("vila"));
		return modelo.isPresent() && modelo.get().placeInWorld(m, VILA_CANTO, VILA_CANTO, new StructurePlaceSettings().setKnownShape(true), m.getRandom(), QUIETO);
	}

	/** tira as duas arvores mortas que ficavam no meio da rua nos mundos de antes */
	private static void semTroncos(ServerLevel m) {
		for (int x : new int[] { 111, 139 })
			BlockPos.betweenClosedStream(x - 3, Mata.CHAO + 1, -68, x + 3, Mata.CHAO + 16, -62).forEach(p -> {
				BlockState e = m.getBlockState(p);
				if (e.is(Blocks.SPRUCE_LOG) || e.is(Blocks.SPRUCE_WOOD) || e.is(Blocks.SPRUCE_FENCE))
					por(m, p, Blocks.AIR.defaultBlockState());
			});
	}

	/** postes da rua, de braco para o lado de dentro com o lampiao pendurado, e as vidracas da igreja */
	private static void rua(ServerLevel m) {
		int y = Mata.CHAO;
		for (int[] p : new int[][] { { 108, -68 }, { 122, -60 }, { 138, -68 }, { 112, -60 }, { 142, -60 } }) {
			BlockPos b = new BlockPos(p[0], y + 1, p[1]);
			Direction d = p[1] < -64 ? Direction.SOUTH : Direction.NORTH;
			por(m, b.below(), Blocks.COBBLESTONE.defaultBlockState());
			por(m, b, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
			for (int k = 1; k < 5; k++)
				por(m, b.above(k), Blocks.DARK_OAK_FENCE.defaultBlockState());
			por(m, b.above(3).relative(d), Blocks.AIR.defaultBlockState());
			por(m, b.above(4).relative(d), Blocks.DARK_OAK_FENCE.defaultBlockState());
			por(m, b.above(4).relative(d.getOpposite()), Blocks.DARK_OAK_FENCE.defaultBlockState());
			por(m, b.above(3).relative(d), Coisas.LAMPIAO.get().defaultBlockState().setValue(Coisas.Aparelho.LIGADO, false));
		}
		BlockState vidro = Blocks.GLASS_PANE.defaultBlockState();
		for (int x = 150; x < 163; x += 3)
			for (int z : new int[] { -69, -59 })
				for (int k = 3; k < 6; k++)
					for (int l = -1; l < 1; l++)
						por(m, new BlockPos(x + l, y + k, z), vidro);
		vidraca().forEach(p -> por(m, p, vidro));
		for (Direction d : Direction.Plane.HORIZONTAL)                                 // quatro lampioes acesos em volta do sino, para se ver de longe
			por(m, SINO.above().relative(d, 2), Coisas.LAMPIAO.get().defaultBlockState());
		for (var c : java.util.Arrays.copyOf(CASAS, 3))                                // cercas, grades e vidros so se ligam no que esta do lado de verdade: no molde, eles se ligavam ate no ar
			BlockPos.betweenClosedStream(c).forEach(p -> {
				BlockState e = m.getBlockState(p);
				if (e.getBlock() instanceof CrossCollisionBlock) {
					BlockState certo = Block.updateFromNeighbourShapes(e, m, p);
					if (certo != e)
						por(m, p, certo);
				}
			});
	}

	/** a vidraca grande do fundo da igreja, atras das velas */
	static java.util.List<BlockPos> vidraca() {
		var r = new java.util.ArrayList<BlockPos>();
		for (int k = 3; k < 8; k++)
			for (int z = -1; z < 2; z++)
				r.add(new BlockPos(JANELA.getX(), Mata.CHAO + k, JANELA.getZ() + z));
		return r;
	}

	/** a entrada do terreno: portico de troncos com a placa, dois pilares, a porteira e a terra batida ate o asfalto */
	static void saida(ServerLevel m) {
		var r = net.minecraft.util.RandomSource.create(23);
		int px = PORTEIRA.getX(), pz = PORTEIRA.getZ(), y = Mata.CHAO;
		for (int z = pz - 13; z < Mata.RUA - 5; z++)
			for (int x = px - 7; x <= px + 7; x++) {
				double meio = Math.abs(x - px) - (z > pz ? 3.5 + (z - pz) * 0.35 : 2.2 + 1.3 * Math.min(1, (z - pz + 13) / 9.0));
				if (meio > 0.6 && z != pz)
					continue;
				for (int k = 1; k < 7; k++)
					por(m, new BlockPos(x, y + k, z), Blocks.AIR.defaultBlockState());
				if (meio < r.nextFloat() * 0.6)
					por(m, new BlockPos(x, y, z), (r.nextInt(3) == 0 ? Blocks.GRAVEL : r.nextInt(4) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT).defaultBlockState());
			}
		BlockState tronco = Blocks.DARK_OAK_LOG.defaultBlockState();
		for (int l = -1; l < 2; l += 2) {
			for (int k = 1; k <= 6; k++)
				por(m, new BlockPos(px + 5 * l, y + k, pz), tronco);
			for (int k = 1; k <= 2; k++)
				por(m, new BlockPos(px + 4 * l, y + k, pz), (r.nextBoolean() ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
			por(m, new BlockPos(px + 4 * l, y + 3, pz), Blocks.LANTERN.defaultBlockState());
			for (int x = 6; x < 8; x++)
				por(m, new BlockPos(px + x * l, y + 1, pz), Blocks.SPRUCE_FENCE.defaultBlockState().setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
		}
		for (int x = -6; x <= 6; x++)
			por(m, new BlockPos(px + x, y + 7, pz), tronco.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
		for (int x = -1; x < 2; x += 2) {                                              // a placa, dos dois lados
			BlockPos p = new BlockPos(px + x, y + 6, pz);
			por(m, p, Blocks.DARK_OAK_HANGING_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.CeilingHangingSignBlock.ROTATION, 0));
			if (m.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e)
				for (boolean frente : new boolean[] { true, false }) {
					var t = e.getText(frente).setColor(net.minecraft.world.item.DyeColor.WHITE);
					for (int i = 0; i < 3; i++)
						t = t.setMessage(i + 1, net.minecraft.network.chat.Component.translatable("lastsignal.placa." + (x < 0 == frente ? 0 : 1) + "." + i));
					e.setText(t, frente);
				}
		}
		estacionamento(m);
		porteira(m, Missao.dados(m.getServer()).etapa >= Missao.FUGA);
	}

	/** a cerca do terreno, dos dois lados da porteira, sem nenhum buraco */
	private static void cerca(ServerLevel m) {
		for (int l = -1; l < 2; l += 2)
			for (int i = 6; i < 20; i++) {
				BlockPos p = PORTEIRA.offset(l * i, 0, 0);
				if (m.getBlockState(p).canBeReplaced())
					por(m, p, Blocks.SPRUCE_FENCE.defaultBlockState().setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
			}
	}

	/** so cabe um carro: cerca de dois lados, uma tabua para as rodas e um lampiao sempre aceso na entrada */
	private static void estacionamento(ServerLevel m) {
		cerca(m);
		int y = Mata.CHAO + 1;
		BlockState cerca = Blocks.SPRUCE_FENCE.defaultBlockState();
		for (int x = 47; x <= 55; x++)
			por(m, new BlockPos(x, y, 129), cerca.setValue(CrossCollisionBlock.EAST, x < 55).setValue(CrossCollisionBlock.WEST, x > 47).setValue(CrossCollisionBlock.SOUTH, x == 47));
		for (int z = 130; z < 140; z++)
			por(m, new BlockPos(47, y, z), cerca.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
		for (int z = 132; z < 134; z++)
			por(m, new BlockPos(48, y, z), Blocks.SPRUCE_SLAB.defaultBlockState());
		por(m, new BlockPos(55, y + 1, 129), cerca);
		por(m, new BlockPos(55, y + 2, 129), Blocks.LANTERN.defaultBlockState());
	}

	/** duas folhas de madeira; abertas, ficam viradas para a estrada */
	static void porteira(ServerLevel m, boolean aberta) {
		acenderSaida(m, aberta);
		folhas(m, aberta);
	}

	/** so a porteira, sem os lampioes */
	static void folhas(ServerLevel m, boolean aberta) {
		BlockState pau = Blocks.DARK_OAK_FENCE.defaultBlockState(), nada = Blocks.AIR.defaultBlockState();
		for (int k = 0; k < 2; k++)
			for (int l = -1; l < 2; l += 2)
				for (int i = 0; i < 4; i++) {
					if (i < 4 && (i < 3 || l < 0))
						por(m, PORTEIRA.offset(l * (3 - i), k, 0), aberta ? nada : pau.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
					if (i > 0)
						por(m, PORTEIRA.offset(l * 4, k, i), aberta ? pau.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, i < 3) : nada);
				}
	}

	/** os pes dos lampioes que mostram o caminho da estrada, um de cada lado das duas trilhas que vao ate ela */
	static java.util.List<BlockPos> lampioesDaSaida() {
		var r = new java.util.ArrayList<BlockPos>();
		lampioes(r, Mata.TRILHA_SAIDA, 4);
		lampioes(r, Mata.TRILHA_FUGA, 16);
		return r;
	}

	private static void lampioes(java.util.List<BlockPos> r, int[][] t, double anda) {
		for (int i = 1; i < t.length; i++) {
			double dx = t[i][0] - t[i - 1][0], dz = t[i][1] - t[i - 1][1], l = Math.hypot(dx, dz);
			for (; anda < l; anda += 11) {
				double lado = (r.size() % 2 == 0 ? 2.9 : -2.9) / l;
				int x = (int) Math.floor(t[i - 1][0] + 0.5 + dx * anda / l - dz * lado), z = (int) Math.floor(t[i - 1][1] + 0.5 + dz * anda / l + dx * lado);
				if (Mata.patio(x, z) > 1)                                              // la o carro passa
					r.add(new BlockPos(x, Mata.altura(x, z) + 1, z));
			}
			anda -= l;
		}
	}

	/** acende (ou tira) os lampioes da trilha de saida; so onde o mundo ja esta carregado, o resto fica para quando a pessoa chegar perto */
	static void acenderSaida(ServerLevel m, boolean aceso) {
		for (BlockPos p : lampioesDaSaida()) {
			if (!m.isLoaded(p))
				continue;
			boolean tem = m.getBlockState(p.above(2)).is(Blocks.LANTERN);
			if (aceso && !tem && m.getBlockState(p).canBeReplaced() && m.getBlockState(p.above()).canBeReplaced() && m.getBlockState(p.above(2)).canBeReplaced()) {
				m.setBlockAndUpdate(p, Blocks.DARK_OAK_FENCE.defaultBlockState());
				m.setBlockAndUpdate(p.above(), Blocks.DARK_OAK_FENCE.defaultBlockState());
				m.setBlockAndUpdate(p.above(2), Blocks.LANTERN.defaultBlockState());
			} else if (!aceso && tem)
				for (int k = 2; k >= 0; k--)
					m.setBlockAndUpdate(p.above(k), Blocks.AIR.defaultBlockState());
		}
	}

	/** neste pedaco do mundo tem alguma construcao? */
	static boolean construido(int x, int z) {
		return java.util.Arrays.stream(CASAS).limit(4).anyMatch(c -> c.intersects(x, z, x + 15, z + 15));
	}

	/** o poco da vila tem agua funda, ate quase a boca */
	private static void poco(ServerLevel m) {
		for (int y = -6; y <= 0; y++)
			for (int x = -1; x < 2; x++)
				for (int z = -1; z < 2; z++)
					m.setBlock(POCO.offset(x, y, z), (x == 0 && z == 0 && y > -6 ? Blocks.WATER : (x + y + z & 3) == 0 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE).defaultBlockState(), QUIETO);
	}

	/** levanta o telhado da varanda da cabana para tres blocos livres, nos mundos que ja existiam */
	private static void varanda(ServerLevel m) {
		for (int x = 1; x < 16; x++)
			for (int z = 1; z < 3; z++) {
				m.setBlock(CANTO.offset(x, 4, z), z == 1 && x % 4 == 2 ? Blocks.SPRUCE_FENCE.defaultBlockState() : Blocks.AIR.defaultBlockState(), QUIETO);
				m.setBlock(CANTO.offset(x, 5, z), Blocks.RED_NETHER_BRICK_SLAB.defaultBlockState(), QUIETO);
			}
	}

	/** abre a torre e pendura o sino grande, nos mundos que ainda tinham o pequeno */
	static void torre(ServerLevel m) {
		for (int y = -3; y < 2; y++)
			for (int a = -1; a < 2; a++)
				for (int b = -2; b < 3; b++) {
					m.setBlock(SINO.offset(a, y, b), Blocks.AIR.defaultBlockState(), QUIETO);
					m.setBlock(SINO.offset(b, y, a), Blocks.AIR.defaultBlockState(), QUIETO);
				}
		m.setBlock(SINO, Coisas.SINO.get().defaultBlockState(), QUIETO);
	}

	/** o pier, o abrigo de barcos, um barco afundado, e as sete pedras em volta do poco */
	private static void lagoa(ServerLevel m) {
		var r = net.minecraft.util.RandomSource.create(17);
		BlockState tabua = Blocks.SPRUCE_PLANKS.defaultBlockState(), escura = Blocks.DARK_OAK_PLANKS.defaultBlockState(), poste = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), laje = Blocks.SPRUCE_SLAB.defaultBlockState();
		int y = Mata.CHAO;
		for (int z = 77; z <= 94; z++)
			for (int x = z > 89 ? -49 : -48; x <= (z > 89 ? -45 : -46); x++) {
				boolean falta = z < 89 && z > 80 && x != -47 && r.nextFloat() < 0.16F;
				limpar(m, new BlockPos(x, y + 1, z));
				if (!falta)
					por(m, new BlockPos(x, y, z), r.nextInt(4) == 0 ? escura : tabua);
				if ((z % 4 == 1 || z == 94) && (x == (z > 89 ? -49 : -48) || x == (z > 89 ? -45 : -46))) {
					for (int k = y - 1; k > Mata.altura(x, z); k--)
						por(m, new BlockPos(x, k, z), poste);
					por(m, new BlockPos(x, y, z), poste);
					por(m, new BlockPos(x, y + 1, z), Blocks.SPRUCE_FENCE.defaultBlockState());
				}
			}
		por(m, CILINDRO, Coisas.EQUIPAMENTO.get().defaultBlockState().setValue(Coisas.Aparelho.LADO, Direction.WEST));
		for (int x = -63; x <= -57; x++)                                            // abrigo aberto para a agua
			for (int z = 71; z <= 76; z++) {
				for (int k = 1; k < 7; k++)
					por(m, new BlockPos(x, y + k, z), Blocks.AIR.defaultBlockState());
				por(m, new BlockPos(x, y, z), r.nextInt(3) == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : escura);
				boolean canto = (x == -63 || x == -57) && (z == 71 || z == 76);
				for (int k = 1; k <= 3; k++)
					if (canto)
						por(m, new BlockPos(x, y + k, z), Blocks.DARK_OAK_LOG.defaultBlockState());
					else if ((x == -63 || x == -57 || z == 71) && r.nextFloat() > 0.12F * k)
						por(m, new BlockPos(x, y + k, z), r.nextInt(3) == 0 ? escura : tabua);
				if (r.nextFloat() > 0.1F)
					por(m, new BlockPos(x, y + 4, z), Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, z < 74 ? net.minecraft.world.level.block.state.properties.SlabType.TOP : net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
			}
		por(m, new BlockPos(-62, y + 1, 72), Blocks.BARREL.defaultBlockState());
		por(m, new BlockPos(-62, y + 2, 72), Blocks.BARREL.defaultBlockState());
		por(m, new BlockPos(-61, y + 1, 72), Blocks.CRAFTING_TABLE.defaultBlockState());
		por(m, new BlockPos(-58, y + 1, 72), Blocks.HAY_BLOCK.defaultBlockState());
		por(m, new BlockPos(-58, y + 3, 72), Blocks.COBWEB.defaultBlockState());
		BlockPos b = new BlockPos(-68, Mata.altura(-67, 104) + 1, 101);                // barco no fundo, meio enterrado
		for (int z = 0; z < 7; z++)
			for (int x = 0; x < 3; x++) {
				boolean lado = x != 1 || z == 0 || z == 6;
				if ((z == 0 || z == 6) && x != 1)
					continue;
				molhado(m, b.offset(x, 0, z), lado ? escura : laje);
				if (lado && r.nextFloat() < 0.7F && x != 2)
					molhado(m, b.offset(x, 1, z), laje);
			}
		for (int i = 0; i < 7; i++) {                                                 // sete pedras, com correntes que descem para o poco
			double a = i * Math.PI * 2 / 7 + 0.35;
			int x = (int) Math.round(Mata.LAGOA_X + 9.4 * Math.cos(a)), z = (int) Math.round(Mata.LAGOA_Z + 9.4 * Math.sin(a)), base = Mata.altura(x, z), alto = i == 2 ? 2 : 4 + r.nextInt(2);
			for (int k = 1; k <= alto; k++)
				molhado(m, new BlockPos(x, base + k, z), (r.nextBoolean() ? Blocks.MOSSY_COBBLESTONE : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
			int cx = (int) Math.round(Mata.LAGOA_X + 5.6 * Math.cos(a)), cz = (int) Math.round(Mata.LAGOA_Z + 5.6 * Math.sin(a));
			for (int k = 0; k < 16; k++)
				molhado(m, new BlockPos(cx, base - k, cz), Blocks.CHAIN.defaultBlockState());
		}
		tampar(m, true);
	}

	/** a pedra que fecha o poco da lagoa ate a pessoa juntar o medalhao: tres camadas, rente ao fundo */
	static java.util.List<BlockPos> tampa() {
		var l = new java.util.ArrayList<BlockPos>();
		for (int x = -7; x < 8; x++)
			for (int z = -7; z < 8; z++)
				if (Math.hypot(x, z) < 6.6)
					for (int k = 1; k < 4; k++)
						l.add(new BlockPos(Mata.LAGOA_X + x, (int) Gigante.BORDA - k, Mata.LAGOA_Z + z));
		return l;
	}

	static boolean tampado(Level m) {
		return !m.getBlockState(new BlockPos(Mata.LAGOA_X, (int) Gigante.BORDA - 1, Mata.LAGOA_Z)).is(Blocks.WATER);
	}

	static void tampar(ServerLevel m, boolean fecha) {
		for (BlockPos p : tampa()) {
			if (m.getBlockState(p).is(Blocks.CHAIN))
				continue;
			var r = net.minecraft.util.RandomSource.create(p.asLong() * 31);
			r.nextInt();
			double d = Math.hypot(p.getX() - Mata.LAGOA_X, p.getZ() - Mata.LAGOA_Z);
			int n = r.nextInt(10);
			Block b = Math.abs(d - 3.6) < 0.5 && n < 8 ? Blocks.CHISELED_DEEPSLATE : n < 4 ? Blocks.CRACKED_DEEPSLATE_BRICKS : n < 7 ? Blocks.CRACKED_DEEPSLATE_TILES : n < 9 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF;
			m.setBlock(p, (fecha ? b : Blocks.WATER).defaultBlockState(), QUIETO);
		}
	}

	/** dentro da area das construcoes */
	static boolean construcao(int x, int z) {
		return java.util.Arrays.stream(CASAS).anyMatch(c -> x >= c.minX() && x <= c.maxX() && z >= c.minZ() && z <= c.maxZ());
	}

	private static void molhado(ServerLevel m, BlockPos p, BlockState e) {
		por(m, p, e.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED) ? e.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true) : e);
	}

	static boolean igreja(BlockPos p) {
		return p.equals(IGREJA) || p.equals(IGREJA.above());
	}

	/** as sete velas atras do altar */
	static void velas(ServerLevel m, boolean acesas) {
		for (int z = -67; z <= -61; z++) {
			BlockPos p = new BlockPos(163, Mata.CHAO + 2, z);
			if (m.getBlockState(p).is(Blocks.CANDLE))
				m.setBlock(p, m.getBlockState(p).setValue(net.minecraft.world.level.block.CandleBlock.LIT, acesas), Block.UPDATE_ALL);
		}
	}

	static void fecharIgreja(ServerLevel m) {
		BlockState p = m.getBlockState(IGREJA);
		if (p.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d && d.isOpen(p))
			d.setOpen(null, m, p, IGREJA, false);
	}

	/** o livro do altar nao e um livro do jogo: a historia aparece na tela */
	@SubscribeEvent
	public static void leu(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
		if (!event.getPos().equals(LIVRO) || !aqui(event.getLevel()))
			return;
		event.setCanceled(true);
		event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
		if (event.getEntity() instanceof ServerPlayer j && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND)
			Missao.livro(j);
	}

	/** troca as portas comuns pelas que seguram a luz, do jeito que estiverem (aberta ou fechada) */
	private static void portas(ServerLevel m) {
		for (BlockPos p : new BlockPos[] { PORTA, PORTA.above(), CASA_PORTA, CASA_PORTA.above() }) {
			BlockState e = m.getBlockState(p);
			if (e.is(Blocks.SPRUCE_DOOR) || e.is(Blocks.DARK_OAK_DOOR))
				por(m, p, (e.is(Blocks.SPRUCE_DOOR) ? Coisas.PORTA_CABANA : Coisas.PORTA_CASA).get().withPropertiesOf(e));
		}
	}

	/** a porta da casa fica aberta; quando a chave sai da terra, ela bate sozinha */
	static boolean casaAberta(ServerLevel m) {
		return m.getBlockState(CASA_PORTA).getOptionalValue(net.minecraft.world.level.block.DoorBlock.OPEN).orElse(false);
	}

	static void portaDaCasa(ServerLevel m, boolean aberta) {
		BlockState p = m.getBlockState(CASA_PORTA);
		if (p.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d && d.isOpen(p) != aberta)
			d.setOpen(null, m, p, CASA_PORTA, aberta);
	}

	private static void por(ServerLevel m, BlockPos p, BlockState e) {
		m.setBlock(p, e, QUIETO);
	}

	/** cerca caindo aos pedacos, carroca quebrada, fardos podres e o espantalho */
	private static void campo(ServerLevel m) {
		int[] c = Mata.CLAREIRAS[1];
		BlockPos antes = null;
		for (int g = 0; g < 720; g++) {
			double a = Math.toRadians(g / 2.0);
			BlockPos p = new BlockPos((int) Math.round(c[0] + c[2] * 0.9 * Math.cos(a)), Mata.CHAO + 1, (int) Math.round(c[1] + c[3] * 0.9 * Math.sin(a)));
			if (p.equals(antes) || Mata.trilha(p.getX(), p.getZ()) < 4)
				continue;
			antes = p;
			if (Mata.acaso(p.getX() / 5, p.getZ() / 5, 50) < 0.3)
				continue;
			limpar(m, p);
			m.setBlock(p, (Mata.acaso(p.getX(), p.getZ(), 51) < 0.25 ? Blocks.DARK_OAK_FENCE : Blocks.SPRUCE_FENCE).defaultBlockState(), QUIETO);
		}
		for (BlockPos p : BlockPos.betweenClosed(-31, Mata.CHAO + 1, -130, 31, Mata.CHAO + 1, -78))    // liga as cercas
			if (m.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.FenceBlock f)
				for (Direction l : Direction.Plane.HORIZONTAL)
					if (m.getBlockState(p.relative(l)).getBlock() instanceof net.minecraft.world.level.block.FenceBlock)
						por(m, p, m.getBlockState(p).setValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(l), true));
		BlockPos k = new BlockPos(-17, Mata.CHAO + 1, -97);                          // carroca
		for (int x = 0; x < 5; x++)
			for (int z = 0; z < 3; z++) {
				limpar(m, k.offset(x, 0, z));
				if (x < 4 && !(x == 3 && z == 2))
					por(m, k.offset(x, 0, z), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			}
		for (int x : new int[] { 0, 3 })
			for (int z : new int[] { -1, 3 })
				if (x != 3 || z != 3) {
					limpar(m, k.offset(x, 0, z));
					por(m, k.offset(x, 0, z), Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, z < 0 ? Direction.NORTH : Direction.SOUTH));
				}
		for (int x = 0; x < 3; x++)
			por(m, k.offset(x, 1, 0), Blocks.SPRUCE_FENCE.defaultBlockState().setValue(CrossCollisionBlock.EAST, x < 2).setValue(CrossCollisionBlock.WEST, x > 0));
		int[][] fardos = { { 17, 0, -92 }, { 18, 0, -92 }, { 17, 1, -92 }, { 20, 0, -95 }, { -11, 0, -119 } };
		for (int i = 0; i < fardos.length; i++) {
			BlockPos p = new BlockPos(fardos[i][0], Mata.CHAO + 1 + fardos[i][1], fardos[i][2]);
			limpar(m, p);
			por(m, p, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, i % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z));
		}
		espantalho(m, ESPANTALHO, Direction.SOUTH, true);
	}

	private static void limpar(ServerLevel m, BlockPos p) {
		por(m, p.above(), Blocks.AIR.defaultBlockState());
		por(m, p, Blocks.AIR.defaultBlockState());
	}

	/** olha = para onde o rosto aponta */
	static void espantalho(ServerLevel m, BlockPos p, Direction olha, boolean tem) {
		Direction l = olha.getClockWise();
		BlockState nada = Blocks.AIR.defaultBlockState(), pau = Blocks.DARK_OAK_FENCE.defaultBlockState();
		limpar(m, p);
		por(m, p, tem ? pau : nada);
		por(m, p.above(), tem ? Blocks.HAY_BLOCK.defaultBlockState() : nada);
		for (Direction d : new Direction[] { l, l.getOpposite() })
			por(m, p.above().relative(d), tem ? pau.setValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(d.getOpposite()), true) : nada);
		por(m, p.above(2), tem ? Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, olha) : nada);
	}

	static void luzes(ServerLevel m, boolean acesas) {
		for (BlockPos p : LAMPIOES)
			if (m.getBlockState(p).is(Coisas.LAMPADA.get()))
				m.setBlock(p, m.getBlockState(p).setValue(Coisas.Aparelho.LIGADO, acesas), Block.UPDATE_ALL);
	}

	/** a caixa de papelao que a loja deixa na varanda */
	static void pacote(ServerLevel m, boolean tem) {
		if (tem || m.getBlockState(PACOTE).is(Coisas.PACOTE.get()))
			m.setBlock(PACOTE, tem ? Coisas.PACOTE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
	}

	static boolean naCabana(BlockPos p) {
		return p.getX() > CANTO.getX() + 1 && p.getX() < CANTO.getX() + 15 && p.getZ() > CANTO.getZ() + 3 && p.getZ() < CANTO.getZ() + 13 && Math.abs(p.getY() - Mata.CHAO - 4) < 7;
	}

	private static final net.minecraft.world.level.levelgen.structure.BoundingBox[] CASAS = { caixa(CANTO.offset(-1, 0, -1), 18, 14, 17), caixa(CASA_CANTO.above(), 14, 11, 12), caixa(VILA_CANTO.above(), 79, 29, 61), caixa(new BlockPos(-64, Mata.CHAO, 70), 20, 5, 25), caixa(PORTEIRA.offset(-7, -1, -1), 14, 8, 5), caixa(new BlockPos(46, Mata.CHAO, 127), 12, 5, 13) };

	private static net.minecraft.world.level.levelgen.structure.BoundingBox caixa(BlockPos p, int x, int y, int z) {
		return new net.minecraft.world.level.levelgen.structure.BoundingBox(p.getX(), p.getY(), p.getZ(), p.getX() + x, p.getY() + y, p.getZ() + z);
	}

	/** as construcoes nao sao de quem joga: nao da para desmontar */
	@SubscribeEvent
	public static void quebrou(BlockEvent.BreakEvent event) {
		if (event.getLevel() instanceof ServerLevel m && aqui(m) && !event.getPlayer().isCreative() && java.util.Arrays.stream(CASAS).anyMatch(c -> c.isInside(event.getPos())))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void renasceu(PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer j && aqui(j.serverLevel()) && j.getRespawnPosition() == null)
			j.teleportTo(CAMA.getX() + 0.5, CAMA.getY(), CAMA.getZ() + 0.5);
	}
}

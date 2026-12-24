package lastsignal;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** O terreno do Sr. Miller: mata fechada de pinheiros altos. Igual em todos os mundos, para os lugares da historia ficarem no mesmo ponto. */
public class Mata extends ChunkGenerator {
	public static final int CHAO = 72;
	/** clareiras planas: x, z, raio em x, raio em z (a cabana, o campo, a casa sozinha, a vila velha, a lagoa e a casa da mae) */
	static final int[][] CLAREIRAS = { { 0, 0, 14, 13 }, { 0, -104, 31, 25 }, { -118, -62, 16, 15 }, { 130, -64, 47, 38 }, { -52, 104, 37, 33 }, { CasaMae.X, CasaMae.Z + 5, 19, 17 } };
	/** trilha da cabana ate o campo */
	public static final int[][] TRILHA = { { 0, -7 }, { 9, -28 }, { -7, -48 }, { 5, -66 }, { 0, -84 } };
	/** sai da trilha do campo e vai ate a casa sozinha */
	public static final int[][] TRILHA_CASA = { { -7, -48 }, { -30, -40 }, { -55, -57 }, { -82, -48 }, { -104, -58 } };
	/** sai da trilha do campo e vai ate a vila velha */
	public static final int[][] TRILHA_VILA = { { 9, -28 }, { 34, -40 }, { 58, -26 }, { 84, -44 }, { 104, -62 } };
	/** sai da frente da cabana, da a volta nela e vai ate a lagoa */
	public static final int[][] TRILHA_LAGOA = { { 0, -7 }, { -14, -14 }, { -22, 10 }, { -36, 32 }, { -30, 54 }, { -44, 74 } };
	/** sai da trilha da lagoa e vai ate a porteira */
	public static final int[][] TRILHA_SAIDA = { { -30, 54 }, { -8, 60 }, { 12, 80 }, { 30, 88 }, { 44, 110 }, { 60, 126 }, { 60, 141 } };
	/** sai do poco da vila, entre as duas casas do sul, e vai direto ate a porteira: o caminho da fuga */
	public static final int[][] TRILHA_FUGA = { { 127, -61 }, { 127, -36 }, { 112, -8 }, { 102, 22 }, { 84, 48 }, { 82, 78 }, { 64, 104 }, { 60, 126 } };
	/** a estrada passa reta de um lado ao outro do mundo, no z = RUA */
	public static final int RUA = 152;
	/** o meio da lagoa, onde fica o poco; e ate onde a agua sobe */
	public static final int LAGOA_X = -52, LAGOA_Z = 104, AGUA = CHAO - 1, POCO = 44;
	/** um pinheiro por quadrado deste lado */
	private static final int LADO = 5, COPA = 5;

	private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GERADORES = DeferredRegister.create(Registries.CHUNK_GENERATOR, LastSignal.ID);
	private static final MapCodec<Mata> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, Mata::new));
	static {
		GERADORES.register("mata", () -> CODEC);
	}

	/** x, z, altura do tronco, e se esta seco */
	public record Pinheiro(int x, int z, int alto, boolean seco) {
	}

	static void registrar(IEventBus barramento) {
		GERADORES.register(barramento);
	}

	public Mata(BiomeSource biomas) {
		super(biomas);
	}

	static double acaso(int x, int z, int k) {
		long n = x * 341873128712L + z * 132897987541L + k * 6364136223846793005L + 91991L;
		n = (n ^ n >>> 30) * 0xBF58476D1CE4E5B9L;
		n = (n ^ n >>> 27) * 0x94D049BB133111EBL;
		return ((n ^ n >>> 31) >>> 11) / (double) (1L << 53);
	}

	private static double onda(double x, double z, int k) {
		int i = Mth.floor(x), j = Mth.floor(z);
		double u = Mth.smoothstep(x - i), v = Mth.smoothstep(z - j);
		return Mth.lerp2(u, v, acaso(i, j, k), acaso(i + 1, j, k), acaso(i, j + 1, k), acaso(i + 1, j + 1, k));
	}

	/** 1 = beirada da clareira mais perto; menor que 1 = dentro */
	public static double clareira(double x, double z) {
		double perto = 99;
		for (int i = 0; i < CLAREIRAS.length; i++)
			perto = Math.min(perto, clareira(x, z, i));
		return perto;
	}

	private static double clareira(double x, double z, int i) {
		int[] c = CLAREIRAS[i];
		return Math.hypot((x - c[0]) / c[2], (z - c[1]) / c[3]);
	}

	private static final int[][][] TRILHAS = { TRILHA, TRILHA_CASA, TRILHA_VILA, TRILHA_LAGOA, TRILHA_SAIDA, TRILHA_FUGA };

	/** menor que 1 = dentro da lagoa */
	public static double lagoa(double x, double z) {
		double d = Math.hypot((x - LAGOA_X) / 30, (z - LAGOA_Z) / 26);
		return d > 1.3 ? d : d + 0.12 * (onda(x / 9, z / 9, 12) - 0.5);
	}

	/** quanto o chao desce debaixo da agua: beirada rasa, fundo de lama e, no meio, o poco */
	private static double fundo(int x, int z) {
		double s = 1 - lagoa(x, z), r = Math.hypot(x - LAGOA_X, z - LAGOA_Z);
		if (s <= 0)
			return 0;
		if (r < 6.6)
			return CHAO - POCO;
		return 2.4 * Mth.smoothstep(Mth.clamp(s / 0.1, 0, 1)) + 10.6 * Mth.smoothstep(Mth.clamp((s - 0.06) / 0.5, 0, 1));
	}

	public static double trilha(double x, double z) {
		return perto(TRILHAS, x, z) + 1.6 * (onda(x / 7, z / 7, 9) - 0.5);
	}

	private static double perto(int[][][] trilhas, double x, double z) {
		double perto = 999;
		for (int[][] t : trilhas)
			for (int i = 1; i < t.length; i++) {
				double ax = t[i - 1][0], az = t[i - 1][1], dx = t[i][0] - ax, dz = t[i][1] - az;
				double u = Mth.clamp(((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz), 0, 1);
				perto = Math.min(perto, Math.hypot(x - ax - u * dx, z - az - u * dz));
			}
		return perto;
	}

	/** a quantos blocos do estacionamento: um pedaco plano logo depois da porteira, do lado oeste */
	public static double patio(double x, double z) {
		return Math.hypot(Math.max(0, Math.max(47 - x, x - 64)), Math.max(0, Math.max(127 - z, z - 139)));
	}

	/** altura do bloco de cima */
	public static int altura(int x, int z) {
		double h = CHAO + 16 * (onda(x / 90.0, z / 90.0, 1) - 0.45) + 7 * (onda(x / 31.0, z / 31.0, 2) - 0.5) + 2.4 * (onda(x / 11.0, z / 11.0, 3) - 0.5);
		h = Mth.lerp(Mth.smoothstep(Mth.clamp((clareira(x, z) - 1) / 1.1, 0, 1)), CHAO, h);
		h = Mth.lerp(Mth.smoothstep(Mth.clamp((Math.abs(z - RUA) - 14) / 10.0, 0, 1)), CHAO, h);          // a estrada e plana
		double t = Mth.clamp((trilha(x, z) - 2) / 9, 0, 1);                         // perto da trilha o morro fica mais manso
		h = Mth.lerp(Mth.smoothstep(t), Mth.lerp(0.45, CHAO, h), h);
		return Mth.clamp((int) Math.round(Mth.lerp(Mth.smoothstep(Mth.clamp(patio(x, z) / 9, 0, 1)), CHAO, h) - fundo(x, z)), 40, 130);
	}

	/** o pinheiro daquele quadrado, ou nada */
	static Pinheiro pinheiro(int i, int j) {
		if (acaso(i, j, 20) < 0.1)
			return null;
		int x = i * LADO + (int) (LADO * acaso(i, j, 21)), z = j * LADO + (int) (LADO * acaso(i, j, 22));
		if (clareira(x, z) < 1.04 || trilha(x, z) < 2.6 || Math.abs(z - RUA) < 13 || patio(x, z) < 2.4)
			return null;
		boolean seco = acaso(i, j, 23) < 0.1;
		return new Pinheiro(x, z, (int) (seco ? 9 + 9 * acaso(i, j, 24) : 19 + 15 * acaso(i, j, 24)), seco);
	}

	public static List<Pinheiro> pinheiros(int x0, int z0, int x1, int z1) {
		var l = new ArrayList<Pinheiro>();
		for (int i = Math.floorDiv(x0, LADO); i <= Math.floorDiv(x1, LADO); i++)
			for (int j = Math.floorDiv(z0, LADO); j <= Math.floorDiv(z1, LADO); j++) {
				Pinheiro p = pinheiro(i, j);
				if (p != null && p.x >= x0 && p.x <= x1 && p.z >= z0 && p.z <= z1)
					l.add(p);
			}
		return l;
	}

	private static BlockState chao(int x, int z) {
		double c = clareira(x, z), n = onda(x / 6.0, z / 6.0, 5) * 0.7 + acaso(x, z, 6) * 0.3;
		int r = z - RUA;
		if (Math.abs(r) < 6) {                                                          // asfalto velho, faixa amarela no meio e brancas nas beiradas
			if (r == 0 && Math.floorMod(x, 9) < 5 && n > 0.2)
				return Blocks.YELLOW_TERRACOTTA.defaultBlockState();
			if (Math.abs(r) == 5 && n > 0.22)
				return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
			return (n > 0.7 ? Blocks.CYAN_TERRACOTTA : Blocks.GRAY_CONCRETE).defaultBlockState();
		}
		if (Math.abs(r) < 8)
			return (n > 0.4 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState();
		if (patio(x, z) < 0.9 - acaso(x, z, 7) && x < 63)                                // brita batida, com marcas de terra
			return (n > 0.42 ? Blocks.GRAVEL : n > 0.2 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT).defaultBlockState();
		double l = lagoa(x, z);
		if (l < 1.08) {
			if (Math.hypot(x - LAGOA_X, z - LAGOA_Z) < 8)
				return (n > 0.5 ? Blocks.DEEPSLATE : Blocks.TUFF).defaultBlockState();
			return (n > 0.68 ? Blocks.GRAVEL : n < 0.2 ? Blocks.COARSE_DIRT : Blocks.MUD).defaultBlockState();
		}
		if (trilha(x, z) < 1.7 && c > 0.72)
			return (n > 0.62 ? Blocks.GRAVEL : n > 0.35 ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState();
		if (c < 1)
			return (n > 0.72 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState();
		return (n > 0.3 ? Blocks.PODZOL : Blocks.COARSE_DIRT).defaultBlockState();
	}

	private static BlockState bloco(int y, int alto, BlockState chao) {
		return y == 0 ? Blocks.BEDROCK.defaultBlockState() : y == alto ? chao : y > alto - 4 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
	}

	/** escreve so o que cai dentro deste pedaco do mundo */
	private static class Mao {
		final ChunkAccess c;
		final int x0, z0;
		final Heightmap fundo, cima;
		final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		/** ao refazer um mundo pronto, desenha primeiro aqui, e depois troca so o que mudou */
		static final int BAIXO = 41, ALTO = 175;
		BlockState[] rascunho;

		BlockState ver(int x, int y, int z) {
			if (rascunho == null)
				return c.getBlockState(p.set(x, y, z));
			return y < BAIXO || y >= ALTO ? Blocks.AIR.defaultBlockState() : rascunho[((y - BAIXO) * 16 + z - z0) * 16 + x - x0];
		}

		Mao(ChunkAccess c) {
			this.c = c;
			x0 = c.getPos().getMinBlockX();
			z0 = c.getPos().getMinBlockZ();
			fundo = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
			cima = c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		}

		void por(int x, int y, int z, BlockState q, boolean soNoAr) {
			if (x < x0 || z < z0 || x > x0 + 15 || z > z0 + 15 || soNoAr && !ver(x, y, z).isAir())
				return;
			if (rascunho != null) {
				if (y >= BAIXO && y < ALTO)
					rascunho[((y - BAIXO) * 16 + z - z0) * 16 + x - x0] = q;
				return;
			}
			c.setBlockState(p.set(x, y, z), q, false);
			fundo.update(x - x0, y, z - z0, q);
			cima.update(x - x0, y, z - z0, q);
		}
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender b, RandomState r, StructureManager e, ChunkAccess c) {
		encher(new Mao(c));
		return CompletableFuture.completedFuture(c);
	}

	/** refaz pedacos de um mundo antigo, que ja estavam prontos antes de a vila e a lagoa existirem */
	static void refazer(net.minecraft.server.level.ServerLevel n, boolean tudo) {
		for (int i = -10; i < 14; i++)
			for (int j = -8; j < 12; j++) {
				if (i >= -1 && i <= 0 && j >= -1 && j <= 0)                                // a cabana fica como esta
					continue;
				boolean muda = false;
				for (int k = 0; k < 25 && !muda; k++) {
					int x = i * 16 + k % 5 * 4, z = j * 16 + k / 5 * 4;
					muda = perto(new int[][][] { TRILHA_SAIDA, TRILHA_FUGA }, x, z) < 13 || Math.abs(z - RUA) < 27 || patio(x, z) < 14 || tudo && (perto(new int[][][] { TRILHA_VILA, TRILHA_LAGOA }, x, z) < 13 || clareira(x, z, 3) < 2.2 || clareira(x, z, 4) < 2.2);
				}
				if (!muda || !tudo && j < 8 && (Lugar.construido(i * 16, j * 16) || lagoa(i * 16 + 8, j * 16 + 8) < 1.3) || Math.min(clareira(i * 16 + 8, j * 16 + 8, 1), clareira(i * 16 + 8, j * 16 + 8, 2)) < 1.3)
					continue;
				if (n.getChunkSource().chunkMap.read(new net.minecraft.world.level.ChunkPos(i, j)).join().isEmpty())      // ninguem passou por ali: ja nasce certo
					continue;
				var c = n.getChunk(i, j);
				Mao r = new Mao(c);
				r.rascunho = new BlockState[(Mao.ALTO - Mao.BAIXO) * 256];
				java.util.Arrays.fill(r.rascunho, Blocks.AIR.defaultBlockState());
				encher(r);
				for (int k = r.rascunho.length - 1; k >= 0; k--)                              // de cima para baixo
					if (c.getBlockState(r.p.set(r.x0 + (k & 15), Mao.BAIXO + (k >> 8), r.z0 + (k >> 4 & 15))) != r.rascunho[k])
						c.setBlockState(r.p, r.rascunho[k], false);
				c.setUnsaved(true);
			}
	}

	private static void encher(Mao m) {
		for (int x = m.x0; x < m.x0 + 16; x++)
			for (int z = m.z0; z < m.z0 + 16; z++) {
				int alto = altura(x, z);
				BlockState chao = chao(x, z);
				for (int y = 0; y <= alto; y++)
					m.por(x, y, z, bloco(y, alto, chao), false);
				if (lagoa(x, z) < 1.08)
					for (int y = alto + 1; y <= AGUA; y++)
						m.por(x, y, z, Blocks.WATER.defaultBlockState(), false);
			}
		for (Pinheiro p : pinheiros(m.x0 - COPA, m.z0 - COPA, m.x0 + 15 + COPA, m.z0 + 15 + COPA))
			arvore(m, p);
		for (int x = m.x0; x < m.x0 + 16; x++)
			for (int z = m.z0; z < m.z0 + 16; z++)
				mato(m, x, z);
	}

	private static void arvore(Mao m, Pinheiro p) {
		int base = altura(p.x, p.z) + 1, nu = (int) (p.alto * (0.34 + 0.16 * acaso(p.x, p.z, 30)));
		BlockState tronco = Blocks.SPRUCE_LOG.defaultBlockState(), folha = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 0; y < p.alto; y++)
			m.por(p.x, base + y, p.z, tronco, false);
		if (p.alto > 27)                                                           // raiz grossa
			for (Direction d : Direction.Plane.HORIZONTAL)
				if (acaso(p.x + d.getStepX(), p.z + d.getStepZ(), 31) < 0.7)
					for (int y = altura(p.x + d.getStepX(), p.z + d.getStepZ()) + 1; y < base + 1 + (int) (2 * acaso(p.x, p.z, 32)); y++)
						m.por(p.x + d.getStepX(), y, p.z + d.getStepZ(), Blocks.SPRUCE_WOOD.defaultBlockState(), true);
		for (int y = 3; y < (p.seco ? p.alto - 1 : nu); y++)                        // galhos secos
			for (Direction d : Direction.Plane.HORIZONTAL)
				if (acaso(p.x * 31 + y, p.z * 17 + d.get2DDataValue(), 33) < (p.seco ? 0.2 : 0.055))
					m.por(p.x + d.getStepX(), base + y, p.z + d.getStepZ(), Blocks.SPRUCE_FENCE.defaultBlockState().setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d.getOpposite()), true), true);
		if (p.seco)
			return;
		for (int y = nu; y <= p.alto + 1; y++) {
			double t = (y - nu) / (double) (p.alto + 1 - nu), largo = Mth.lerp(t, 4.1, 0.4) - new double[] { 0, 0.9, 1.7 }[(p.alto + 1 - y) % 3] * (1 - 0.5 * t);
			int n = Mth.ceil(largo);
			for (int x = -n; x <= n; x++)
				for (int z = -n; z <= n; z++)
					if (Math.hypot(x, z) <= largo - 0.7 * acaso((p.x + x) * 7 + y, p.z + z, 34) + 0.25)
						m.por(p.x + x, base + y, p.z + z, folha, true);
		}
	}

	private static void mato(Mao m, int x, int z) {
		int y = altura(x, z) + 1;
		double c = clareira(x, z), q = acaso(x, z, 40);
		if (lagoa(x, z) < 1.08 && y <= AGUA) {
			if (q < 0.16 && Math.hypot(x - LAGOA_X, z - LAGOA_Z) > 12)
				m.por(x, y, z, Blocks.SEAGRASS.defaultBlockState(), false);
			return;
		}
		int r = z - RUA;
		if (Math.abs(r) < 13) {
			if (r == 9 && Math.floorMod(x, 26) == 7)                                       // postes de luz sem luz
				for (int k = 0; k < 9; k++) {
					m.por(x, y + k, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), true);
					if (k == 7)
						for (int l = -1; l < 2; l += 2)
							m.por(x, y + k, z + l, Blocks.SPRUCE_FENCE.defaultBlockState().setValue(l < 0 ? PipeBlock.SOUTH : PipeBlock.NORTH, true), true);
				}
			else if (r == -12 && trilha(x, z) > 7 && x > 0 && x < 124) {                     // a cerca do terreno
				m.por(x, y, z, Blocks.SPRUCE_FENCE.defaultBlockState().setValue(PipeBlock.EAST, true).setValue(PipeBlock.WEST, true), true);
			} else if (Math.abs(r) > 7 && trilha(x, z) > 3.5 && q < 0.4)
				m.por(x, y, z, Blocks.SHORT_GRASS.defaultBlockState(), true);
			return;
		}
		if (trilha(x, z) < 1.7 || patio(x, z) < 1)
			return;
		if (c < 1) {
			if (q < 0.42)
				m.por(x, y, z, Blocks.SHORT_GRASS.defaultBlockState(), true);
			else if (q < 0.5)
				alta(m, Blocks.TALL_GRASS, x, y, z);
			else if (q < 0.52)
				m.por(x, y, z, Blocks.DEAD_BUSH.defaultBlockState(), true);
		} else if (q < 0.17)
			m.por(x, y, z, Blocks.FERN.defaultBlockState(), true);
		else if (q < 0.22)
			alta(m, Blocks.LARGE_FERN, x, y, z);
		else if (q < 0.235)
			m.por(x, y, z, Blocks.DEAD_BUSH.defaultBlockState(), true);
		else if (q < 0.24)
			m.por(x, y, z, Blocks.BROWN_MUSHROOM.defaultBlockState(), true);
	}

	private static void alta(Mao m, Block b, int x, int y, int z) {
		if (x < m.x0 || z < m.z0 || x > m.x0 + 15 || z > m.z0 + 15 || !m.ver(x, y, z).isAir() || !m.ver(x, y + 1, z).isAir())
			return;
		m.por(x, y, z, b.defaultBlockState(), true);
		m.por(x, y + 1, z, b.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), true);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types t, LevelHeightAccessor m, RandomState r) {
		return altura(x, z) + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor m, RandomState r) {
		int alto = altura(x, z);
		BlockState[] q = new BlockState[alto + 1];
		for (int y = 0; y <= alto; y++)
			q[y] = bloco(y, alto, chao(x, z));
		return new NoiseColumn(0, q);
	}

	@Override
	public void applyCarvers(WorldGenRegion m, long s, RandomState r, BiomeManager b, StructureManager e, ChunkAccess c, GenerationStep.Carving t) {
	}

	@Override
	public void buildSurface(WorldGenRegion m, StructureManager e, RandomState r, ChunkAccess c) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion m) {
	}

	@Override
	public int getGenDepth() {
		return 256;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public void addDebugScreenInfo(List<String> l, RandomState r, BlockPos p) {
	}
}

package lastsignal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/** A casa da mae, bem longe na beira da estrada. So e construida quando a caminhonete leva a pessoa para la. */
public class CasaMae {
	/** o meio da casa; a parede da frente (norte) fica no z = Z e a da cozinha no z = Z + 9 */
	public static final int X = -470, Z = Mata.RUA + 17, Y = Mata.CHAO + 1;
	/** onde a pessoa senta; onde a mae fica servindo; onde ela mexe no fogao; e o vidro da janela da cozinha */
	public static final Vec3 CADEIRA = new Vec3(X + 0.5, Y + 0.5, Z + 3.5), SERVE = new Vec3(X + 0.9, Y, Z + 6.5), FOGAO = new Vec3(X - 2.5, Y, Z + 7.3), JANELA = new Vec3(X + 0.5, Y + 2, Z + 9.5);

	/** onde o carro para no quintal, de frente para a casa; e quem joga: a porta do carro, a da casa, e ao lado da cadeira */
	public static final Vec3 CARRO = new Vec3(X - 2.5, Y, Z - 5.2), DESCE = new Vec3(X - 0.6, Y, Z - 5.6), PORTA = new Vec3(X + 2.5, Y, Z - 1.3), DO_LADO = new Vec3(X + 1.6, Y, Z + 3.3);
	private static final Vec3 SALA = new Vec3(X + 2.5, Y, Z + 1.8);
	/** os tempos da chegada, em tiques: o carro para, a pessoa desce, chega na porta, abre, entra, senta */
	public static final int PAROU = 120, SAI = 144, ANDA = 154, BATEU = 188, ABRE = 192, ENTRA = 200, SENTA = 232, SENTOU = 246;

	private static final int LADO = 5, FUNDO = 9;

	/** quem joga, da porta do carro ate o lado da cadeira */
	public static Vec3 entrando(double t) {
		if (t < ENTRA)
			return DESCE.lerp(PORTA, suave(t, ANDA, BATEU));
		double d = suave(t, ENTRA, SENTA - 2) * (SALA.distanceTo(PORTA) + DO_LADO.distanceTo(SALA)), l = SALA.distanceTo(PORTA);
		return d < l ? PORTA.lerp(SALA, d / l) : SALA.lerp(DO_LADO, Math.min(1, (d - l) / DO_LADO.distanceTo(SALA)));
	}

	private static double suave(double t, double a, double b) {
		return net.minecraft.util.Mth.smoothstep(net.minecraft.util.Mth.clamp((t - a) / (b - a), 0, 1));
	}

	static void porta(ServerLevel m, boolean aberta) {
		BlockPos p = new BlockPos(X + 2, Y, Z);
		BlockState e = m.getBlockState(p);
		if (e.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d && d.isOpen(e) != aberta)
			d.setOpen(null, m, e, p, aberta);
	}

	/** pede o terreno antes, para a tela nao parar na hora de chegar */
	static void chamar(ServerLevel m) {
		ChunkPos c = new ChunkPos(new BlockPos(X, Y, Z + 4));
		m.getChunkSource().addRegionTicket(TicketType.PORTAL, c, 3, new BlockPos(X, Y, Z + 4));
	}

	static void fazer(ServerLevel m) {
		var p = new BlockPos.MutableBlockPos();
		for (int x = -LADO - 4; x <= LADO + 4; x++)
			for (int z = -9; z <= FUNDO + 4; z++)
				for (int y = 0; y < 12; y++)
					if (!m.getBlockState(p.set(X + x, Y + y, Z + z)).isAir())
						m.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
		BlockState parede = Blocks.BIRCH_PLANKS.defaultBlockState(), pilar = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), piso = Blocks.SPRUCE_PLANKS.defaultBlockState(), vidro = Blocks.GLASS_PANE.defaultBlockState();
		for (int x = -LADO; x <= LADO; x++)
			for (int z = 0; z <= FUNDO; z++) {
				boolean cx = Math.abs(x) == LADO, cz = z == 0 || z == FUNDO;
				por(m, x, -1, z, cx || cz ? Blocks.COBBLESTONE.defaultBlockState() : piso);
				por(m, x, 3, z, cx && cz ? pilar : cx || cz ? parede : Blocks.SPRUCE_PLANKS.defaultBlockState());
				if (cx || cz)
					for (int y = 0; y < 3; y++)
						por(m, x, y, z, cx && cz ? pilar : parede);
			}
		// janelas: a da cozinha, que da para a mata; duas na frente e uma de cada lado
		for (int y = 1; y < 3; y++) {
			for (int x = -1; x < 2; x++)
				por(m, x, y, FUNDO, vidro.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true));
			for (int x : new int[] { -3, -2 })
				por(m, x, y, 0, vidro.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true));
			for (int l = -1; l < 2; l += 2)
				for (int z = 3; z < 5; z++)
					por(m, l * LADO, y, z, vidro.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true));
		}
		// telhado de duas aguas, com a beirada para fora
		for (int k = 0; k <= 6; k++)
			for (int x = -LADO - 1; x <= LADO + 1; x++) {
				int y = 3 + k;
				if (k < 6) {
					por(m, x, y, k - 1, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
					por(m, x, y, FUNDO + 1 - k, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
				}
				if (Math.abs(x) == LADO && k > 0 && k < 6)
					for (int z = k; z <= FUNDO - k; z++)
						por(m, x, y, z, parede);
			}
		for (int x = -LADO; x <= LADO; x++)                                              // o forro cobre o buraco que o telhado deixou na beirada das paredes
			for (int z = 1; z < FUNDO; z++)
				por(m, x, 3, z, Math.abs(x) == LADO ? parede : piso);
		// chamine do fogao, com fumaca
		for (int y = 3; y < 9; y++)
			por(m, -4, y, 7, Blocks.BRICKS.defaultBlockState());
		por(m, -4, 9, 7, Blocks.CAMPFIRE.defaultBlockState());
		// porta, degrau e caminho ate a estrada
		BlockState porta = Coisas.PORTA_CABANA.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
		por(m, 2, 0, 0, porta.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
		por(m, 2, 1, 0, porta.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		for (int z = -9; z < 0; z++)
			for (int x = 1; x < 4; x++)
				if (z == -1 || x == 2 || (x + z & 1) == 0)
					por(m, x, -1, z, z == -1 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
		luz(m, 3, 2, -1);
		por(m, 3, 3, -1, Blocks.DARK_OAK_PLANKS.defaultBlockState());
		for (int x : new int[] { -4, -3, -2, -1, 0 })                                    // canteiro debaixo da janela
			por(m, x, 0, -1, (x % 2 == 0 ? Blocks.AZURE_BLUET : Blocks.OXEYE_DAISY).defaultBlockState());
		for (int x : new int[] { -4, -3, -2, -1, 0 })
			por(m, x, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
		// cozinha: fogao, pia e balcao debaixo da janela
		BlockState balcao = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
		por(m, -4, 0, 8, Blocks.BARREL.defaultBlockState());
		por(m, -3, 0, 8, Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(BlockStateProperties.LIT, true));
		por(m, -2, 0, 8, balcao);
		por(m, -1, 0, 8, balcao);
		por(m, 0, 0, 8, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		for (int x = 1; x < 4; x++)
			por(m, x, 0, 8, x == 3 ? Blocks.BARREL.defaultBlockState() : balcao);
		por(m, 3, 1, 8, Blocks.POTTED_AZALEA.defaultBlockState());
		por(m, -2, 1, 8, Blocks.FLOWER_POT.defaultBlockState());
		por(m, 4, 0, 8, Blocks.QUARTZ_BLOCK.defaultBlockState());                          // geladeira
		por(m, 4, 1, 8, Blocks.QUARTZ_BLOCK.defaultBlockState());
		// mesa posta, duas cadeiras
		for (int x = -1; x < 2; x++)
			por(m, x, 0, 5, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
		por(m, 0, 1, 5, Coisas.CAFE.get().defaultBlockState().setValue(Coisas.Aparelho.LADO, Direction.NORTH));
		por(m, 0, 0, 3, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		for (int x = -2; x < 3; x++)
			for (int z = 3; z < 7; z++)
				if (m.getBlockState(new BlockPos(X + x, Y, Z + z)).isAir())
					por(m, x, 0, z, Blocks.RED_CARPET.defaultBlockState());
		// o resto da sala
		for (int y = 0; y < 2; y++)
			por(m, -4, y, 2, Blocks.BOOKSHELF.defaultBlockState());
		por(m, -4, 0, 3, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
		por(m, -4, 1, 3, Blocks.POTTED_FERN.defaultBlockState());
		por(m, 4, 0, 3, Blocks.WHITE_WOOL.defaultBlockState());
		por(m, 4, 0, 4, Blocks.WHITE_WOOL.defaultBlockState());
		luz(m, -3, 2, 5);
		luz(m, 3, 2, 5);
		luz(m, 0, 2, 1);
	}

	private static void luz(ServerLevel m, int x, int y, int z) {
		por(m, x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	private static void por(ServerLevel m, int x, int y, int z, BlockState e) {
		m.setBlock(new BlockPos(X + x, Y + y, Z + z), e, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}
}

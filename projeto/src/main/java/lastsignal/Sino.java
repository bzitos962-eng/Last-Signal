package lastsignal;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** O sino grande da torre da igreja: um so bloco, com um desenho de tres blocos (cliente/Torre.java) que balanca quando toca. */
public class Sino extends Block implements EntityBlock {
	/** de quantos em quantos tiques ele bate */
	static final int BATE = 34;

	Sino(Properties p) {
		super(p);
	}

	/** uma badalada: todo mundo por perto ve ele balancar */
	static void tocar(Level m) {
		m.playSound(null, Lugar.SINO, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.MASTER, 6, 0.5F);
		m.blockEvent(Lugar.SINO, Coisas.SINO.get(), 1, 0);
	}

	@Override
	protected RenderShape getRenderShape(BlockState e) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected boolean triggerEvent(BlockState e, Level m, BlockPos p, int a, int b) {
		return m.getBlockEntity(p) instanceof Corpo c && c.triggerEvent(a, b);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos p, BlockState e) {
		return new Corpo(p, e);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level m, BlockState e, BlockEntityType<T> t) {
		return m.isClientSide ? (n, p, s, c) -> ((Corpo) c).passa() : null;
	}

	public static class Corpo extends BlockEntity {
		private float fase, forca, quer;
		/** o giro do sino e o do badalo, que chega atrasado */
		public float antes, agora, badaloAntes, badalo;

		Corpo(BlockPos p, BlockState e) {
			super(Coisas.CORPO_SINO.get(), p, e);
		}

		private void passa() {
			fase += Mth.PI / BATE;
			quer *= 0.992F;
			forca += (quer - forca) * 0.12F;
			antes = agora;
			badaloAntes = badalo;
			float vento = 0.012F * Mth.sin(level.getGameTime() * 0.03F);
			agora = 0.36F * forca * Mth.sin(fase) + vento;
			badalo = 0.52F * forca * Mth.sin(fase - 0.5F) + vento;
		}

		@Override
		public boolean triggerEvent(int a, int b) {
			if (a != 1)
				return super.triggerEvent(a, b);
			if (forca < 0.05F)
				fase = 0;
			quer = 1;
			return true;
		}
	}
}

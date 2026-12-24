package lastsignal;

import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** Porta que segura a luz. A do jogo deixa a luz passar mesmo fechada, e a lanterna aparecia do outro lado. */
class Porta extends DoorBlock {
	Porta(BlockSetType tipo, BlockBehaviour.Properties p) {                        // sem noOcclusion: e isso que faz a forma da porta valer para a luz
		super(tipo, p);
	}

	/** a da igreja so abre com a chave velha */
	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(BlockState e, net.minecraft.world.level.Level m, net.minecraft.core.BlockPos p, net.minecraft.world.entity.player.Player j, net.minecraft.world.phys.BlockHitResult h) {
		if (Lugar.igreja(p) && Lugar.aqui(m) && (m.isClientSide ? lastsignal.cliente.Recebe.trancada() : j instanceof net.minecraft.server.level.ServerPlayer s && Missao.trancada(s)))
			return net.minecraft.world.InteractionResult.sidedSuccess(m.isClientSide);
		return super.useWithoutItem(e, m, p, j, h);
	}

	@Override
	protected boolean useShapeForLightOcclusion(BlockState e) {
		return true;
	}
}

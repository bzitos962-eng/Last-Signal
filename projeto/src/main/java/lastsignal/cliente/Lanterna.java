package lastsignal.cliente;

import java.util.HashMap;
import java.util.Map;

import lastsignal.Coisas;
import lastsignal.LastSignal;
import lastsignal.Rede;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** O facho da lanterna: luzes invisiveis postas so na tela de quem joga, ao longo da mira. O mundo de verdade nao muda. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Lanterna {
	private static final double[][] FACHO = { { 2, 12 }, { 5, 14 }, { 9, 15 }, { 13, 15 }, { 18, 15 } };
	private static final Map<BlockPos, Integer> POSTAS = new HashMap<>();
	private static ClientLevel mundo;
	/** G: perto da mao, e o jogo nao usa */
	static final KeyMapping TECLA = new KeyMapping("key.lastsignal.lanterna", GLFW.GLFW_KEY_G, "itemGroup.lastsignal");
	static boolean acesa = true;
	/** quanto tempo a dica ainda fica forte na tela */
	static int dica;
	private static boolean tinha;

	@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
	static class Registro {
		@SubscribeEvent
		static void teclas(RegisterKeyMappingsEvent event) {
			event.register(TECLA);
		}
	}

	/** ar, ou agua parada */
	private static boolean livre(BlockPos p) {
		var e = mundo.getBlockState(p);
		return e.isAir() || e.is(Blocks.WATER) && e.getFluidState().isSource();
	}

	private static void botao(Minecraft mc) {
		boolean tem = mc.player != null && Nevoa.aqui(mundo) && mc.player.isHolding(Coisas.LANTERNA.get());
		if (dica > 0)
			dica--;
		if (tem && !tinha)
			dica = 300;
		tinha = tem;
		while (TECLA.consumeClick())
			if (tem) {
				acesa = !acesa;
				dica = 100;
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, acesa ? 1.7F : 1.4F, 0.25F));
				PacketDistributor.sendToServer(new Rede.Pedido("lanterna:" + (acesa ? 1 : 0)));
			}
	}

	/** a cada golpe de pa o servidor manda de volta o bloco da frente, sem a luz: ela volta antes de a imagem ser desenhada, e nada pisca */
	@SubscribeEvent
	public static void quadro(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
		if (mundo == null || Minecraft.getInstance().level != mundo)
			return;
		POSTAS.forEach((p, luz) -> {
			if (livre(p))
				acender(p, luz);
		});
	}

	private static void acender(BlockPos p, int luz) {
		mundo.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, luz).setValue(LightBlock.WATERLOGGED, !mundo.getFluidState(p).isEmpty()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	@SubscribeEvent
	public static void tique(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != mundo) {
			POSTAS.clear();
			mundo = mc.level;
			if (mundo == null) {
				acesa = true;
				tinha = false;
			}
		}
		botao(mc);
		if (mc.player == null || mundo == null || mc.player.tickCount % 2 != 0)
			return;
		Map<BlockPos, Integer> quer = new HashMap<>();
		if (acesa && mc.player.isHolding(Coisas.LANTERNA.get())) {
			Vec3 de = mc.player.getEyePosition(), d = mc.player.getViewVector(1);
			double bate = mundo.clip(new ClipContext(de, de.add(d.scale(22)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getLocation().distanceTo(de);
			for (double[] f : FACHO) {
				boolean fim = f[0] >= bate - 0.6;
				double onde = fim ? Math.max(0.3, bate - 0.6) : f[0];
				BlockPos p = BlockPos.containing(de.add(d.scale(onde)));
				while (fim && onde > 0.6 && !livre(p) && !POSTAS.containsKey(p))     // a porta e fina: volta ate sair do bloco dela
					p = BlockPos.containing(de.add(d.scale(onde -= 0.3)));
				if (livre(p) || POSTAS.containsKey(p))
					quer.merge(p, fim ? 15 : (int) f[1], Math::max);
				if (fim)
					break;
			}
		}
		POSTAS.entrySet().removeIf(a -> {
			if (quer.containsKey(a.getKey()))
				return false;
			if (mundo.getBlockState(a.getKey()).is(Blocks.LIGHT))
				mundo.setBlock(a.getKey(), (mundo.getBlockState(a.getKey()).getValue(LightBlock.WATERLOGGED) ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			return true;
		});
		quer.forEach((p, luz) -> {
			if (luz.equals(POSTAS.put(p, luz)) && mundo.getBlockState(p).is(Blocks.LIGHT))
				return;
			acender(p, luz);
		});
	}
}

package lastsignal.cliente;

import lastsignal.LastSignal;

import org.lwjgl.glfw.GLFW;

import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Segurar C aproxima a vista; a bolinha do mouse aproxima mais ou menos, sem trocar o item da mao. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Zoom {
	static final KeyMapping TECLA = new KeyMapping("key.lastsignal.zoom", GLFW.GLFW_KEY_C, "itemGroup.lastsignal");
	private static final double COMUM = 3, MENOR = 1.3, MAIOR = 12;
	private static double quer = COMUM, vezes = 1;
	private static long antes;

	@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
	static class Registro {
		@SubscribeEvent
		static void teclas(RegisterKeyMappingsEvent event) {
			event.register(TECLA);
		}
	}

	private static boolean usando() {
		Minecraft mc = Minecraft.getInstance();
		return TECLA.isDown() && mc.screen == null && mc.player != null && Cena.foi < 0;
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public static void bolinha(InputEvent.MouseScrollingEvent event) {
		if (!usando())
			return;
		event.setCanceled(true);                                                        // a barra de itens fica como esta
		quer = Mth.clamp(quer * Math.pow(1.2, Mth.clamp(event.getScrollDeltaY(), -3, 3)), MENOR, MAIOR);
	}

	@SubscribeEvent
	public static void lente(ViewportEvent.ComputeFov event) {
		if (!event.usedConfiguredFov())
			return;
		long agora = Util.getMillis();
		double alvo = usando() ? quer : 1, k = 1 - Math.exp(-Math.min(100, agora - antes) / 70.0);      // a mesma pressa em qualquer taxa de quadros
		antes = agora;
		vezes = Cena.foi >= 0 ? 1 : Math.abs(alvo - vezes) < 0.002 ? alvo : vezes + (alvo - vezes) * k;
		if (!usando() && vezes < 1.01)
			quer = COMUM;                                                                // soltou: da proxima vez comeca no tamanho de sempre
		if (vezes != 1)
			event.setFOV(Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(event.getFOV()) / 2) / vezes)));
	}

	/** de perto o mouse anda mais devagar, senao a mira pula */
	@SubscribeEvent
	public static void mouse(CalculatePlayerTurnEvent event) {
		if (vezes > 1)
			event.setMouseSensitivity((event.getMouseSensitivity() * 0.6 + 0.2) / Math.cbrt(vezes) / 0.6 - 0.2 / 0.6);
	}
}

package lastsignal.cliente;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;

import lastsignal.Coisas;
import lastsignal.LastSignal;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** So texto, pequeno e sem caixa: objetivo, seta, falas, aviso do que da para fazer, e a foto aberta. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Tela {
	private static final int VERDE = 0x9BE8A0;
	private static int etapa = -1;
	private static long desde;

	@SubscribeEvent
	public static void camadas(RegisterGuiLayersEvent event) {
		event.registerAboveAll(LastSignal.id("tela"), Tela::desenhar);
	}

	private static void texto(GuiGraphics g, Font f, String t, float x, float y, float tamanho, int cor, float forca) {
		int a = (int) (255 * Mth.clamp(forca, 0, 1));
		if (a < 8)
			return;
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(tamanho, tamanho, 1);
		g.drawString(f, t, -f.width(t) / 2, 0, a << 24 | cor);
		g.pose().popPose();
	}

	private static void desenhar(GuiGraphics g, DeltaTracker d) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen || mc.options.hideGui || !Recebe.chegou || !Nevoa.aqui(mc.level))
			return;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		Font f = mc.font;
		if (Cena.foi >= 0) {
			Cena.faixas(g, d.getGameTimeDeltaPartialTick(false));
			if (Recebe.fim <= 0) {
				fala(g, f);
				RenderSystem.disableBlend();
				return;
			}
		}
		if (Recebe.fim > 0) {                                // a tela de final fica sozinha
			fim(g, f);
			RenderSystem.disableBlend();
			return;
		}
		if (Recebe.foto > 0)
			foto(g, d.getGameTimeDeltaPartialTick(false));
		if (Recebe.FALAS.isEmpty() && Recebe.foto == 0 && Recebe.esconda == 0)
			objetivo(g, mc, f, d.getGameTimeDeltaPartialTick(false));
		if (Recebe.esconda > 0 && Recebe.foto == 0) {                                   // discreto, no canto esquerdo
			String t = I18n.get("lastsignal.esconda");
			texto(g, f, t, 9 + f.width(t) * 0.75F / 2, 12, 0.75F, 0xE8E4D8, 0.62F + 0.13F * Mth.sin(net.minecraft.Util.getMillis() / 420F));
		}
		boolean celular = mc.screen instanceof Celular;                          // com o celular aberto, a conversa aparece nele
		if (!celular || !Celular.fala(Recebe.quem))
			fala(g, f);
		if (!celular)
			mira(g, mc, f);
		if (Recebe.aviso > 0 && !celular)
			contorno(g, f, Component.literal(Recebe.deQuem.equals("loja") ? I18n.get("lastsignal.celular.loja.chegou") : I18n.get("lastsignal.celular.nova", I18n.get("lastsignal.celular.nome." + Recebe.deQuem))).getVisualOrderText(), LADO, g.guiHeight() * 0.40F - 20, 0.9F, 0xFFFFFF, Math.min(1, Recebe.aviso / 20F));
		if (Recebe.estado.etapa() == 31 && !celular)
			estrada(g, mc, f, d.getGameTimeDeltaPartialTick(false));
		if (Recebe.estado.sinal() > 0 && !celular && Recebe.foto == 0)
			detector(g, mc, f, d.getGameTimeDeltaPartialTick(false));
		if (Recebe.foto == 0)
			Celular.noCanto(g);
		if (Recebe.foto == 0 && !celular && mc.player.isHolding(Coisas.LANTERNA.get()))      // em cima do quadradinho da lanterna; forte no comeco, depois discreto
			texto(g, f, I18n.get(Lanterna.acesa ? "lastsignal.lanterna.desligar" : "lastsignal.lanterna.ligar", Lanterna.TECLA.getTranslatedKeyMessage().getString()), Math.max(46, g.guiWidth() / 2F - 108), g.guiHeight() - 34, 0.65F, 0xE8E4D8, Lanterna.dica > 0 || !Lanterna.acesa ? 0.95F : 0.5F);
		if (Recebe.fim > 0)
			fim(g, f);
		RenderSystem.disableBlend();
	}

	private static void fim(GuiGraphics g, Font f) {
		float q = Math.min(1, Math.min(Recebe.dura - Recebe.fim, Recebe.fim) / (Recebe.dura < 400 ? 20F : 40F));
		                                        // ele pegou: a tela continua preta
			g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (255 * Math.min(1, Recebe.fim / 40F)) << 24);
		if (!Recebe.qual.equals("0"))
			texto(g, f, I18n.get("lastsignal.nome"), g.guiWidth() / 2F, g.guiHeight() * 0.34F, 2.2F, 0xE8E4D8, q);
		texto(g, f, I18n.get("lastsignal.fim." + Recebe.qual), g.guiWidth() / 2F, g.guiHeight() * 0.34F + 44, 0.8F, 0xB8B4A8, q);
		texto(g, f, I18n.get("lastsignal.final." + Recebe.qual), g.guiWidth() / 2F, g.guiHeight() * 0.34F + 25, 1.2F, 0xC03028, q);
	}

	private static void objetivo(GuiGraphics g, Minecraft mc, Font f, float parte) {
		var e = Recebe.estado;
		String t = Recebe.passo();
		if (t.isEmpty())
			return;
		if (e.etapa() != etapa) {
			etapa = e.etapa();
			desde = net.minecraft.Util.getMillis();
		}
		float x = g.guiWidth() / 2F, y = 12;
		texto(g, f, t, x, y, 0.8F, VERDE, 0.95F);
		String como = e.liga().isEmpty() ? "lastsignal.como." + e.etapa() : "lastsignal.como.ligacao";
		float falta = 16 - (net.minecraft.Util.getMillis() - desde) / 1000F;            // a dica so fica um pouco
		if (I18n.exists(como) && falta > 0 && !(e.etapa() == -1 && !Coisas.tem(mc.player, Coisas.DETECTOR.get())))
			texto(g, f, I18n.get(como), x, y + 10, 0.65F, 0xC8D0C8, Math.min(1, falta / 2));
	}

	/** triangulo pequeno, virado para la */
	private static void seta(GuiGraphics g, Minecraft mc, float x, float y, double dx, double dz, float parte, int cor) {
		float giro = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - mc.player.getViewYRot(parte);
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().mulPose(Axis.ZP.rotationDegrees(giro));
		for (int i = 0; i < 5; i++)
			g.fill(-i, i - 4, i + 1, i - 3, cor);
		g.pose().popPose();
	}

	/** com o detector na mao, embaixo da mira: para que lado esta o metal, a quantos passos, e quando cavar. Pisca junto com o bipe */
	private static void detector(GuiGraphics g, Minecraft mc, Font f, float parte) {
		var e = Recebe.estado;
		int cor = e.estranho() ? 0xE0605A : VERDE;
		float x = g.guiWidth() / 2F, y = g.guiHeight() / 2F + 20, forca = Recebe.piscou > 0 ? 1 : 0.6F;
		if (e.metal().getY() < 0) {
			texto(g, f, "?", x, y - 6, 0.9F, cor, forca);
			return;
		}
		var olho = mc.player.getEyePosition(parte);
		double dx = e.metal().getX() + 0.5 - olho.x, dz = e.metal().getZ() + 0.5 - olho.z, longe = Math.hypot(dx, dz);
		if (longe < 1.5) {
			texto(g, f, I18n.get(e.estranho() ? "lastsignal.detector.estranho" : "lastsignal.detector.aqui"), x, y - 2, 0.8F, cor, forca);
			return;
		}
		seta(g, mc, x, y, dx, dz, parte, (int) (255 * forca) << 24 | cor);
		texto(g, f, I18n.get("lastsignal.detector.longe", Math.round(longe)), x, y + 8, 0.7F, cor, forca);
	}

	/** na fuga: a seta aponta para a frente na trilha (nao em linha reta), com os metros que faltam ate a estrada */
	private static void estrada(GuiGraphics g, Minecraft mc, Font f, float parte) {
		var eu = mc.player.getPosition(parte);
		var alvo = Recebe.estado.alvo();
		var c = Mapa.caminho(eu.x, eu.z, alvo.getX() + 0.5, alvo.getZ() + 0.5);
		double falta = 0, x = alvo.getX() + 0.5, z = alvo.getZ() + 0.5;
		boolean achou = false;
		for (int i = 1; i < c.size(); i++) {
			double[] a = c.get(i - 1), b = c.get(i);
			double l = Math.hypot(b[0] - a[0], b[1] - a[1]);
			if (!achou && falta + l > 9) {
				double k = (9 - falta) / l;
				x = Mth.lerp(k, a[0], b[0]);
				z = Mth.lerp(k, a[1], b[1]);
				achou = true;
			}
			falta += l;
		}
		float meio = g.guiWidth() / 2F, y = g.guiHeight() / 2F + 26;
		g.pose().pushPose();
		g.pose().translate(meio, y, 0);
		g.pose().scale(1.8F, 1.8F, 1);
		seta(g, mc, 0, 0, x - eu.x, z - eu.z, parte, 0xFF000000 | VERDE);
		g.pose().popPose();
		texto(g, f, I18n.get("lastsignal.estrada", Math.round(falta)), meio, y + 11, 0.8F, VERDE, 0.95F);
	}

	private static final int LADO = 12;

	/** letra com contorno escuro em volta: da para ler em cima de qualquer coisa, sem caixa */
	private static void contorno(GuiGraphics g, Font f, net.minecraft.util.FormattedCharSequence t, float x, float y, float tamanho, int cor, float forca) {
		int a = (int) (255 * Mth.clamp(forca, 0, 1)) << 24;
		if (a >>> 24 < 8)
			return;
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(tamanho, tamanho, 1);
		f.drawInBatch8xOutline(t, 0, 0, a | cor, a | 0x0A0A0C, g.pose().last().pose(), g.bufferSource(), 0xF000F0);
		g.flush();
		g.pose().popPose();
	}

	private static void fala(GuiGraphics g, Font f) {
		if (Recebe.FALAS.isEmpty())
			return;
		String nome = I18n.get("lastsignal.quem." + Recebe.quem) + " ", toda = nome + Recebe.FALAS.get(0), agora = toda.substring(0, Math.min(toda.length(), nome.length() + (int) (Recebe.falando * 1.9)));
		int cor = switch (Recebe.quem) {
			case "m" -> 0xFFE08A;
			case "d" -> 0x9FC8D8;
			case "l" -> 0xD8C49A;
			case "r" -> 0xFF9A8A;
			case "c" -> 0xA8D8A0;
			default -> 0xCDB4FF;
		};
		var escritas = f.split(Component.literal(agora), Math.max(120, (int) (g.guiWidth() * 0.34F)));      // na lateral esquerda, no meio da altura
		for (int i = 0; i < escritas.size(); i++)
			contorno(g, f, escritas.get(i), LADO, g.guiHeight() * 0.40F + i * 12, 1, cor, 1);
	}

	/** o que da para fazer com aquilo que esta na mira */
	private static void mira(GuiGraphics g, Minecraft mc, Font f) {
		int e = Recebe.estado.etapa();
		String o = null;
		if (mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK && Recebe.FALAS.isEmpty()) {
			Block b = mc.level.getBlockState(h.getBlockPos()).getBlock();
			o = b == Coisas.EQUIPAMENTO.get() && (e == 1 || e == 24) ? "pegar" : b == Coisas.ENTREGA.get() && (e == 8 || e == 28) ? "entregar" : b == net.minecraft.world.level.block.Blocks.LECTERN && e >= 17 ? "ler" : e == 16 && h.getBlockPos().getX() == 145 && b instanceof net.minecraft.world.level.block.DoorBlock ? "destrancar" : b == Coisas.PACOTE.get() ? "abrir" : Coisas.retrato(b) >= 0 ? "foto" : null;
		}
		if (e == -1 && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult h && h.getEntity() instanceof lastsignal.Carro && Recebe.FALAS.isEmpty() && !Coisas.tem(mc.player, Coisas.DETECTOR.get()))
			o = "detector";
		if (o == null && !Recebe.estado.liga().isEmpty() && Recebe.FALAS.isEmpty() && mc.player.isHolding(Coisas.CELULAR.get()))
			o = "atender";
		if (o != null)
			texto(g, f, I18n.get("lastsignal.acao." + o), g.guiWidth() / 2F, g.guiHeight() / 2F + 24, 0.75F, 0xFFFFFF, 0.9F);
	}

	private static void foto(GuiGraphics g, float parte) {
		float q = Mth.clamp((Recebe.foto + parte) / 8, 0, 1);
		int h = (int) (g.guiHeight() * 0.72F), w = h * 4 / 3, x = Recebe.FALAS.isEmpty() ? (g.guiWidth() - w) / 2 : g.guiWidth() - w - 14, y = (int) ((g.guiHeight() - h) / 2 + (1 - q) * 40);      // com fala na tela, a foto sai da frente das letras
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (150 * q) << 24);
		g.setColor(1, 1, 1, q);
		g.blit(Celular.imagem(Recebe.qualFoto), x, y, w, h, 0, 0, 1, 1, 1, 1);
		g.setColor(1, 1, 1, 1);
	}
}

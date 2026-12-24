package lastsignal.cliente;

import java.lang.reflect.Field;

import com.mojang.blaze3d.systems.RenderSystem;

import lastsignal.LastSignal;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** A tela inicial: a cabana acesa no meio da mata e ele parado entre os troncos. Quem chega perto com o mouse nao acha mais ninguem. */
public class Capa extends TitleScreen {
	private static final int L = 1920, A = 1080;
	/** onde fica o pedaco da imagem com ele (gerar_capa.py) e onde ficam os olhos */
	private static final int HX = 270, HY = 369, HL = 419, HA = 557;
	private static final float[][] OLHOS = { { 483, 470.2F }, { 493.1F, 470.7F } };
	private static final ResourceLocation FUNDO = imagem("fundo"), HOMEM = imagem("homem"), FRENTE = imagem("frente"), NEVOA = imagem("nevoa"), PT = imagem("titulo_pt"), EN = imagem("titulo_en");
	private static double mx, my, quanto = 1;
	private static long antes, longe;
	private final long abriu;

	public Capa(boolean clareia) {
		super(clareia, new Titulo());
		abriu = clareia ? Util.getMillis() : 0;
	}

	private static ResourceLocation imagem(String n) {
		return LastSignal.id("textures/gui/capa/" + n + ".png");
	}

	@Override
	protected void init() {
		super.init();
		try {                                                                      // sem a frase amarela, que cairia em cima do titulo
			Field f = TitleScreen.class.getDeclaredField("splash");
			f.setAccessible(true);
			f.set(this, null);
		} catch (ReflectiveOperationException | RuntimeException e) {
			// fica com a frase
		}
	}

	@Override
	protected void renderPanorama(GuiGraphics g, float parte) {
		desenhar(g, width, height);
		double claro = abriu == 0 ? 1 : Mth.clamp((Util.getMillis() - abriu) / 1800.0, 0, 1);
		if (claro < 1)
			g.fill(0, 0, width, height, (int) (255 * (1 - claro)) << 24);
	}

	private static void desenhar(GuiGraphics g, int w, int h) {
		var mc = Minecraft.getInstance();
		long agora = Util.getMillis();
		double dt = Math.min(0.1, (agora - antes) / 1000.0), t = agora / 1000.0;
		antes = agora;
		double rx = Mth.clamp(2 * mc.mouseHandler.xpos() / mc.getWindow().getScreenWidth() - 1, -1, 1), ry = Mth.clamp(2 * mc.mouseHandler.ypos() / mc.getWindow().getScreenHeight() - 1, -1, 1);
		mx += (rx - mx) * Math.min(1, dt * 3);
		my += (ry - my) * Math.min(1, dt * 3);
		double e = Math.max((double) w / L, (double) h / A) * 1.10, meio = w / 2.0 - w * 0.044;                     // puxado para a esquerda: ele fica fora dos botoes
		// ele: some quando o mouse encosta e so volta bem depois
		double perto = Math.abs((meio + (HX + HL / 2.0 - L / 2.0) * e) - (rx + 1) / 2 * w) / (HL * e * 0.5);
		boolean emCima = perto < 0.8 && Math.abs((h / 2.0 + (HY + HA / 2.0 - A / 2.0) * e) - (ry + 1) / 2 * h) < HA * e * 0.6;
		if (emCima)
			longe = agora;
		quanto = Mth.clamp(quanto + (emCima ? -dt * 3.5 : agora - longe > 7000 || longe == 0 ? dt * 0.35 : 0), 0, 1);

		g.fill(0, 0, w, h, 0xFF000000);
		g.flush();
		var p = g.pose();
		p.pushPose();
		p.translate(meio - mx * 4 * e, h / 2.0 - my * 3 * e, 0);
		p.scale((float) e, (float) e, 1);
		p.translate(-L / 2.0, -A / 2.0, 0);
		mistura();
		g.blit(FUNDO, 0, 0, L, A, 0, 0, L, A, L, A);
		if (quanto > 0) {
			g.setColor(1, 1, 1, (float) quanto);
			mistura();
			g.blit(HOMEM, HX, HY, HL, HA, 0, 0, HL, HA, HL, HA);
			g.setColor(1, 1, 1, 1);
			g.flush();
			double pisca = t % 7.3;
			if (quanto > 0.6 && !(pisca < 0.13 || pisca > 0.32 && pisca < 0.42))
				for (float[] o : OLHOS) {
					p.pushPose();
					p.translate(o[0], o[1], 0);
					p.scale(0.5F, 0.5F, 1);
					int cor = (int) (235 * (quanto - 0.6) / 0.4) << 24 | 0xF2F2EC;
					g.fill(-4, -2, 4, 2, cor);
					g.fill(-3, -3, 3, 3, cor);
					p.popPose();
				}
			g.flush();
		}
		nevoa(g, t * 9, 470, 520, 0.42F, 2.2F);
		nevoa(g, -t * 15 + 500, 690, 420, 0.38F, 1.6F);
		p.popPose();
		// os troncos de perto andam mais do que o resto
		p.pushPose();
		p.translate(w / 2.0 - mx * 16 * e, h / 2.0 - my * 7 * e, 0);
		p.scale((float) e * 0.985F, (float) e * 0.985F, 1);
		p.translate(-L / 2.0, -A / 2.0, 0);
		mistura();
		g.blit(FRENTE, 0, 0, L, A, 0, 0, L, A, L, A);
		p.popPose();
		g.setColor(1, 1, 1, 1);
		g.fillGradient(0, 0, w, h / 3, 0x90000000, 0);
		g.fillGradient(0, h * 2 / 3, w, h, 0, 0xB0000000);
		g.flush();
	}

	/** o g.fill desliga a transparencia: liga de novo antes de cada imagem */
	private static void mistura() {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
	}

	/** uma faixa de nevoa andando de lado; a imagem emenda nela mesma */
	private static void nevoa(GuiGraphics g, double anda, int y, int alto, float forca, float estica) {
		g.setColor(1, 1, 1, forca);
		mistura();
		g.blit(NEVOA, -60, y, L + 120, alto, (float) (anda / estica % 1024), 0, (int) ((L + 120) / estica), 256, 1024, 256);
		g.setColor(1, 1, 1, 1);
	}

	/** o nome do jogo no lugar do nome do Minecraft; a versao do Minecraft continua escrita no canto */
	private static class Titulo extends LogoRenderer {
		Titulo() {
			super(false);
		}

		@Override
		public void renderLogo(GuiGraphics g, int largura, float forca, int y) {
			var mc = Minecraft.getInstance();
			int alto = Math.min(76, mc.getWindow().getGuiScaledHeight() / 4 + 22), largo = alto * 4;
			RenderSystem.enableBlend();
			g.setColor(1, 1, 1, forca);
			g.blit(mc.getLanguageManager().getSelected().startsWith("pt") ? PT : EN, (largura - largo) / 2, Math.max(2, mc.getWindow().getGuiScaledHeight() / 4 + 24 - alto), largo, alto, 0, 0, 1024, 256, 1024, 256);
			g.setColor(1, 1, 1, 1);
			RenderSystem.disableBlend();
		}
	}

	@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
	public static class Troca {
		private static boolean primeira = true;

		@SubscribeEvent
		public static void abrindo(ScreenEvent.Opening event) {
			if (event.getNewScreen() == null || event.getNewScreen().getClass() != TitleScreen.class)
				return;                                                             // tela ja trocada por outro mod: nao mexe
			event.setNewScreen(new Capa(primeira));
			primeira = false;
		}

		/** as outras telas de fora do mundo: a mesma mata, mais escura para dar para ler */
		@SubscribeEvent
		public static void fundo(ScreenEvent.BackgroundRendered event) {
			if (Minecraft.getInstance().level != null)
				return;
			var tela = event.getScreen();
			desenhar(event.getGuiGraphics(), tela.width, tela.height);
			event.getGuiGraphics().fill(0, 0, tela.width, tela.height, 0xB0040607);
		}
	}
}

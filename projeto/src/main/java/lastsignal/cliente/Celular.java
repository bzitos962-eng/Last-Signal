package lastsignal.cliente;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;

import lastsignal.LastSignal;
import lastsignal.Missao;
import lastsignal.Rede;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * O celular aberto. Tudo e desenhado numa tela de mentira de 360 x 760, que depois encolhe para caber na janela.
 * Cada quadro refaz a lista do que da para tocar (toque), entao desenhar e clicar nunca ficam diferentes.
 */
public class Celular extends Screen {
	private static final int L = 360, A = 760, MOLDURA = 14;
	private static final int FUNDO = 0xFF0C1012, CARTAO = 0xFF171D21, LINHA = 0xFF232B30, TEXTO = 0xFFE8EDF0, FRACO = 0xFF8D99A1, VERDE = 0xFF3FA66B, VERMELHO = 0xFFC8433E, AZUL = 0xFF5C9BD1;
	private static final Style NORMAL = letra("celular"), FORTE = letra("celular_forte"), GRANDE = letra("celular_grande");

	private record Toque(int x, int y, int w, int h, Runnable faz) {
	}

	private final List<Toque> toques = new ArrayList<>();
	private String app = "";
	private String dentro = "";
	private String foto = "";
	private static float zoom = 1.5F;
	/** o celular pequeno, com o mapa, no canto da tela */
	private static boolean canto;
	private static Celular mini;
	/** arrastou o mapa: o ponto do mundo que esta no meio dele; sem arrastar, o meio e a pessoa */
	private boolean solto;
	private double olhaX, olhaZ;
	/** a parte da mata que a historia usa: o mapa nao sai dela */
	private static final int OESTE = -200, LESTE = 214, NORTE = -188, SUL = 192;
	private float rola, maximo, aberto, antes, escala;
	private int esquerda, topo, discando, chamada;
	private double mx, my;
	private boolean noFim;

	public Celular() {
		super(Component.translatable("item.lastsignal.celular"));
	}

	public static void abrir() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen == null) {
			mc.setScreen(new Celular());
			Recebe.tocar("clique", 0.9F, 0.35F);
		}
	}

	/** para as fotos automaticas: abre direto num aplicativo */
	public static void mostrar(String app, String dentro) {
		Celular c = new Celular();
		c.app = app;
		c.dentro = dentro;
		c.noFim = app.equals("mensagens");
		Minecraft.getInstance().setScreen(c);
	}

	private static Style letra(String nome) {
		return Style.EMPTY.withFont(LastSignal.id(nome));
	}

	private static String t(String o, Object... v) {
		return I18n.get("lastsignal.celular." + o, v);
	}

	static ResourceLocation imagem(String nome) {
		return LastSignal.id("textures/gui/" + (nome.equals("foto_1991") ? "" : "celular/") + nome + ".png");
	}

	static void pedir(String o) {
		PacketDistributor.sendToServer(new Rede.Pedido(o));
	}

	private static boolean falando() {
		return !Recebe.FALAS.isEmpty() && fala(Recebe.quem);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int x, int y, float parte) {
	}

	@Override
	public void tick() {
		antes = aberto;
		aberto = Math.min(1, aberto + 0.17F);
		chamada = falando() ? chamada + 1 : 0;
		if (discando > 0)
			discando++;
		if (!Recebe.estado.liga().isEmpty() || falando())
			discando = 0;
		else if (discando > 0 && discando < 130 && discando % 60 == 8)
			Recebe.tocar("chamando", 1, 0.35F);
		if (minecraft.player == null || !minecraft.player.isAlive())
			onClose();
	}

	// ------------------------------------------------------------ pecas
	private static void redondo(GuiGraphics g, int x, int y, int w, int h, int r, int cor) {
		r = Math.min(r, Math.min(w, h) / 2);
		g.fill(x + r, y, x + w - r, y + h, cor);
		g.fill(x, y + r, x + r, y + h - r, cor);
		g.fill(x + w - r, y + r, x + w, y + h - r, cor);
		RenderSystem.enableBlend();
		g.setColor((cor >> 16 & 255) / 255F, (cor >> 8 & 255) / 255F, (cor & 255) / 255F, (cor >>> 24) / 255F);
		ResourceLocation c = imagem("circulo");
		g.blit(c, x, y, r, r, 0, 0, 32, 32, 64, 64);
		g.blit(c, x + w - r, y, r, r, 32, 0, 32, 32, 64, 64);
		g.blit(c, x, y + h - r, r, r, 0, 32, 32, 32, 64, 64);
		g.blit(c, x + w - r, y + h - r, r, r, 32, 32, 32, 32, 64, 64);
		g.setColor(1, 1, 1, 1);
	}

	private static void figura(GuiGraphics g, String nome, int x, int y, int w, int h) {
		RenderSystem.enableBlend();
		g.blit(imagem(nome), x, y, w, h, 0, 0, 1, 1, 1, 1);
	}

	/** y = linha de baixo das letras; onde: 0 esquerda, 1 meio, 2 direita */
	private void escrever(GuiGraphics g, FormattedCharSequence o, float x, float y, float k, int cor, int onde) {
		g.pose().pushPose();
		g.pose().translate(x - font.width(o) * k * onde / 2, y - 7 * k, 0);
		g.pose().scale(k, k, 1);
		g.drawString(font, o, 0, 0, cor, false);
		g.pose().popPose();
	}

	private void escrever(GuiGraphics g, String o, Style s, float x, float y, float k, int cor, int onde) {
		escrever(g, FormattedCharSequence.forward(o, s), x, y, k, cor, onde);
	}

	private List<FormattedCharSequence> linhas(String o, Style s, float largura, float k) {
		return font.split(Component.literal(o).withStyle(s), (int) (largura / k));
	}

	/** corta com reticencias o que nao cabe */
	private String curto(String o, Style s, float largura, float k) {
		if (font.width(FormattedCharSequence.forward(o, s)) * k <= largura)
			return o;
		while (o.length() > 1 && font.width(FormattedCharSequence.forward(o + "…", s)) * k > largura)
			o = o.substring(0, o.length() - 1);
		return o.stripTrailing() + "…";
	}

	private void toque(int x, int y, int w, int h, Runnable faz) {
		toques.add(new Toque(x, y, w, h, faz));
	}

	private boolean em(int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void ir(String app, String dentro) {
		this.app = app;
		this.dentro = dentro;
		rola = 0;
		solto = false;
		noFim = app.equals("mensagens") && !dentro.isEmpty();
	}

	private void rosto(GuiGraphics g, String de, int x, int y, int d) {
		int cor = switch (de) {
			case "m" -> 0xFF6E5A33;
			case "mae" -> 0xFF7A4660;
			default -> 0xFF343C42;
		};
		redondo(g, x, y, d, d, d / 2, cor);
		escrever(g, de.equals("d") ? "?" : t("nome." + de).replace("Sr. ", "").replace("Mr. ", "").substring(0, 1), FORTE, x + d / 2F, y + d * 0.66F, d / 32F, 0xFFF2F2EE, 1);
	}

	private void recortar(GuiGraphics g, int y0, int y1) {
		float s = escala;
		g.enableScissor((int) Math.floor(esquerda + MOLDURA * s), (int) Math.floor(topo + (MOLDURA + y0) * s), (int) Math.ceil(esquerda + (MOLDURA + L) * s), (int) Math.ceil(topo + (MOLDURA + y1) * s));
	}

	// ------------------------------------------------------------ desenho
	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float parte) {
		float q = Mth.lerp(minecraft.getTimer().getGameTimeDeltaPartialTick(false), antes, aberto);
		q = 1 - (1 - q) * (1 - q) * (1 - q);
		g.fill(0, 0, width, height, (int) (110 * q) << 24);
		escala = height * 0.94F / (A + MOLDURA * 2);
		esquerda = (int) ((width - (L + MOLDURA * 2) * escala) / 2);
		topo = (int) (height * 0.03F + (1 - q) * height);
		mx = (mouseX - esquerda) / escala - MOLDURA;
		my = (mouseY - topo) / escala - MOLDURA;
		toques.clear();
		boolean liso = NeoForgeRenderTypes.enableTextTextureLinearFiltering;
		NeoForgeRenderTypes.enableTextTextureLinearFiltering = true;
		g.pose().pushPose();
		g.pose().translate(esquerda, topo, 0);
		g.pose().scale(escala, escala, 1);
		g.pose().translate(MOLDURA, MOLDURA, 0);
		recortar(g, 0, A);
		if (!Recebe.estado.liga().isEmpty())
			tocando(g);
		else if (falando())
			conversa(g);
		else if (discando > 0)
			discar(g);
		else {
			switch (app) {
				case "mensagens" -> mensagens(g);
				case "email" -> emails(g);
				case "fotos" -> fotos(g);
				case "telefone" -> telefone(g);
				case "banco" -> banco(g);
				case "notas" -> notas(g);
				case "mapa" -> mapa(g);
				case "loja" -> loja(g);
				default -> inicio(g);
			}
		}
		barra(g);
		g.disableScissor();
		figura(g, "aparelho", -MOLDURA, -MOLDURA, L + MOLDURA * 2, A + MOLDURA * 2);
		g.pose().popPose();
		if (!foto.isEmpty())
			fotoGrande(g);
		NeoForgeRenderTypes.enableTextTextureLinearFiltering = liso;
	}

	private static String hora() {
		long h = (Minecraft.getInstance().level.getDayTime() + 6000) % 24000;
		return String.format("%02d:%02d", h / 1000, h % 1000 * 60 / 1000);
	}

	/** hora, sinal fraco e bateria; embaixo, o risco de voltar para o inicio */
	private void barra(GuiGraphics g) {
		escrever(g, hora(), FORTE, 26, 25, 0.95F, TEXTO, 0);
		int barras = Recebe.estado.liga().isEmpty() && !falando() ? 1 : 2;
		for (int i = 0; i < 4; i++)
			g.fill(270 + i * 6, 24 - 4 - i * 3, 274 + i * 6, 24, i < barras ? TEXTO : 0x50FFFFFF);
		int carga = new int[] { 71, 98, 97, 96 }[dia()] - (Recebe.estado.etapa() - new int[] { 0, 10, 14, 21 }[dia()]) * new int[] { 6, 7, 8, 9 }[dia()];
		redondo(g, 304, 12, 28, 13, 4, 0x60FFFFFF);
		redondo(g, 306, 14, Math.max(4, 24 * carga / 100), 9, 2, carga < 25 ? VERMELHO : TEXTO);
		g.fill(333, 16, 335, 21, 0x60FFFFFF);
		if (!app.isEmpty() && Recebe.estado.liga().isEmpty() && !falando() && discando == 0) {
			redondo(g, L / 2 - 55, A - 12, 110, 4, 2, 0xB0FFFFFF);
			toque(L / 2 - 80, A - 26, 160, 26, () -> ir("", ""));
		}
	}

	private void inicio(GuiGraphics g) {
		figura(g, "fundo", 0, 0, L, A);
		escrever(g, hora(), GRANDE, L / 2F, 132, 4.4F, 0xFFF4F7F8, 1);
		escrever(g, t(dia() == 0 ? "data" : "data" + (dia() + 1)), NORMAL, L / 2F, 160, 1.1F, 0xD0E8EDF0, 1);
		String[] apps = { "mapa", "telefone", "mensagens", "email", "fotos", "banco", "loja", "notas" };
		int y = 214;                                                                // o que chegou e ainda nao foi lido
		for (String de : Conteudo.PESSOAS) {
			var c = Conteudo.conversa(de).stream().filter(m -> !m.minha()).toList();
			if (Conteudo.novas(de) == 0 || y > 340)
				continue;
			var m = c.get(c.size() - 1);
			redondo(g, 18, y, L - 36, 62, 16, em(18, y, L - 36, 62) ? 0xC0303A40 : 0xA01C2327);
			rosto(g, de, 30, y + 13, 36);
			escrever(g, t("nome." + de), FORTE, 78, y + 27, 0.95F, TEXTO, 0);
			escrever(g, m.hora(), NORMAL, L - 32, y + 27, 0.8F, FRACO, 2);
			escrever(g, curto(m.foto().isEmpty() ? t("msg." + m.n()) : t("imagem"), NORMAL, 246, 0.9F), NORMAL, 78, y + 47, 0.9F, 0xFFC3CCD1, 0);
			toque(18, y, L - 36, 62, () -> ir("mensagens", de));
			y += 70;
		}
		for (int i = 0; i < apps.length; i++) {
			int x = 22 + i % 4 * 84, z = 496 + i / 4 * 112;
			String a = apps[i];
			boolean sobre = em(x - 8, z - 6, 80, 98);
			int cresce = sobre ? 3 : 0;
			figura(g, "app_" + a, x - cresce, z - cresce, 64 + cresce * 2, 64 + cresce * 2);
			escrever(g, t("app." + a), NORMAL, x + 32, z + 84, 0.88F, 0xFFF0F3F5, 1);
			int n = a.equals("mensagens") ? Conteudo.novas("") : a.equals("email") ? Conteudo.emailsNovos() : 0;
			if (n > 0) {
				redondo(g, x + 47, z - 7, 26, 26, 13, VERMELHO);
				escrever(g, String.valueOf(n), FORTE, x + 60, z + 11, 0.95F, 0xFFFFFFFF, 1);
			}
			toque(x - 8, z - 6, 80, 98, () -> ir(a, ""));
		}
	}

	/** titulo de cima com a seta de voltar */
	private void titulo(GuiGraphics g, String o, Runnable volta) {
		g.fill(0, 0, L, 88, FUNDO);
		escrever(g, "‹", GRANDE, 26, 73, 2.1F, em(8, 42, 44, 42) ? 0xFFFFFFFF : AZUL, 1);
		toque(6, 40, 48, 46, volta);
		escrever(g, curto(o, FORTE, 270, 1.4F), FORTE, 56, 71, 1.4F, TEXTO, 0);
		g.fill(0, 88, L, 89, LINHA);
	}

	/** area que rola; devolve onde comeca a desenhar */
	private int lista(GuiGraphics g, int y0, int y1) {
		g.fill(0, y0, L, y1, FUNDO);
		recortar(g, y0, y1);
		return y0 - (int) rola;
	}

	private void fimDaLista(GuiGraphics g, int comeco, int y0, int y1, int fim) {
		g.disableScissor();
		maximo = Math.max(0, fim - comeco - (y1 - y0));
		if (noFim) {
			rola = maximo;
			noFim = false;
		}
		rola = Mth.clamp(rola, 0, maximo);
		if (maximo > 0) {
			int tam = (int) ((y1 - y0) * (y1 - y0) / (maximo + y1 - y0)), p = (int) ((y1 - y0 - tam) * rola / maximo);
			redondo(g, L - 6, y0 + p, 3, tam, 1, 0x50FFFFFF);
		}
	}

	/** so vale tocar no que esta aparecendo dentro da area que rola */
	private void toqueNaLista(int x, int y, int w, int h, int y0, int y1, Runnable faz) {
		int a = Math.max(y, y0), b = Math.min(y + h, y1);
		if (b > a)
			toque(x, a, w, b - a, faz);
	}

	private void mensagens(GuiGraphics g) {
		if (dentro.isEmpty()) {
			int c = lista(g, 89, A), y = c;
			for (String de : Conteudo.PESSOAS) {
				var todas = Conteudo.conversa(de);
				if (todas.isEmpty())
					continue;
				var m = todas.get(todas.size() - 1);
				int novas = Conteudo.novas(de);
				if (em(0, y, L, 82))
					g.fill(0, y, L, y + 82, CARTAO);
				rosto(g, de, 16, y + 16, 50);
				escrever(g, t("nome." + de), FORTE, 80, y + 36, 1.1F, TEXTO, 0);
				escrever(g, m.hora(), NORMAL, L - 18, y + 35, 0.85F, novas > 0 ? AZUL : FRACO, 2);
				escrever(g, curto((m.minha() ? t("eu") + " " : "") + (m.foto().isEmpty() ? t("msg." + m.n()) : t("imagem")), NORMAL, novas > 0 ? 216 : 258, 0.98F), NORMAL, 80, y + 58, 0.98F, novas > 0 ? 0xFFD5DDE2 : FRACO, 0);
				if (novas > 0) {
					redondo(g, L - 40, y + 43, 22, 22, 11, AZUL);
					escrever(g, String.valueOf(novas), FORTE, L - 29, y + 59, 0.85F, 0xFFFFFFFF, 1);
				}
				g.fill(80, y + 82, L, y + 83, LINHA);
				toque(0, y, L, 82, () -> ir("mensagens", de));
				y += 83;
			}
			fimDaLista(g, c, 89, A, y);
			titulo(g, t("app.mensagens"), () -> ir("", ""));
			return;
		}
		int fim = A - 66, c = lista(g, 89, fim), y = c + 16;
		var todas = Conteudo.conversa(dentro);
		long abriu = 0;
		String hora = "";
		for (var m : todas) {
			if (!m.minha() && !Conteudo.lida(m.n()))
				abriu |= 1L << m.n();
			if (!m.hora().equals(hora)) {
				hora = m.hora();
				escrever(g, hora, NORMAL, L / 2F, y + 14, 0.8F, FRACO, 1);
				y += 26;
			}
			if (!m.foto().isEmpty()) {
				figura(g, m.foto(), 14, y, 244, 183);
				toqueNaLista(14, y, 244, 183, 89, fim, () -> foto = m.foto());
				y += 191;
				continue;
			}
			var l = linhas(t("msg." + m.n()), NORMAL, 238, 1.05F);
			int w = 0;
			for (var o : l)
				w = Math.max(w, (int) (font.width(o) * 1.05F) + 26);
			int h = l.size() * 20 + 16, x = m.minha() ? L - 14 - w : 14;
			redondo(g, x, y, w, h, 16, m.minha() ? 0xFF24543C : 0xFF20282D);
			for (int i = 0; i < l.size(); i++)
				escrever(g, l.get(i), x + 13, y + 23 + i * 20, 1.05F, TEXTO, 0);
			y += h + 8;
		}
		if (abriu != 0 && minecraft.player.tickCount % 5 == 0)
			pedir("leu:" + abriu);
		fimDaLista(g, c, 89, fim, y + 8);
		g.fill(0, fim, L, A, FUNDO);
		redondo(g, 14, fim + 6, L - 28, 36, 18, CARTAO);
		escrever(g, t("escrever"), NORMAL, 32, fim + 29, 0.95F, 0xFF66727A, 0);
		titulo(g, t("nome." + dentro), () -> ir("mensagens", ""));
	}

	private void emails(GuiGraphics g) {
		var todos = Conteudo.emails();
		if (dentro.isEmpty()) {
			int c = lista(g, 89, A), y = c;
			for (var e : todos) {
				boolean nova = !Conteudo.lida(e.n());
				if (em(0, y, L, 96))
					g.fill(0, y, L, y + 96, CARTAO);
				if (nova)
					redondo(g, 9, y + 24, 8, 8, 4, AZUL);
				escrever(g, curto(t("email." + e.n() + ".de"), nova ? FORTE : NORMAL, 250, 1.05F), nova ? FORTE : NORMAL, 24, y + 33, 1.05F, TEXTO, 0);
				escrever(g, e.hora(), NORMAL, L - 18, y + 32, 0.82F, FRACO, 2);
				escrever(g, curto(t("email." + e.n() + ".assunto"), nova ? FORTE : NORMAL, 308, 0.98F), nova ? FORTE : NORMAL, 24, y + 55, 0.98F, nova ? 0xFFD5DDE2 : 0xFFB3BEC5, 0);
				escrever(g, curto(t("email." + e.n() + ".texto").replace('\n', ' '), NORMAL, 308, 0.92F), NORMAL, 24, y + 76, 0.92F, FRACO, 0);
				g.fill(24, y + 95, L, y + 96, LINHA);
				toqueNaLista(0, y, L, 96, 89, A - 26, () -> ir("email", String.valueOf(e.n())));
				y += 96;
			}
			fimDaLista(g, c, 89, A, y + 30);
			titulo(g, t("app.email"), () -> ir("", ""));
			return;
		}
		int n = Integer.parseInt(dentro), c = lista(g, 89, A), y = c + 34;
		var e = todos.stream().filter(o -> o.n() == n).findFirst().orElse(null);
		if (e == null) {
			ir("email", "");
			return;
		}
		if (!Conteudo.lida(n) && minecraft.player.tickCount % 5 == 0)
			pedir("leu:" + (1L << n));
		for (var o : linhas(t("email." + n + ".assunto"), FORTE, L - 44, 1.35F)) {
			escrever(g, o, 22, y, 1.35F, TEXTO, 0);
			y += 25;
		}
		escrever(g, t("email." + n + ".de"), FORTE, 22, y + 4, 0.95F, AZUL, 0);
		escrever(g, e.hora(), NORMAL, L - 22, y + 4, 0.85F, FRACO, 2);
		y += 20;
		g.fill(22, y, L - 22, y + 1, LINHA);
		y += 28;
		for (String p : t("email." + n + ".texto").split("\n")) {
			for (var o : linhas(p, NORMAL, L - 44, 1.05F)) {
				escrever(g, o, 22, y, 1.05F, 0xFFD3DBE0, 0);
				y += 21;
			}
			y += 9;
		}
		for (String f : e.fotos()) {
			figura(g, f, 22, y, L - 44, (L - 44) * 3 / 4);
			toqueNaLista(22, y, L - 44, (L - 44) * 3 / 4, 89, A - 26, () -> foto = f);
			y += (L - 44) * 3 / 4 + 12;
		}
		fimDaLista(g, c, 89, A, y + 30);
		titulo(g, t("app.email"), () -> ir("email", ""));
	}

	private void fotos(GuiGraphics g) {
		int c = lista(g, 89, A), y = c + 14;
		for (var f : Conteudo.fotos()) {
			if (Recebe.estado.etapa() < f.etapa())
				continue;
			if (em(14, y, L - 28, 278))
				redondo(g, 8, y - 6, L - 16, 284, 12, CARTAO);
			figura(g, f.nome(), 14, y, L - 28, 249);
			escrever(g, t(f.nome()), NORMAL, 16, y + 267, 0.92F, FRACO, 0);
			toqueNaLista(14, y, L - 28, 278, 89, A - 26, () -> foto = f.nome());
			y += 290;
		}
		fimDaLista(g, c, 89, A, y + 20);
		titulo(g, t("app.fotos"), () -> ir("", ""));
	}

	private void telefone(GuiGraphics g) {
		int c = lista(g, 89, A), y = c + 8;
		for (var l : Conteudo.LIGACOES) {
			if (Recebe.estado.etapa() < l.etapa())
				continue;
			if (em(0, y, L, 72))
				g.fill(0, y, L, y + 72, CARTAO);
			rosto(g, l.de(), 16, y + 14, 44);
			escrever(g, t("nome." + l.de()), FORTE, 74, y + 34, 1.08F, TEXTO, 0);
			escrever(g, t(l.de().equals("mae") ? "feita" : "recebida"), NORMAL, 74, y + 54, 0.88F, FRACO, 0);
			escrever(g, l.hora(), NORMAL, L - 20, y + 42, 0.88F, FRACO, 2);
			g.fill(74, y + 71, L, y + 72, LINHA);
			toqueNaLista(0, y, L, 72, 89, A - 26, () -> {
				dentro = l.de();
				discando = 1;
			});
			y += 72;
		}
		fimDaLista(g, c, 89, A, y + 30);
		titulo(g, t("app.telefone"), () -> ir("", ""));
	}

	private void banco(GuiGraphics g) {
		g.fill(0, 0, L, A, FUNDO);
		int c = Recebe.estado.creditos();
		redondo(g, 16, 108, L - 32, 164, 18, 0xFF1E3A48);
		escrever(g, t("saldo"), NORMAL, 36, 142, 0.98F, 0xFFA9C3CF, 0);
		escrever(g, "R$ " + mil(c), GRANDE, 36, 196, 3.0F, 0xFFFFFFFF, 0);
		escrever(g, t("meta"), NORMAL, 36, 228, 0.9F, 0xFFA9C3CF, 0);                     // para que serve esse dinheiro todo
		escrever(g, "R$ " + mil(Missao.CIRURGIA), NORMAL, L - 36, 228, 0.9F, 0xFFA9C3CF, 2);
		redondo(g, 36, 240, L - 72, 10, 5, 0xFF132731);
		if (c > 0)
			redondo(g, 36, 240, Math.max(10, (L - 72) * Math.min(c, Missao.CIRURGIA) / Missao.CIRURGIA), 10, 5, 0xFF6FCF97);
		escrever(g, t("extrato"), FORTE, 20, 308, 1.1F, TEXTO, 0);
		int y = 342;                                                                // o mais novo em cima
		var e = Recebe.estado;
		for (int i = 0; i < Missao.PRECOS.length; i++)
			if ((e.compras() >> i & 1) == 1)
				y = lancamento(g, y, t("compra"), t("loja." + i), "- " + mil(Missao.PRECOS[i]), 0xFFE08A80);
		if (e.etapa() == 29)
			y = lancamento(g, y, t("deposito"), t("deposito_de"), "+ " + mil(Missao.FORTUNA), 0xFF6FCF97);
		for (int quando : new int[] { 26, 20, 13, 9 })                                   // um deposito por trabalho
			if (e.etapa() >= quando)
				y = lancamento(g, y, t("deposito"), t("deposito_de"), "+ " + mil(Missao.PAGA), 0xFF6FCF97);
		if (y == 342)
			escrever(g, t("sem_extrato"), NORMAL, 20, 338, 0.98F, FRACO, 0);
		maximo = rola = 0;
		titulo(g, t("app.banco"), () -> ir("", ""));
	}

	private int lancamento(GuiGraphics g, int y, String o, String de, String valor, int cor) {
		escrever(g, o, FORTE, 20, y, 1.0F, TEXTO, 0);
		escrever(g, de, NORMAL, 20, y + 20, 0.88F, FRACO, 0);
		escrever(g, valor, FORTE, L - 20, y + 8, 1.1F, cor, 2);
		g.fill(20, y + 36, L - 20, y + 37, LINHA);
		return y + 58;
	}

	/** 100000 = 100.000 (ou 100,000 em ingles) */
	private static String mil(int n) {
		return String.format(java.util.Locale.ROOT, "%,d", n).replace(",", net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected().startsWith("pt") ? "." : ",");
	}

	/** compras: paga com os creditos do banco, e a caixa chega na varanda */
	private void loja(GuiGraphics g) {
		g.fill(0, 0, L, A, FUNDO);
		var e = Recebe.estado;
		escrever(g, t("saldo") + ": " + "R$ " + mil(e.creditos()), NORMAL, 20, 122, 1.0F, 0xFFB3BEC5, 0);
		int y = 140;
		for (int i = 0; i < Missao.PRECOS.length; i++) {
			int n = i, preco = Missao.PRECOS[i];
			boolean naMao = net.minecraft.client.Minecraft.getInstance().player != null && lastsignal.Coisas.tem(net.minecraft.client.Minecraft.getInstance().player, Missao.produto(i)), tem = naMao || (e.compras() >> i & 1) == 1, pode = !tem && preco > 0 && e.creditos() >= preco && e.entrega() == 0;
			var texto = linhas(t("loja." + i + ".texto"), NORMAL, L - 64, 0.96F);
			int alto = 118 + texto.size() * 20 + 62;
			redondo(g, 16, y, L - 32, alto, 16, CARTAO);
			redondo(g, 32, y + 16, 80, 80, 12, 0xFFA9B4B8);
			g.pose().pushPose();
			g.pose().translate(40, y + 24, 0);
			g.pose().scale(4, 4, 1);
			g.renderItem(new net.minecraft.world.item.ItemStack(Missao.produto(i)), 0, 0);
			g.pose().popPose();
			int z = y + 44;
			for (var o : linhas(t("loja." + i), FORTE, L - 160, 1.1F)) {
				escrever(g, o, 126, z, 1.1F, TEXTO, 0);
				z += 22;
			}
			escrever(g, naMao ? "" : preco == 0 ? t("loja.breve") : "R$ " + mil(preco), NORMAL, 126, z + 2, 0.98F, preco == 0 ? FRACO : 0xFF6FCF97, 0);
			z = y + 124;
			for (var o : texto) {
				escrever(g, o, 32, z, 0.96F, 0xFFB3BEC5, 0);
				z += 20;
			}
			String b = tem ? t(naMao ? "loja.comprado" : e.entrega() == 1 ? "loja.caminho" : e.entrega() == 2 ? "loja.varanda" : "loja.comprado") : preco == 0 ? t("loja.indisponivel") : e.creditos() < preco ? t("loja.falta", mil(preco - e.creditos())) : t("loja.comprar");
			int by = y + alto - 54;
			redondo(g, 32, by, L - 64, 38, 12, pode ? em(32, by, L - 64, 38) ? 0xFF4BBB7B : VERDE : 0xFF2A3338);
			escrever(g, b, FORTE, L / 2F, by + 24, 1.0F, pode ? 0xFFFFFFFF : FRACO, 1);
			if (pode)
				toque(32, by, L - 64, 38, () -> pedir("compra:" + n));
			y += alto + 16;
		}
		maximo = rola = 0;
		titulo(g, t("app.loja"), () -> ir("", ""));
	}

	/** GPS: quem joga no meio, as trilhas, os lugares e a linha azul ate onde tem que ir. A roda do mouse aproxima */
	private void mapa(GuiGraphics g) {
		var e = Recebe.estado;
		int y1 = A - 132;
		boolean vai = e.alvo().getY() >= 0;
		double falta = terreno(g, 89, y1, 1);
		if (solto) {
			String c = t("mapa.voce");
			int cw = (int) (font.width(FormattedCharSequence.forward(c, FORTE)) * 0.95F) + 28;
			redondo(g, L - 12 - cw, y1 - 46, cw, 34, 17, em(L - 12 - cw, y1 - 46, cw, 34) ? 0xFF4F9BEA : 0xFF2F86E0);
			escrever(g, c, FORTE, L - 12 - cw / 2F, y1 - 24, 0.95F, 0xFFFFFFFF, 1);
			toque(L - 12 - cw, y1 - 46, cw, 34, () -> solto = false);
		}
		String b = t(canto ? "mapa.tirar" : "mapa.canto");
		int w = (int) (font.width(FormattedCharSequence.forward(b, FORTE)) * 0.95F) + 28, x = L - 12 - w;
		redondo(g, x, 101, w, 34, 17, em(x, 101, w, 34) ? 0xFF4BBB7B : VERDE);
		escrever(g, b, FORTE, x + w / 2F, 123, 0.95F, 0xFFFFFFFF, 1);
		toque(x, 101, w, 34, () -> {
			canto = !canto;
			if (canto)
				onClose();
		});
		g.fill(0, y1, L, A, FUNDO);
		g.fill(0, y1, L, y1 + 1, LINHA);
		if (vai) {
			escrever(g, destino(), FORTE, 20, y1 + 34, 1.25F, TEXTO, 0);
			escrever(g, t("mapa.falta", Math.round(falta)), FORTE, L - 20, y1 + 34, 1.15F, 0xFF4FA3F2, 2);
		} else
			escrever(g, t("mapa.nada"), FORTE, 20, y1 + 34, 1.15F, TEXTO, 0);
		String passo = Recebe.passo();
		int y = y1 + 60;
		for (var o : linhas(passo, NORMAL, L - 40, 1)) {
			escrever(g, o, 20, y, 1, 0xFFB3BEC5, 0);
			y += 20;
		}
		maximo = rola = 0;
		titulo(g, t("app.mapa"), () -> ir("", ""));
	}

	private static boolean este(Mapa.Lugar l) {
		var a = Recebe.estado.alvo();
		return a.getY() >= 0 && Math.hypot(l.x() - a.getX(), l.z() - a.getZ()) < 24;
	}

	private static String destino() {
		return Mapa.LUGARES.stream().filter(Celular::este).findFirst().map(l -> t("mapa." + l.nome())).orElse("");
	}

	/** o celular pequeno no canto de cima, com o mapa andando junto; so com o celular no inventario. Na fuga ele aparece sempre, sozinho */
	static void noCanto(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		boolean foge = Recebe.estado.etapa() == 31 || Recebe.estado.etapa() == -1;                 // na fuga e na chegada o mapa fica no canto sozinho
		if (!canto && !foge || mc.screen instanceof Celular || !foge && !mc.player.getInventory().contains(new net.minecraft.world.item.ItemStack(lastsignal.Coisas.CELULAR.get())))
			return;
		if (mini == null)
			mini = new Celular();
		if (mini.minecraft == null || mini.width != g.guiWidth() || mini.height != g.guiHeight())
			mini.init(mc, g.guiWidth(), g.guiHeight());
		mini.pequeno(g);
	}

	private void pequeno(GuiGraphics g) {
		int alto = 470, base = alto - 62;
		escala = height * 0.42F / (alto + MOLDURA * 2);
		esquerda = (int) (width - (L + MOLDURA * 2) * escala - 6);
		topo = 6;
		mx = my = -999;
		toques.clear();
		boolean liso = NeoForgeRenderTypes.enableTextTextureLinearFiltering;
		NeoForgeRenderTypes.enableTextTextureLinearFiltering = true;
		g.pose().pushPose();
		g.pose().translate(esquerda, topo, 0);
		g.pose().scale(escala, escala, 1);
		g.pose().translate(MOLDURA, MOLDURA, 0);
		redondo(g, -MOLDURA, -MOLDURA, L + MOLDURA * 2, alto + MOLDURA * 2, 40, 0xFF3A3C40);
		redondo(g, -MOLDURA + 3, -MOLDURA + 3, L + MOLDURA * 2 - 6, alto + MOLDURA * 2 - 6, 38, 0xFF060607);
		double falta = terreno(g, 14, base, 1.75F);
		g.fill(0, base, L, alto - 14, FUNDO);
		if (Recebe.estado.alvo().getY() >= 0) {
			escrever(g, destino(), FORTE, 14, base + 33, 1.75F, TEXTO, 0);
			escrever(g, t("mapa.falta", Math.round(falta)), FORTE, L - 14, base + 33, 1.75F, 0xFF4FA3F2, 2);
		} else
			escrever(g, t("mapa.nada"), FORTE, L / 2F, base + 33, 1.45F, FRACO, 1);
		g.pose().popPose();
		NeoForgeRenderTypes.enableTextTextureLinearFiltering = liso;
	}

	/** o desenho do mapa entre y0 e y1; k = tamanho das letras e dos pontos. Devolve quantos metros faltam */
	private double terreno(GuiGraphics g, int y0, int y1, float k) {
		var e = Recebe.estado;
		var eu = minecraft.player.getPosition(minecraft.getTimer().getGameTimeDeltaPartialTick(false));
		int meioX = L / 2, meioY = (y0 + y1) / 2;
		if (!solto) {
			olhaX = eu.x;
			olhaZ = eu.z;
		}
		olhaX = cabe(olhaX, L / 2F / zoom, OESTE, LESTE);
		olhaZ = cabe(olhaZ, (y1 - y0) / 2F / zoom, NORTE, SUL);
		boolean vai = e.alvo().getY() >= 0;
		lista(g, y0, y1);
		g.fill(0, y0, L, y1, Mapa.LONGE);
		g.pose().pushPose();
		g.pose().translate(meioX, meioY, 0);
		g.pose().scale(zoom, zoom, 1);
		g.pose().translate(-olhaX, -olhaZ, 0);
		var chao = Mapa.desenho();
		if (chao != null)
			g.blit(chao, -Mapa.MEIO, -Mapa.MEIO, Mapa.MEIO * 2, Mapa.MEIO * 2, 0, 0, 1, 1, 1, 1);
		double falta = 0;
		if (vai) {
			var r = Mapa.caminho(eu.x, eu.z, e.alvo().getX() + 0.5, e.alvo().getZ() + 0.5);
			for (int i = 1; i < r.size(); i++) {
				double dx = r.get(i)[0] - r.get(i - 1)[0], dz = r.get(i)[1] - r.get(i - 1)[1], c = Math.hypot(dx, dz);
				falta += c;
				g.pose().pushPose();
				g.pose().translate(r.get(i - 1)[0], r.get(i - 1)[1], 0);
				g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(dz, dx)));
				g.pose().scale(1 / zoom, 1 / zoom, 1);
				g.fill(-2, -2, (int) (c * zoom) + 2, 2, 0xFF4FA3F2);
				g.pose().popPose();
			}
		}
		g.pose().popPose();
		for (var l : Mapa.LUGARES) {
			boolean aberto = e.etapa() >= l.etapa(), este = este(l);
			int x = Mth.clamp((int) (meioX + (l.x() - olhaX) * zoom), 16, L - 16), y = Mth.clamp((int) (meioY + (l.z() - olhaZ) * zoom), y0 + (int) (34 * k), y1 - 16);     // o que esta fora aparece na beirada
			int d = (int) ((este ? 22 : 16) * (k + 1) / 2);
			redondo(g, x - d / 2 - 2, y - d / 2 - 2, d + 4, d + 4, d, 0xFFF2F4F5);
			redondo(g, x - d / 2, y - d / 2, d, d, d, este ? VERMELHO : aberto ? VERDE : 0xFF59636A);
			String nome = t("mapa." + l.nome());
			double sx = meioX + (l.x() - olhaX) * zoom, sy = meioY + (l.z() - olhaZ) * zoom;
			if (!este && (sx < 0 || sx > L || sy < y0 || sy > y1))                      // fora da vista: so o ponto na beirada
				continue;
			if (k > 1 && !aberto)                                                       // no canto cabe pouco: so os lugares liberados
				continue;
			float w = font.width(FormattedCharSequence.forward(nome, FORTE)) * 0.92F * k, em = Mth.clamp(x, w / 2 + 8, L - w / 2 - 8);
			redondo(g, (int) (em - w / 2) - 6, y - d / 2 - 5 - (int) (19 * k), (int) w + 12, (int) (19 * k), 7, 0xC80C1012);
			escrever(g, nome, FORTE, em, y - d / 2 - 5 - 5 * k, 0.92F * k, aberto ? TEXTO : FRACO, 1);
		}
		meioX += (int) Math.round((eu.x - olhaX) * zoom);
		meioY += (int) Math.round((eu.z - olhaZ) * zoom);
		redondo(g, meioX - 9, meioY - 9, 18, 18, 9, 0xFFFFFFFF);                       // voce, virado para onde olha
		redondo(g, meioX - 6, meioY - 6, 12, 12, 6, 0xFF2F86E0);
		g.pose().pushPose();
		g.pose().translate(meioX, meioY, 0);
		g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(minecraft.player.getViewYRot(1) + 180));
		for (int i = 0; i < 7; i++)
			g.fill(-i, i - 19, i + 1, i - 18, 0xFFFFFFFF);
		g.pose().popPose();
		g.disableScissor();
		return falta;
	}

	/** e voz de telefone? pensamento e livro nao sao */
	static boolean fala(String quem) {
		return quem.equals("m") || quem.equals("d");
	}

	/** 0 a 3: em que dia a historia esta */
	private static int dia() {
		int e = Recebe.estado.etapa();
		return e > 20 ? 3 : e > 13 ? 2 : e > 9 ? 1 : 0;
	}

	private void notas(GuiGraphics g) {
		g.fill(0, 0, L, A, FUNDO);
		int e = Recebe.estado.etapa(), y = 124;
		int[] feito = new int[][] { { 1, 2, 3, 6, 9 }, { 11, 12, 13 }, { 15, 16, 18, 19 }, { 22, 23, 25, 26 } }[dia()];        // um contrato por dia
		String qual = new String[] { "", "b", "c", "d" }[dia()];
		escrever(g, t(dia() == 0 ? "notas.titulo" : "notas.titulo" + (dia() + 1)), FORTE, 20, y, 1.15F, 0xFFE6C777, 0);
		y += 16;
		for (int i = 0; i < feito.length; i++) {
			boolean ok = e >= feito[i];
			redondo(g, 20, y + 10, 20, 20, 6, ok ? VERDE : LINHA);
			if (ok)
				figura(g, "certo", 22, y + 12, 16, 16);
			escrever(g, t("notas." + qual + i, Recebe.estado.moedas()), NORMAL, 52, y + 26, 1.05F, ok ? FRACO : TEXTO, 0);
			y += 38;
		}
		y += 44;
		escrever(g, t("notas.detector"), FORTE, 20, y, 1.15F, 0xFFE6C777, 0);
		y += 28;
		for (String p : t("notas.como").split("\n")) {
			for (var o : linhas(p, NORMAL, L - 40, 1.02F)) {
				escrever(g, o, 20, y, 1.02F, 0xFFD3DBE0, 0);
				y += 21;
			}
			y += 8;
		}
		maximo = rola = 0;
		titulo(g, t("app.notas"), () -> ir("", ""));
	}

	// ------------------------------------------------------------ ligacoes
	private void quemLiga(GuiGraphics g, String de, String embaixo) {
		figura(g, "fundo", 0, 0, L, A);
		g.fill(0, 0, L, A, 0x90060A0C);
		rosto(g, de, L / 2 - 55, 132, 110);
		escrever(g, t("nome." + de), FORTE, L / 2F, 292, 1.8F, 0xFFFFFFFF, 1);
		escrever(g, embaixo, NORMAL, L / 2F, 320, 1.1F, 0xFFB9C5CB, 1);
	}

	private void botao(GuiGraphics g, int x, int y, String desenho, String nome, int cor, Runnable faz) {
		boolean sobre = em(x - 42, y - 42, 84, 84);
		int r = sobre ? 41 : 38;
		redondo(g, x - r, y - r, r * 2, r * 2, r, cor);
		figura(g, desenho, x - 20, y - 20, 40, 40);
		escrever(g, nome, NORMAL, x, y + 64, 0.98F, TEXTO, 1);
		toque(x - 42, y - 42, 84, 112, faz);
	}

	private void tocando(GuiGraphics g) {
		quemLiga(g, Recebe.estado.liga(), t("ligando"));
		botao(g, 92, 604, "fone_desliga", t("recusar"), VERMELHO, () -> pedir("recusar"));
		botao(g, L - 92, 604, "fone", t("atender"), VERDE, () -> pedir("atender"));
	}

	private void conversa(GuiGraphics g) {
		int s = chamada / 20;
		quemLiga(g, Recebe.quem, String.format("%02d:%02d", s / 60, s % 60));
		String toda = Recebe.FALAS.get(0);
		var l = linhas(toda, NORMAL, L - 56, 1.2F);
		int sobra = (int) (Recebe.falando * 1.9), y = 400;
		int cor = Recebe.quem.equals("m") ? 0xFFFFE08A : 0xFF9FC8D8;
		for (var o : l) {                                                          // as letras vao aparecendo, sem a linha andar
			int[] n = { 0 };
			int cabe = sobra;
			FormattedCharSequence parte = c -> o.accept((i, e, p) -> n[0]++ >= cabe || c.accept(i, e, p));
			escrever(g, parte, L / 2F - font.width(o) * 1.2F / 2, y, 1.2F, cor, 0);
			sobra -= n[0];
			y += 26;
			if (sobra <= 0)
				break;
		}
		botao(g, L / 2, 604, "fone_desliga", t("desligar"), VERMELHO, () -> pedir("desligar"));
	}

	/** ligar para alguem nunca da certo aqui; cada um falha de um jeito */
	private void discar(GuiGraphics g) {
		boolean falhou = discando > 130;
		quemLiga(g, dentro, falhou ? "" : t("chamando"));
		if (falhou) {
			int y = 330;
			for (var o : linhas(t("falhou." + dentro), NORMAL, L - 70, 1.15F)) {
				escrever(g, o, L / 2F, y, 1.15F, 0xFFD3DBE0, 1);
				y += 24;
			}
		}
		botao(g, L / 2, 604, "fone_desliga", t("desligar"), VERMELHO, () -> {
			discando = 0;
			ir("telefone", "");
		});
	}

	/** a foto por cima de tudo, do tamanho que couber */
	private void fotoGrande(GuiGraphics g) {
		g.pose().pushPose();
		g.pose().translate(0, 0, 50);
		g.fill(0, 0, width, height, 0xE8000000);
		int h = (int) Math.min(height * 0.9F, width * 0.9F * 3 / 4), w = h * 4 / 3;
		figura(g, foto, (width - w) / 2, (height - h) / 2, w, h);
		g.pose().popPose();
	}

	// ------------------------------------------------------------ dedos
	@Override
	public boolean mouseClicked(double x, double y, int b) {
		if (b != 0)
			return super.mouseClicked(x, y, b);
		if (!foto.isEmpty()) {
			foto = "";
			return true;
		}
		double a = (x - esquerda) / escala - MOLDURA, c = (y - topo) / escala - MOLDURA;
		if (a < -MOLDURA || a > L + MOLDURA) {                                      // tocou fora: guarda o celular
			onClose();
			return true;
		}
		for (int i = toques.size() - 1; i >= 0; i--) {
			Toque o = toques.get(i);
			if (a >= o.x && a < o.x + o.w && c >= o.y && c < o.y + o.h) {
				Recebe.tocar("clique", 1, 0.3F);
				o.faz.run();
				return true;
			}
		}
		return true;
	}

	/** o meio do mapa, sem deixar a vista passar da parte usada */
	private static double cabe(double meio, double metade, double de, double ate) {
		return ate - de < metade * 2 ? (de + ate) / 2 : Mth.clamp(meio, de + metade, ate - metade);
	}

	/** segura e arrasta: o mapa anda junto com o mouse */
	@Override
	public boolean mouseDragged(double x, double y, int b, double dx, double dy) {
		if (b != 0 || !app.equals("mapa") || !Recebe.estado.liga().isEmpty())
			return super.mouseDragged(x, y, b, dx, dy);
		solto = true;
		olhaX = olhaX - dx / escala / zoom;
		olhaZ = olhaZ - dy / escala / zoom;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double lado, double quanto) {
		if (app.equals("mapa"))
			zoom = Mth.clamp(zoom * (float) Math.pow(1.18, quanto), 1.2F, 4);
		else
			rola = Mth.clamp(rola - (float) quanto * 46, 0, maximo);
		return true;
	}

	/** Esc volta um passo; no inicio, guarda o celular. Enter atende */
	@Override
	public boolean keyPressed(int k, int s, int m) {
		boolean liga = !Recebe.estado.liga().isEmpty();
		if (k == InputConstants.KEY_ESCAPE) {
			if (!foto.isEmpty())
				foto = "";
			else if (liga || falando() || app.isEmpty())
				onClose();
			else if (discando > 0)
				discando = 0;
			else
				ir(dentro.isEmpty() || app.equals("telefone") ? "" : app, "");
			return true;
		}
		if (minecraft.options.keyInventory.matches(k, s)) {
			onClose();
			return true;
		}
		if (k == InputConstants.KEY_RETURN && liga)
			pedir("atender");
		return super.keyPressed(k, s, m);
	}
}

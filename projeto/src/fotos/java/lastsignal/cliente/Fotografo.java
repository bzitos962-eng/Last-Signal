package lastsignal.cliente;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;

import lastsignal.LastSignal;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * So para testar (.\gradle.ps1 runFotos): abre o jogo numa janela escondida e sem som, cria um mundo e obedece a run_fotos/roteiro.txt, linha por linha.
 * O arquivo pode crescer com o jogo aberto. Ordens: cmd, espera, foto, filme, olha, vai, tecla, clica, gui, fim.
 */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Fotografo {
	private static final Path ROTEIRO = Path.of("roteiro.txt"), SAIDA = Path.of("fotos");
	private static int capas, lidas, espera, falta, passo, conta, dentro;
	private static boolean escondida, criado;
	private static String foto, filme;

	@SubscribeEvent
	public static void quadro(RenderFrameEvent.Pre event) {
		if (escondida)
			return;
		escondida = true;
		long j = Minecraft.getInstance().getWindow().getWindow();
		GLFW.glfwSetWindowTitle(j, "LastSignal: teste automatico (fecha sozinho)");
		GLFW.glfwHideWindow(j);
	}

	@SubscribeEvent
	public static void tique(ClientTickEvent.Post event) throws IOException {
		Minecraft mc = Minecraft.getInstance();
		if (Files.exists(Path.of("capa.txt"))) {                                  // so a tela inicial: um filme dela passeando, depois indo atras de um mouse de mentira
			if (mc.getOverlay() != null)
				return;
			if (++capas > 80 && capas % 10 == 0)
				foto = String.format("capa_%03d", capas);
			if (capas == 130 || capas == 160)
				rato(mc, capas == 130 ? 0.25 : 0.9, 0.55);
			if (capas > 340)
				mc.stop();
			return;
		}
		if (!criado && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			criado = true;
			Path m = Path.of("saves/fotos");
			if (Files.exists(m))
				try (var l = Files.walk(m)) {
					l.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
				}
			mc.createWorldOpenFlows().createFreshLevel("fotos", new LevelSettings("fotos", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT), WorldOptions.defaultWithRandomSeed(),
					r -> r.registryOrThrow(Registries.WORLD_PRESET).get(LastSignal.id("mata")).createWorldDimensions(), mc.screen);
			return;
		}
		if (mc.player == null || mc.level == null || ++dentro < 40)
			return;
		if (filme != null) {
			if (conta % passo == 0)
				foto = filme + "_" + String.format("%03d", conta);
			if (++conta >= falta)
				filme = null;
			return;
		}
		if (espera > 0) {
			espera--;
			return;
		}
		List<String> l = Files.exists(ROTEIRO) ? Files.readAllLines(ROTEIRO) : List.of();
		while (lidas < l.size() && espera == 0 && filme == null && foto == null)
			faz(mc, l.get(lidas++).trim());
	}

	/** finge que o mouse foi para la (0 a 1), sem encostar no mouse do computador */
	private static void rato(Minecraft mc, double x, double y) {
		try {
			for (String n : new String[] { "xpos", "ypos" }) {
				var c = net.minecraft.client.MouseHandler.class.getDeclaredField(n);
				c.setAccessible(true);
				c.setDouble(mc.mouseHandler, n.equals("xpos") ? x * mc.getWindow().getScreenWidth() : y * mc.getWindow().getScreenHeight());
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void faz(Minecraft mc, String o) {
		if (o.isEmpty() || o.startsWith("#"))
			return;
		LogUtils.getLogger().info("ROTEIRO {}", o);
		String[] p = o.split(" ");
		switch (p[0]) {
			case "cmd" -> mc.player.connection.sendCommand(o.substring(4));
			case "espera" -> espera = Integer.parseInt(p[1]);
			case "foto" -> foto = p[1];
			case "filme" -> {                                                    // filme nome tiques passo
				filme = p[1];
				falta = Integer.parseInt(p[2]);
				passo = Integer.parseInt(p[3]);
				conta = 0;
			}
			case "olha" -> {
				mc.player.setYRot(Float.parseFloat(p[1]));
				mc.player.setXRot(Float.parseFloat(p[2]));
				mc.player.yRotO = mc.player.getYRot();
				mc.player.xRotO = mc.player.getXRot();
			}
			case "tecla" -> KeyMapping.set(tecla(mc, p[1]).getKey(), p[2].equals("1"));
			case "clica" -> KeyMapping.click(tecla(mc, p[1]).getKey());
			case "acha" -> mc.level.entitiesForRendering().forEach(e -> {            // vira para o homem escuro, um pouco para o lado
				if (!(e instanceof lastsignal.Observador))
					return;
				double x = e.getX() - mc.player.getX(), z = e.getZ() - mc.player.getZ();
				LogUtils.getLogger().info("HOMEM a {} blocos, em {} {} {}, jogador em {} {} {}", Math.hypot(x, z), e.getX(), e.getY(), e.getZ(), mc.player.getX(), mc.player.getY(), mc.player.getZ());
				mc.player.setYRot((float) Math.toDegrees(Math.atan2(z, x)) - 90 + Float.parseFloat(p[1]));
				mc.player.setXRot((float) -Math.toDegrees(Math.atan2(e.getY() + 4.4 - mc.player.getEyeY(), Math.hypot(x, z))));
			});
			case "chega" -> mc.level.entitiesForRendering().forEach(e -> {           // chega perto do homem escuro mantendo o angulo de onde se olha
				if (!(e instanceof lastsignal.Observador))
					return;
				double x = mc.player.getX() - e.getX(), z = mc.player.getZ() - e.getZ(), d = Math.hypot(x, z), dist = Double.parseDouble(p[1]);
				mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f", e.getX() + x / d * dist, e.getY(), e.getZ() + z / d * dist));
			});
			case "boneco" -> {                                                  // boneco x y z espia: o homem parado atras daquele tronco, so para fotografar
				var h = new lastsignal.Observador(lastsignal.Coisas.OBSERVADOR.get(), mc.level);
				h.setId(-77);
				h.posar(new net.minecraft.core.BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])), mc.player.position(), Float.parseFloat(p[4]));
				mc.level.addEntity(h);
			}
			case "arrasta" -> mc.screen.mouseDragged(mc.screen.width / 2.0, mc.screen.height / 2.0, 0, Double.parseDouble(p[1]), Double.parseDouble(p[2]));
			case "celular" -> Celular.mostrar(p.length > 1 ? p[1] : "", p.length > 2 ? p[2] : "");   // celular aplicativo dentro
			case "fecha" -> mc.setScreen(null);
			case "corta" -> Cena.parar();                                          // acaba o filme na hora
			case "lanterna" -> KeyMapping.click(Lanterna.TECLA.getKey());
			case "luz" -> {                                                     // luz nome x y z...: escreve a luz de lampada nesses pontos
				StringBuilder b = new StringBuilder();
				for (int i = 2; i + 2 < p.length; i += 3)
					b.append(' ').append(mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, new net.minecraft.core.BlockPos(Integer.parseInt(p[i]), Integer.parseInt(p[i + 1]), Integer.parseInt(p[i + 2]))));
				LogUtils.getLogger().info("LUZ {}{}", p[1], b);
			}
			case "shader" -> {                                                  // shader arquivo.zip | shader nao
				try {
					Class<?> c = Class.forName("net.irisshaders.iris.Iris");
					Object cfg = c.getMethod("getIrisConfig").invoke(null);
					cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, !p[1].equals("nao"));
					if (!p[1].equals("nao"))
						cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, p[1]);
					cfg.getClass().getMethod("save").invoke(cfg);
					c.getMethod("reload").invoke(null);
				} catch (ReflectiveOperationException e) {
					LogUtils.getLogger().error("SHADER", e);
				}
			}
			case "toca" -> {                                                    // toca na tela do celular: x e y de 0 a 1
				if (mc.screen != null)
					mc.screen.mouseClicked(Double.parseDouble(p[1]) * mc.screen.width, Double.parseDouble(p[2]) * mc.screen.height, 0);
			}
			case "gui" -> mc.options.hideGui = p[1].equals("0");
			case "sons" -> LogUtils.getLogger().info("TOCANDO {}", mc.getSoundManager().getDebugString());
			case "caisom" -> mc.getSoundManager().reload();                      // como quando o Windows troca o aparelho de som
			case "fim" -> mc.stop();
			default -> LogUtils.getLogger().error("ROTEIRO nao entendi {}", o);
		}
	}

	private static KeyMapping tecla(Minecraft mc, String n) {
		for (KeyMapping k : mc.options.keyMappings)
			if (k.getName().endsWith(n))
				return k;
		throw new IllegalArgumentException(n);
	}

	@SubscribeEvent
	public static void fotografar(RenderFrameEvent.Post event) throws IOException {
		if (foto == null)
			return;
		Files.createDirectories(SAIDA);
		try (NativeImage n = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
			n.writeToFile(SAIDA.resolve(foto + ".png"));
		}
		foto = null;
	}
}

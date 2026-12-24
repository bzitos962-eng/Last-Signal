package lastsignal.cliente;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.platform.NativeImage;

import lastsignal.LastSignal;
import lastsignal.Mata;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** O mapa do GPS: a mata inteira vista de cima, os lugares e o caminho pelas trilhas. Um ponto da imagem = um bloco. */
class Mapa {
	static final int MEIO = 256, LONGE = 0xFF141B17;

	/** etapa = quando o lugar fica liberado */
	record Lugar(String nome, int x, int z, int etapa) {
	}

	static final List<Lugar> LUGARES = List.of(new Lugar("vila", 126, -64, 15), new Lugar("lagoa", -50, 92, 23), new Lugar("estrada", 52, 133, -1), new Lugar("casa", -118, -60, 11), new Lugar("campo", 0, -92, 1), new Lugar("cabana", 0, 0, 0));

	/** nos das trilhas, e quais se ligam: { a, b, 1 = so na fuga } */
	private static final List<int[]> NOS = new ArrayList<>(), LIGA = new ArrayList<>();
	static {
		for (int[][] t : new int[][][] { Mata.TRILHA, Mata.TRILHA_CASA, Mata.TRILHA_VILA, Mata.TRILHA_LAGOA, Mata.TRILHA_SAIDA, Mata.TRILHA_FUGA })
			for (int i = 1; i < t.length; i++)
				LIGA.add(new int[] { no(t[i - 1]), no(t[i]), t == Mata.TRILHA_FUGA ? 1 : 0 });
		LIGA.add(new int[] { no(Mata.TRILHA_VILA[Mata.TRILHA_VILA.length - 1]), no(Mata.TRILHA_FUGA[0]), 1 });      // a rua da vila
	}

	private static int no(int[] p) {
		for (int i = 0; i < NOS.size(); i++)
			if (NOS.get(i)[0] == p[0] && NOS.get(i)[1] == p[1])
				return i;
		NOS.add(p);
		return NOS.size() - 1;
	}

	private static CompletableFuture<NativeImage> fazendo;
	private static ResourceLocation pronto;

	/** a conta demora um pouco: roda fora do jogo e aparece quando acaba */
	static ResourceLocation desenho() {
		if (pronto == null && fazendo == null)
			fazendo = CompletableFuture.supplyAsync(Mapa::pintar, Util.backgroundExecutor());
		if (pronto == null && fazendo.isDone() && !fazendo.isCompletedExceptionally()) {
			var t = new DynamicTexture(fazendo.join());
			t.setFilter(true, false);
			pronto = Minecraft.getInstance().getTextureManager().register("lastsignal_mapa", t);
		}
		return pronto;
	}

	private static NativeImage pintar() {
		int n = MEIO * 2;
		int[] alto = new int[n * n];
		for (int i = 0; i < n * n; i++)
			alto[i] = Mata.altura(i % n - MEIO, i / n - MEIO);
		float[] escuro = new float[n * n];
		for (var p : Mata.pinheiros(-MEIO, -MEIO, MEIO - 1, MEIO - 1))
			for (int x = -2; x <= 2; x++)
				for (int z = -2; z <= 2; z++) {
					int a = p.x() + x + MEIO, b = p.z() + z + MEIO;
					if (x * x + z * z < 6 && a >= 0 && b >= 0 && a < n && b < n)
						escuro[b * n + a] = p.seco() ? 0.06F : 0.2F - 0.05F * (x + z) / 2F;
				}
		var o = new NativeImage(n, n, false);
		for (int i = 0; i < n * n; i++) {
			int a = i % n, b = i / n, x = a - MEIO, z = b - MEIO;
			double luz = 1 + 0.05 * (alto[i] - Mata.CHAO) / 4.0;
			if (a > 0 && b > 0)
				luz += 0.09 * Mth.clamp(alto[i] - alto[i - n - 1], -2, 2);                // sombra do morro
			int cor = Math.abs(z - Mata.RUA) < 6 ? z == Mata.RUA ? 0xA08A40 : 0x5A6066 : Mata.lagoa(x, z) < 0.985 ? Math.hypot(x - Mata.LAGOA_X, z - Mata.LAGOA_Z) < 7 ? 0x0E1C22 : 0x24424B : Mata.trilha(x, z) < 1.9 ? 0xB79B6B : Mata.clareira(x, z) < 1 ? 0x6C7748 : 0x33483A;
			luz -= escuro[i] * 1.6;
			double beira = Mth.clamp((Math.max(Math.abs(x), Math.abs(z)) - (MEIO - 40)) / 38.0, 0, 1);        // some aos poucos na beirada
			int c = 0xFF000000;
			for (int k = 0; k < 24; k += 8)                                             // NativeImage guarda azul-verde-vermelho
				c |= (int) Mth.clamp(Mth.lerp(beira, (cor >> 16 - k & 255) * luz, LONGE >> 16 - k & 255), 0, 255) << k;
			o.setPixelRGBA(a, b, c);
		}
		return o;
	}

	/** daqui ate la, pelo menor caminho das trilhas */
	static List<double[]> caminho(double x, double z, double fimX, double fimZ) {
		List<double[]> r = new ArrayList<>();
		r.add(new double[] { x, z });
		boolean foge = Recebe.estado.etapa() == 31;
		int la = 0, n = NOS.size();
		double menor = 1e9, perto = 1e9, px = 0, pz = 0;
		for (int i = 0; i < n; i++) {
			int no = i;
			if (!foge && LIGA.stream().noneMatch(l -> l[2] == 0 && (l[0] == no || l[1] == no)))      // ponto so da trilha de fuga: ainda nao se chega nele
				continue;
			double d = Math.hypot(NOS.get(i)[0] - fimX, NOS.get(i)[1] - fimZ);
			if (d < menor) {
				menor = d;
				la = i;
			}
		}
		int[] entra = LIGA.get(0);
		for (int[] l : LIGA) {
			if (l[2] == 1 && !foge)
				continue;
			int[] a = NOS.get(l[0]), b = NOS.get(l[1]);
			double dx = b[0] - a[0], dz = b[1] - a[1], u = Mth.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz), 0, 1), c = Math.hypot(a[0] + u * dx - x, a[1] + u * dz - z);
			if (c < perto) {
				perto = c;
				entra = l;
				px = a[0] + u * dx;
				pz = a[1] + u * dz;
			}
		}
		if (Math.hypot(x - fimX, z - fimZ) > Math.max(24, perto * 1.2)) {                // perto do lugar, e so ir direto
			double[] falta = new double[n];                                             // quanto falta de cada no ate o fim
			int[] segue = new int[n];
			java.util.Arrays.fill(segue, -1);                                          // sem caminho, para ali mesmo
			java.util.Arrays.fill(falta, 1e9);
			falta[la] = 0;
			for (boolean mudou = true; mudou;) {
				mudou = false;
				for (int[] l : LIGA)
					for (int k = 0; k < 2 && (l[2] == 0 || foge); k++) {
						int a = l[k], b = l[1 - k];
						double d = falta[b] + Math.hypot(NOS.get(a)[0] - NOS.get(b)[0], NOS.get(a)[1] - NOS.get(b)[1]);
						if (d < falta[a] - 1e-6) {
							falta[a] = d;
							segue[a] = b;
							mudou = true;
						}
					}
			}
			r.add(new double[] { px, pz });
			double um = falta[entra[0]] + Math.hypot(NOS.get(entra[0])[0] - px, NOS.get(entra[0])[1] - pz), dois = falta[entra[1]] + Math.hypot(NOS.get(entra[1])[0] - px, NOS.get(entra[1])[1] - pz);
			for (int i = um < dois ? entra[0] : entra[1]; i >= 0; i = segue[i])
				r.add(new double[] { NOS.get(i)[0], NOS.get(i)[1] });
		}
		r.add(new double[] { fimX, fimZ });
		return r;
	}
}

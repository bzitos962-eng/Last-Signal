package lastsignal.cliente;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;

/** Corpo liso com ossos, em vez de caixas. Cada ponto segue ate dois ossos. O arquivo sai de ferramentas/homem_liso.py. */
public class Malha {
	private static final int N = 11;                                            // posicao 3, normal 3, imagem 2, peso do segundo osso, osso, segundo osso
	private final Map<String, Integer> nomes = new HashMap<>();
	private final int[] pai, q;
	private final int corpo;                                                    // as faces depois dessa sao os olhos
	private final float[] v, pronto;
	private final RenderType tinta, vista;
	/** onde cada osso gira, com o corpo parado */
	public final Vector3f[] junta;
	/** o movimento de cada osso agora; os ossos vem sempre depois do pai */
	public final Matrix4f[] agora;

	/** vidro: deixa ver o que esta atras */
	public Malha(ResourceLocation arquivo, ResourceLocation pele) {
		this(arquivo, pele, pele, true);
	}

	public Malha(ResourceLocation arquivo, ResourceLocation pele, ResourceLocation olhos) {
		this(arquivo, pele, olhos, false);
	}

	private Malha(ResourceLocation arquivo, ResourceLocation pele, ResourceLocation olhos, boolean vidro) {
		try (var e = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Minecraft.getInstance().getResourceManager().open(arquivo)), 1 << 16))) {
			int n = e.readInt();
			pai = new int[n];
			junta = new Vector3f[n];
			agora = new Matrix4f[n];
			for (int i = 0; i < n; i++) {
				nomes.put(e.readUTF(), i);
				pai[i] = e.readInt();
				junta[i] = new Vector3f(e.readFloat(), e.readFloat(), e.readFloat());
				e.skipBytes(12);
				agora[i] = new Matrix4f();
			}
			v = new float[e.readInt() * N];
			q = new int[e.readInt() * 4];
			corpo = e.readInt() * 4;
			for (int i = 0; i < v.length; i++)
				v[i] = e.readFloat();
			for (int i = 0; i < q.length; i++)
				q[i] = e.readInt();
		} catch (IOException x) {
			throw new RuntimeException("malha " + arquivo, x);
		}
		pronto = new float[v.length / N * 6];
		Minecraft.getInstance().getTextureManager().register(pele, new Lisa(pele));
		tinta = Tinta.criar(pele, vidro);
		Minecraft.getInstance().getTextureManager().register(olhos, new Lisa(olhos));
		vista = Tinta.criar(olhos, vidro);
	}

	public int osso(String nome) {
		return nomes.get(nome);
	}

	public void descansa() {
		for (Matrix4f m : agora)
			m.identity();
	}

	/** gira o osso na junta, junto com o pai. Chamar do quadril para as pontas */
	public void gira(int o, Quaternionf r) {
		Vector3f j = junta[o];
		(pai[o] < 0 ? agora[o].identity() : agora[o].set(agora[pai[o]])).translate(j).rotate(r).translate(-j.x, -j.y, -j.z);
	}

	/** poe o osso num lugar e num giro certos, sem ligar para o pai */
	public void poe(int o, Vector3f onde, Quaternionf r) {
		Vector3f j = junta[o];
		agora[o].translation(onde).rotate(r).translate(-j.x, -j.y, -j.z);
	}

	public void desenhar(PoseStack.Pose p, MultiBufferSource b, int luz, int luzOlhos, boolean olhos) {
		int n = agora.length;
		float[] m = new float[n * 12];
		for (int i = 0; i < n; i++) {
			Matrix4f o = new Matrix4f(p.pose()).mul(agora[i]);
			int k = i * 12;
			m[k] = o.m00(); m[k + 1] = o.m10(); m[k + 2] = o.m20(); m[k + 3] = o.m30();
			m[k + 4] = o.m01(); m[k + 5] = o.m11(); m[k + 6] = o.m21(); m[k + 7] = o.m31();
			m[k + 8] = o.m02(); m[k + 9] = o.m12(); m[k + 10] = o.m22(); m[k + 11] = o.m32();
		}
		for (int a = 0, r = 0; a < v.length; a += N, r += 6) {
			float w = v[a + 8];
			int k = (int) v[a + 9] * 12, l = (int) v[a + 10] * 12;
			for (int e = 0; e < 3; e++, k += 4, l += 4) {
				float c0 = m[k] + (m[l] - m[k]) * w, c1 = m[k + 1] + (m[l + 1] - m[k + 1]) * w, c2 = m[k + 2] + (m[l + 2] - m[k + 2]) * w, c3 = m[k + 3] + (m[l + 3] - m[k + 3]) * w;
				pronto[r + e] = c0 * v[a] + c1 * v[a + 1] + c2 * v[a + 2] + c3;
				pronto[r + 3 + e] = c0 * v[a + 3] + c1 * v[a + 4] + c2 * v[a + 5];
			}
			float d = Mth.invSqrt(pronto[r + 3] * pronto[r + 3] + pronto[r + 4] * pronto[r + 4] + pronto[r + 5] * pronto[r + 5] + 1e-12F);
			pronto[r + 3] *= d;
			pronto[r + 4] *= d;
			pronto[r + 5] *= d;
		}
		pontos(b.getBuffer(tinta), 0, corpo, luz);
		if (olhos)
			pontos(b.getBuffer(vista), corpo, q.length, luzOlhos);
	}

	private void pontos(VertexConsumer b, int de, int ate, int luz) {
		for (int i = de; i < ate; i++) {
			int r = q[i] * 6, a = q[i] * N;
			b.addVertex(pronto[r], pronto[r + 1], pronto[r + 2], -1, v[a + 6], v[a + 7], OverlayTexture.NO_OVERLAY, luz, pronto[r + 3], pronto[r + 4], pronto[r + 5]);
		}
	}

	static RenderType luz(ResourceLocation t, boolean soma) {
		return Tinta.luz(t, soma);
	}

	/** imagem suave de perto e com copias menores para longe, para nao cintilar */
	private static class Lisa extends SimpleTexture {
		Lisa(ResourceLocation l) {
			super(l);
		}

		@Override
		public void load(ResourceManager r) throws IOException {
			super.load(r);
			bind();
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 5);
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, 5);
			GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
		}
	}

	private static class Tinta extends RenderType {
		private Tinta() {
			super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false, () -> {
			}, () -> {
			});
		}

		/** soma = luz no ar; se nao, clareia o que esta embaixo, sem cobrir */
		static RenderType luz(ResourceLocation t, boolean soma) {
			return create(soma ? "lastsignal_brilho" : "lastsignal_clareia", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder().setShaderState(RENDERTYPE_EYES_SHADER).setTextureState(new TextureStateShard(t, true, false))
					.setTransparencyState(soma ? ADDITIVE_TRANSPARENCY : CLAREIA).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).setLayeringState(soma ? NO_LAYERING : VIEW_OFFSET_Z_LAYERING).createCompositeState(false));
		}

		private static final TransparencyStateShard CLAREIA = new TransparencyStateShard("lastsignal_clareia", () -> {
			com.mojang.blaze3d.systems.RenderSystem.enableBlend();
			com.mojang.blaze3d.systems.RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ONE);
		}, () -> {
			com.mojang.blaze3d.systems.RenderSystem.disableBlend();
			com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
		});

		static RenderType criar(ResourceLocation t, boolean vidro) {
			return create(vidro ? "lastsignal_vidro" : "lastsignal_malha", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, vidro ? 1 << 12 : 1 << 20, false, vidro, CompositeState.builder().setShaderState(vidro ? RENDERTYPE_ENTITY_TRANSLUCENT_SHADER : RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
					.setTextureState(new TextureStateShard(t, true, true)).setTransparencyState(vidro ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(true));
		}
	}
}

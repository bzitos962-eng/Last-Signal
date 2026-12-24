package lastsignal.cliente;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import lastsignal.LastSignal;
import lastsignal.Sino;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** O sino da igreja: um contorno girado em volta do eixo, com a travessa de madeira e o badalo. Pende da viga, dois blocos acima do bloco dele. */
class Torre implements BlockEntityRenderer<Sino.Corpo> {
	private static final RenderType TINTA = RenderType.entityCutoutNoCull(LastSignal.id("textures/entity/sino.png"));
	private static final int LADOS = 40;
	/** raio e altura, do topo ate a boca por fora, e de volta por dentro */
	private static final float[][] CONTORNO = { { 0, -0.42F }, { 0.34F, -0.43F }, { 0.60F, -0.50F }, { 0.75F, -0.66F }, { 0.80F, -0.84F }, { 0.85F, -0.87F }, { 0.85F, -0.95F }, { 0.81F, -0.98F }, { 0.84F, -1.40F }, { 0.90F, -1.85F }, { 1.00F, -2.28F }, { 1.07F, -2.32F }, { 1.09F, -2.42F },
			{ 1.06F, -2.47F }, { 1.20F, -2.78F }, { 1.36F, -3.02F }, { 1.44F, -3.18F }, { 1.43F, -3.30F }, { 1.32F, -3.34F }, { 1.16F, -3.14F }, { 0.98F, -2.70F }, { 0.84F, -2.10F }, { 0.74F, -1.20F }, { 0.60F, -0.78F }, { 0, -0.68F } };
	private static final float[][] BADALO = { { 0.05F, -0.70F }, { 0.06F, -2.70F }, { 0.17F, -2.80F }, { 0.23F, -2.98F }, { 0.19F, -3.14F }, { 0.08F, -3.26F }, { 0.07F, -3.50F }, { 0, -3.52F } };
	private final float[] sino, badalo;

	Torre() {
		List<Float> a = new ArrayList<>();
		gira(a, CONTORNO, LADOS);
		caixa(a, -1.62F, -0.20F, -0.17F, 1.62F, 0.12F, 0.17F, 0.89F, 0.99F);
		for (int i = -1; i < 2; i++)                                                       // as alcas que prendem o sino na travessa
			caixa(a, i * 0.26F - 0.05F, -0.46F, -0.23F, i * 0.26F + 0.05F, 0.17F, 0.23F, 0.02F, 0.12F);
		sino = junta(a);
		a.clear();
		gira(a, BADALO, 14);
		badalo = junta(a);
	}

	private static float[] junta(List<Float> a) {
		float[] v = new float[a.size()];
		for (int i = 0; i < v.length; i++)
			v[i] = a.get(i);
		return v;
	}

	private static void ponto(List<Float> a, float... v) {
		for (float x : v)
			a.add(x);
	}

	private static void gira(List<Float> a, float[][] c, int lados) {
		int n = c.length;
		float[] desce = new float[n];
		for (int i = 1; i < n; i++)
			desce[i] = desce[i - 1] + (float) Math.hypot(c[i][0] - c[i - 1][0], c[i][1] - c[i - 1][1]);
		for (int i = 0; i + 1 < n; i++)
			for (int l = 0; l < lados; l++)
				for (int[] k : new int[][] { { i, l }, { i + 1, l }, { i + 1, l + 1 }, { i, l + 1 } }) {
					float[] de = c[Math.max(0, k[0] - 1)], ate = c[Math.min(n - 1, k[0] + 1)];
					float r = de[1] - ate[1], y = ate[0] - de[0], t = Mth.invSqrt(r * r + y * y), g = Mth.TWO_PI * k[1] / lados, x = Mth.cos(g), z = Mth.sin(g);
					ponto(a, c[k[0]][0] * x, c[k[0]][1], c[k[0]][0] * z, (float) k[1] / lados, 0.86F * desce[k[0]] / desce[n - 1], r * t * x, y * t, r * t * z);
				}
	}

	private static void caixa(List<Float> a, float x, float y, float z, float X, float Y, float Z, float v, float V) {
		float[][] f = { { x, y, z, x, Y, z, X, Y, z, X, y, z, 0, 0, -1 }, { x, y, Z, X, y, Z, X, Y, Z, x, Y, Z, 0, 0, 1 }, { x, Y, z, x, Y, Z, X, Y, Z, X, Y, z, 0, 1, 0 }, { x, y, z, X, y, z, X, y, Z, x, y, Z, 0, -1, 0 },
				{ x, y, z, x, y, Z, x, Y, Z, x, Y, z, -1, 0, 0 }, { X, y, z, X, Y, z, X, Y, Z, X, y, Z, 1, 0, 0 } };
		for (float[] q : f)
			for (int i = 0; i < 12; i += 3)
				ponto(a, q[i], q[i + 1], q[i + 2], q[i] == x ? 0 : Math.min(1, (X - x) / 3), q[13] != 0 ? q[i + 2] == z ? v : V : q[i + 1] == y ? V : v, q[12], q[13], q[14]);
	}

	private static void desenha(float[] v, PoseStack.Pose p, VertexConsumer b, int luz) {
		for (int i = 0; i < v.length; i += 8)
			b.addVertex(p, v[i], v[i + 1], v[i + 2]).setColor(-1).setUv(v[i + 3], v[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz).setNormal(p, v[i + 5], v[i + 6], v[i + 7]);
	}

	@Override
	public void render(Sino.Corpo s, float parte, PoseStack p, MultiBufferSource b, int luz, int sobre) {
		VertexConsumer q = b.getBuffer(TINTA);
		p.pushPose();
		p.translate(0.5, 1.86, 0.5);
		p.pushPose();
		p.mulPose(Axis.XP.rotation(Mth.lerp(parte, s.antes, s.agora)));
		desenha(sino, p.last(), q, luz);
		p.popPose();
		p.mulPose(Axis.XP.rotation(Mth.lerp(parte, s.badaloAntes, s.badalo)));
		desenha(badalo, p.last(), q, luz);
		p.popPose();
	}

	@Override
	public AABB getRenderBoundingBox(Sino.Corpo s) {
		return new AABB(s.getBlockPos()).inflate(3);
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}

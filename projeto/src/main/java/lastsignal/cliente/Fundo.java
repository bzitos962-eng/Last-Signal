package lastsignal.cliente;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import lastsignal.Gigante;
import lastsignal.LastSignal;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Os tres pedacos do que mora na lagoa (ferramentas/fundo_liso.py). Nas malhas: cima = +Y, frente = -Z. */
public class Fundo extends EntityRenderer<Gigante> {
	private static final ResourceLocation PELE = LastSignal.id("textures/entity/fundo_mao.png");
	private final Malha vulto, mao, olho;

	Fundo(EntityRendererProvider.Context c) {
		super(c);
		vulto = malha("fundo_vulto", "fundo_vulto");
		mao = malha("fundo_mao", "fundo_mao");
		olho = malha("fundo_olho", "fundo_globo");
	}

	private static Malha malha(String n, String olhos) {
		return new Malha(LastSignal.id("malhas/" + n + ".malha"), LastSignal.id("textures/entity/" + n + ".png"), LastSignal.id("textures/entity/" + olhos + ".png"));
	}

	@Override
	public void render(Gigante o, float giro, float parte, PoseStack p, MultiBufferSource b, int luz) {
		float t = o.tickCount + parte, fora = (float) Mth.smoothstep(Mth.lerp(parte, o.antes, o.agora));
		var olhar = entityRenderDispatcher.camera.getPosition().subtract(o.getPosition(parte));
		int minimo = 0x500000 | 0x60;                                                      // luz fixa: a do bloco pulava a cada passo e com a lanterna, e ele piscava
		p.pushPose();
		switch (o.tipo()) {
			case Gigante.VULTO -> {
				// a espinha segue o caminho: cada osso olha para onde a cabeca passou ha pouco
				double cabeca = o.andou(parte);
				var aqui = o.onde(cabeca);
				p.translate(aqui.x - o.getPosition(parte).x, aqui.y - o.getPosition(parte).y, aqui.z - o.getPosition(parte).z);
				p.scale(Gigante.TAMANHO, Gigante.TAMANHO, Gigante.TAMANHO);
				vulto.descansa();
				Vector3f ponto = new Vector3f();
				Quaternionf vira = new Quaternionf();
				float osso = vulto.junta[1].z - vulto.junta[0].z;
				for (int i = 0; i < vulto.junta.length; i++) {
					double s = cabeca - i * osso * Gigante.TAMANHO;
					var a = o.onde(s + 0.6).subtract(o.onde(s - 0.6));
					var d = new Vector3f((float) a.x, (float) a.y, (float) a.z).normalize();
					float onda = 0.16F * Mth.sin(t * 0.16F - i * 0.42F) * Math.min(1, i / 6F);
					if (i == 0)
						vira.rotationTo(new Vector3f(0, 0, -1), new Vector3f(d.x, 0, d.z).lengthSquared() < 1e-4F ? new Vector3f(0, 0, -1) : new Vector3f(d.x, 0, d.z).normalize());
					var antes = vira.transform(new Vector3f(0, 0, -1));
					vira.premul(new Quaternionf().rotationTo(antes, d));                    // o menor giro de um osso para o outro: o corpo nao torce
					vulto.poe(i, new Vector3f(ponto), new Quaternionf(vira).rotateY(onda));
					ponto.add(new Quaternionf(vira).rotateY(onda).transform(new Vector3f(0, 0, osso)));
				}
				vulto.desenhar(p.last(), b, minimo, minimo, false);
			}
			case Gigante.MAO -> {
				p.translate(0, (fora - 1) * 7.5F, 0);
				p.mulPose(Axis.YP.rotationDegrees(180 - giro));
				mao.descansa();
				mao.gira(0, new Quaternionf().rotateX(0.05F * Mth.sin(t * 0.05F)));
				mao.gira(1, new Quaternionf().rotateX(0.05F * Mth.sin(t * 0.06F + 1) + 0.5F * (1 - fora)));
				for (int d = 0; d < 4; d++) {
					float bate = 0.24F * Math.max(0, Mth.sin(t * 0.11F - d * 0.8F));                 // os dedos levantam e descem, um depois do outro
					for (int k = 0; k < 4; k++)
						mao.gira(mao.osso("d" + d + "_" + k), new Quaternionf().rotateX((k == 0 ? bate : -bate * 0.25F) + 0.25F * (1 - fora)));
				}
				for (int k = 0; k < 3; k++)
					mao.gira(mao.osso("p_" + k), new Quaternionf().rotateX(0.06F * Mth.sin(t * 0.08F + k)));
				mao.desenhar(p.last(), b, minimo, minimo, false);
			}
			default -> {
				p.translate(0, (fora - 1) * 18, 0);
				p.mulPose(Axis.YP.rotation((float) Math.atan2(olhar.x, olhar.z)));                    // deitado no poco, com o lado de baixo virado para quem olha
				p.mulPose(Axis.XP.rotationDegrees(90));
				olho.descansa();
				Vector3f ver = new Vector3f(0, (float) Math.hypot(olhar.x, olhar.z), (float) -Math.max(2, olhar.y)).normalize();
				float pisca = t % 130 > 122 ? 0.25F : 1, abre = (float) Mth.smoothstep(Mth.lerp(parte, o.abriuAntes, o.abriu)) * pisca * (0.95F + 0.04F * Mth.sin(t * 0.13F));
				olho.gira(0, new Quaternionf());
				olho.gira(1, new Quaternionf().rotateX(abre));
				olho.gira(2, new Quaternionf().rotateX(-abre));
				olho.gira(3, new Quaternionf().rotationTo(new Vector3f(0, 0, -1), ver).rotateZ(0.02F * Mth.sin(t * 1.7F)));
				for (int i = 4; i < olho.junta.length; i++) {                                    // os menores: cada um no seu tempo, e de vez em quando um se vira para o outro lado
					Vector3f de = new Vector3f(ver);
					float solto = Mth.sin(t * 0.021F * (1 + i % 3) + i * 2.4F) > 0.8F ? 0.9F : 0.14F;
					de.add(solto * Mth.sin(t * 0.05F + i * 1.7F), solto * Mth.cos(t * 0.043F + i * 2.9F), 0).normalize();
					if (de.z > -0.25F)
						de.set(de.x, de.y, -0.25F).normalize();
					olho.gira(i, new Quaternionf().rotationTo(new Vector3f(0, 0, -1), de).rotateZ(i));
				}
				olho.desenhar(p.last(), b, minimo, minimo & 0xFFFF0000 | 0x90, true);
			}
		}
		p.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(Gigante o) {
		return PELE;
	}
}

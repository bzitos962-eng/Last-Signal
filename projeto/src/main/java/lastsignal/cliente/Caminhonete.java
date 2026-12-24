package lastsignal.cliente;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import lastsignal.Carro;
import lastsignal.Coisas;
import lastsignal.LastSignal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Desenha o jipe (ferramentas/carro_novo.py) com os vidros e quem dirige, as luzes e o motor. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Caminhonete extends EntityRenderer<Carro> {
	private static final ResourceLocation PELE = LastSignal.id("textures/entity/carro.png");
	private static final RenderType BRILHO = luz("brilho", true), FACHO = luz("facho", true), CHAO = luz("chao", true), CLAREIA = luz("chao", false);
	private static ClientLevel mundo;
	private static Motor motor;
	private final Malha malha, vidro;
	private final net.minecraft.client.renderer.entity.EntityRenderDispatcher bichos;
	private Motorista motorista;

	private static RenderType luz(String nome, boolean soma) {
		return Malha.luz(LastSignal.id("textures/entity/luz_" + nome + ".png"), soma);
	}

	Caminhonete(EntityRendererProvider.Context c) {
		super(c);
		malha = new Malha(LastSignal.id("malhas/carro.malha"), PELE, PELE);
		vidro = new Malha(LastSignal.id("malhas/carro_vidro.malha"), LastSignal.id("textures/entity/carro_vidro.png"));
		bichos = c.getEntityRenderDispatcher();
	}

	@Override
	public void render(Carro o, float giro, float parte, PoseStack p, MultiBufferSource b, int luz) {
		if (Cena.foi >= 0 && !o.guiado)
			return;
		float roda = Mth.lerp(parte, o.rodasAntes, o.rodas) / Carro.RODA, vira = Mth.lerp(parte, o.volanteAntes, o.volante);
		var corpo = new Quaternionf().rotateX(Mth.lerp(parte, o.arfaAntes, o.arfa)).rotateZ(Mth.lerp(parte, o.rolaAntes, o.rola));
		p.pushPose();
		p.mulPose(Axis.YP.rotationDegrees(180 - giro));
		for (Malha q : new Malha[] { malha, vidro }) {
			q.descansa();
			q.poe(0, new Vector3f(q.junta[0]).add(0, Mth.lerp(parte, o.sobeAntes, o.sobe), 0), corpo);
			q.gira(1, new Quaternionf().rotateY(-1.15F * (float) Mth.smoothstep(Mth.lerp(parte, o.portaAntes, o.porta))));
		}
		for (int i = 0; i < 4; i++) {                                                    // as rodas ficam no chao, a lataria e que balanca em cima delas
			int w = malha.osso("roda" + i);
			malha.poe(w, new Vector3f(malha.junta[w]), new Quaternionf().rotateY(malha.junta[w].z < 0 ? -vira : 0).rotateX(-roda));
		}
		int clara = Math.max(luz & 0xFFFF, 0x30) | luz & 0xFFFF0000;
		malha.desenhar(p.last(), b, clara, o.desligado() ? luz : 0xF000F0, true);
		if (!o.desligado())
			noChao(o, p.last().pose(), b);
		p.pushPose();
		p.mulPose(new Matrix4f(malha.agora[0]));
		if (o.guiado && Cena.dirige())
			dirigindo(o, parte, p, b, clara);
		if (!o.desligado())
			acesas(o, p.last().pose(), b);
		p.popPose();
		vidro.desenhar(p.last(), b, clara, clara, false);
		p.popPose();
	}

	/** o clarao dos farois na estrada, que clareia o chao sem cobrir, e um pouco de vermelho atras */
	private void noChao(Carro o, Matrix4f m, MultiBufferSource b) {
		deitado(b.getBuffer(CLAREIA), m, 5.6F, -2.9F, -20, 1, 0.93F, 0.78F);
		deitado(b.getBuffer(CHAO), m, 5.6F, -2.9F, -20, 0.15F, 0.13F, 0.09F);
		float f = o.freando() ? 1 : 0.4F;
		deitado(b.getBuffer(CHAO), m, 2.6F, 2.5F, 7.5F, 0.16F * f, 0.012F * f, 0.006F * f);
	}

	private static void deitado(VertexConsumer v, Matrix4f m, float largo, float z0, float z1, float r, float g, float a) {
		ponto(v, m.transformPosition(-largo, 0.04F, z0, new Vector3f()), 0, 0, r, g, a);
		ponto(v, m.transformPosition(largo, 0.04F, z0, new Vector3f()), 1, 0, r, g, a);
		ponto(v, m.transformPosition(largo, 0.04F, z1, new Vector3f()), 1, 1, r, g, a);
		ponto(v, m.transformPosition(-largo, 0.04F, z1, new Vector3f()), 0, 1, r, g, a);
	}

	/** as lentes: um brilho em volta de cada uma, mais forte para quem olha de frente, e um facho fraco na neblina */
	private void acesas(Carro o, Matrix4f m, MultiBufferSource b) {
		boolean freia = o.freando();
		for (int l = -1; l < 2; l += 2) {
			brilho(b.getBuffer(BRILHO), m, l * 0.595F, 1.02F, -2.60F, -1, 1.15F, 0.10F, 1, 0.90F, 0.68F);
			feixe(b.getBuffer(FACHO), m, new Vector3f(l * 0.595F, 1.02F, -2.64F), new Vector3f(l * 0.05F, -0.035F, -1), 12, 1.9F, 0.34F, 0.31F, 0.24F);
			brilho(b.getBuffer(BRILHO), m, l * 0.84F, 1.02F, 2.60F, 1, freia ? 0.85F : 0.5F, 0.12F, freia ? 1 : 0.62F, freia ? 0.09F : 0.03F, 0.02F);
		}
	}

	/** sempre virado para quem olha; m ja conta a partir da camera */
	private void brilho(VertexConsumer v, Matrix4f m, float x, float y, float z, float frente, float tam, float minimo, float r, float g, float a) {
		Vector3f c = m.transformPosition(x, y, z, new Vector3f()), olho = new Vector3f(c).negate().normalize(), d = m.transformDirection(0, 0, frente, new Vector3f()).normalize();
		float k = d.dot(olho);
		if (k < -0.25F)
			return;
		k = (minimo + (1 - minimo) * Math.max(0, k) * Math.max(0, k)) * Mth.clamp((k + 0.25F) * 4, 0, 1);
		tam *= 0.6F + 0.4F * k;
		c.add(new Vector3f(olho).mul(0.12F));
		Vector3f h = new Vector3f(tam, 0, 0).rotate(bichos.cameraOrientation()), w = new Vector3f(0, tam, 0).rotate(bichos.cameraOrientation());
		ponto(v, new Vector3f(c).sub(h).sub(w), 0, 0, r * k, g * k, a * k);
		ponto(v, new Vector3f(c).add(h).sub(w), 1, 0, r * k, g * k, a * k);
		ponto(v, new Vector3f(c).add(h).add(w), 1, 1, r * k, g * k, a * k);
		ponto(v, new Vector3f(c).sub(h).add(w), 0, 1, r * k, g * k, a * k);
	}

	/** uma folha so, que gira em volta do proprio facho para ficar de cara para quem olha; some quando se olha bem na direcao dela */
	private static void feixe(VertexConsumer v, Matrix4f m, Vector3f de, Vector3f para, float longe, float largo, float r, float g, float a) {
		Vector3f c = m.transformPosition(new Vector3f(de)), d = m.transformDirection(new Vector3f(para)).normalize(), olho = new Vector3f(d).mul(longe * 0.35F).add(c).negate().normalize(), l = new Vector3f(d).cross(olho);
		float k = l.length();
		if (k < 0.05F)
			return;
		l.mul(largo / k);
		k = (float) Mth.smoothstep(Mth.clamp((k - 0.05F) / 0.6F, 0, 1));
		Vector3f f = new Vector3f(d).mul(longe).add(c);
		ponto(v, new Vector3f(c).sub(l), 0, 0, r * k, g * k, a * k);
		ponto(v, new Vector3f(c).add(l), 1, 0, r * k, g * k, a * k);
		ponto(v, new Vector3f(f).add(l), 1, 1, r * k, g * k, a * k);
		ponto(v, new Vector3f(f).sub(l), 0, 1, r * k, g * k, a * k);
	}

	private static void ponto(VertexConsumer v, Vector3f p, float x, float y, float r, float g, float a) {
		v.addVertex(p.x, p.y, p.z).setColor(r, g, a, 1).setUv(x, y).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
	}

	/** quem joga, sentado no banco da esquerda, com a mesma roupa; o corpo de verdade fica escondido durante o filme */
	private void dirigindo(Carro o, float parte, PoseStack p, MultiBufferSource b, int luz) {
		var j = Minecraft.getInstance().player;
		if (j == null)
			return;
		if (motorista == null || motorista.level() != j.level())
			motorista = new Motorista((ClientLevel) j.level(), j.getGameProfile());
		motorista.carro = o;
		motorista.yBodyRot = motorista.yBodyRotO = motorista.yHeadRot = motorista.yHeadRotO = 180;
		p.pushPose();
		p.translate(-0.41, 0.22, 0);
		bichos.getRenderer(motorista).render(motorista, 180, parte, p, b, luz);
		p.popPose();
	}

	private static class Motorista extends net.minecraft.client.player.RemotePlayer {
		Carro carro;

		Motorista(ClientLevel m, com.mojang.authlib.GameProfile p) {
			super(m, p);
		}

		@Override
		public net.minecraft.world.entity.Entity getVehicle() {
			return carro;
		}

		@Override
		public boolean isPassenger() {
			return true;
		}

		/** sem o nome em cima da cabeca */
		@Override
		public boolean isInvisibleTo(net.minecraft.world.entity.player.Player q) {
			return true;
		}

		@Override
		public boolean isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart q) {
			var j = Minecraft.getInstance().player;
			return j != null && j.isModelPartShown(q);
		}
	}

	@SubscribeEvent
	public static void tique(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != mundo) {
			mundo = mc.level;
			motor = null;
		}
		if (mundo == null || mc.isPaused() || mundo.getGameTime() % 2 != 0)
			return;
		Carro carro = null;
		for (var e : mundo.entitiesForRendering())
			if (e instanceof Carro c && !c.isRemoved() && !c.desligado())
				carro = c;
		if (carro != null) {
			if (motor == null || motor.isStopped() || motor.de != carro)
				mc.getSoundManager().play(motor = new Motor(carro));
		}
	}

	private static class Motor extends AbstractTickableSoundInstance {
		final Carro de;

		Motor(Carro de) {
			super(Coisas.som("motor"), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			this.de = de;
			looping = true;
			delay = 0;
			volume = 2.2F;
			pitch = 0.7F;
			tick();
		}

		@Override
		public void tick() {
			if (de.isRemoved() || de.desligado() || Minecraft.getInstance().level != de.level()) {
				stop();
				return;
			}
			x = de.getX();
			y = de.getY() + 1;
			z = de.getZ();
			pitch += (0.62F + 0.75F * (float) Math.min(1, de.anda) - pitch) * 0.12F;
		}
	}

	@Override
	public ResourceLocation getTextureLocation(Carro o) {
		return PELE;
	}
}

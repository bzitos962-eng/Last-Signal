package lastsignal.cliente;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import lastsignal.Coisas;
import lastsignal.LastSignal;
import lastsignal.Observador;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * O homem escuro: corpo liso (ferramentas/homem_liso.py), alto e so pele e osso. Fica meio escondido, deita a cabeca para fora do tronco,
 * segura a quina da arvore com os dedos compridos e abre a boca devagar enquanto e encarado.
 * No modelo: cima = +Y, frente = -Z, mao direita dele = +X, 1 = um bloco.
 */
public class Homem extends EntityRenderer<Observador> {
	private static final ResourceLocation PELE = LastSignal.id("textures/entity/homem.png"), OLHOS = LastSignal.id("textures/entity/homem_olhos.png");
	/** a escultura tem 3,35 blocos; no jogo ele tem 6 */
	private static final float TAMANHO = 6 / 3.35F;
	private static final Vector3f TRAS = new Vector3f(0, 0, 1);
	private static Malha malha;

	@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
	public static class Registro {
		@SubscribeEvent
		public static void desenhos(EntityRenderersEvent.RegisterRenderers event) {
			event.registerEntityRenderer(Coisas.OBSERVADOR.get(), Homem::new);
			event.registerEntityRenderer(Coisas.GIGANTE.get(), Fundo::new);
			event.registerEntityRenderer(Coisas.CARRO.get(), Caminhonete::new);
			event.registerEntityRenderer(Coisas.MAE.get(), MaeDesenho::new);
			event.registerBlockEntityRenderer(Coisas.CORPO_SINO.get(), c -> new Torre());
		}

		@SubscribeEvent
		public static void camadas(EntityRenderersEvent.RegisterLayerDefinitions event) {
			event.registerLayerDefinition(MaeDesenho.CAMADA, MaeDesenho::corpo);
		}

		@SubscribeEvent
		public static void itens(FMLClientSetupEvent event) {
			for (var d : java.util.List.of(Coisas.DETECTOR, Coisas.DETECTOR_AGUA, Coisas.DETECTOR_SINAIS))
				event.enqueueWork(() -> ItemProperties.register(d.get(), LastSignal.id("sinal"), (i, m, q, s) -> q != net.minecraft.client.Minecraft.getInstance().player ? 0 : Recebe.estado.sinal() <= 0 ? 0 : Math.max(0.2F, Recebe.estado.sinal() / 100F)));
			event.enqueueWork(() -> ItemProperties.register(Coisas.CELULAR.get(), LastSignal.id("tocando"), (i, m, q, s) -> Recebe.estado.liga().isEmpty() ? 0 : 1));
		}
	}

	private Homem(EntityRendererProvider.Context c) {
		super(c);
		malha = new Malha(LastSignal.id("malhas/homem.malha"), PELE, OLHOS);
	}

	/** giro que leva a direcao a (com o lado b) para a direcao c (com o lado d) */
	private static Quaternionf leva(Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
		return new Quaternionf().setFromNormalized(base(c, d).mul(base(a, b).transpose()));
	}

	private static Matrix3f base(Vector3f a, Vector3f b) {
		Vector3f x = new Vector3f(a).normalize(), y = new Vector3f(b).sub(new Vector3f(x).mul(x.dot(b)));
		if (y.lengthSquared() < 1e-6F)
			y.set(-x.y, x.x, 0);
		y.normalize();
		return new Matrix3f(x, y, new Vector3f(x).cross(y));
	}

	private static Vector3f entre(Vector3f a, Vector3f b, float t) {
		return new Vector3f(a).lerp(b, t);
	}

	/** s = 1 braco direito, -1 esquerdo; agarra = 0 solto ao lado do corpo, 1 segurando a quina q com os dedos para f e a palma para n */
	private static void braco(Malha m, int s, float agarra, Vector3f q, Vector3f f, Vector3f n, float t, float tremor, float tranco, float abre) {
		String l = s > 0 ? "_d" : "_e";
		int um = m.osso("braco" + l), dois = m.osso("ante" + l), mao = m.osso("mao" + l);
		Vector3f reto = new Vector3f(m.junta[dois]).sub(m.junta[um]).normalize(), ombro = m.agora[m.osso("peito")].transformPosition(new Vector3f(m.junta[um]));
		float a = m.junta[um].distance(m.junta[dois]), b = m.junta[dois].distance(m.junta[mao]);
		Vector3f solto = new Vector3f(ombro).add(s * 0.045F, -1.28F + 0.006F * Mth.sin(t / 17), -0.10F + 0.02F * Mth.sin(t / 23 + s));
		Vector3f alvo = entre(solto, q, agarra), d = new Vector3f(alvo).sub(ombro);
		float longe = Mth.clamp(d.length(), 0.35F, a + b - 0.006F);
		d.normalize();
		Vector3f dobra = entre(new Vector3f(s * 0.25F, 0, 1), new Vector3f(-s * 0.55F, -0.75F, 0.35F), agarra);
		if (abre < 0)                                                                    // no buraco da janela o cotovelo desce, sem abrir
			dobra.lerp(new Vector3f(s * 0.10F, -0.95F, 0.35F), -abre);
		else
			dobra.lerp(new Vector3f(s * 0.95F, -0.40F, 0.30F), abre);                        // no vidro o cotovelo abre para fora: para dentro ele entrava no peito
		dobra.sub(new Vector3f(d).mul(d.dot(dobra))).normalize();
		float x = (longe * longe + a * a - b * b) / (2 * longe), h = Mth.sqrt(Math.max(0, a * a - x * x));
		Vector3f cotovelo = new Vector3f(d).mul(x).add(new Vector3f(dobra).mul(h)).add(ombro), pulso = new Vector3f(d).mul(longe).add(ombro);
		Vector3f dedos = entre(new Vector3f(s * 0.03F, -1, -0.05F), f, agarra).normalize(), palma = entre(new Vector3f(-s * 0.55F, 0, 0.8F), n, agarra).normalize();
		Vector3f desce = new Vector3f(pulso).sub(cotovelo).normalize();
		m.poe(um, ombro, leva(reto, TRAS, new Vector3f(cotovelo).sub(ombro).normalize(), dobra));
		m.poe(dois, cotovelo, leva(reto, TRAS, desce, entre(dobra, palma, 0.5F)));
		m.poe(mao, pulso, leva(reto, TRAS, dedos, palma));
		Vector3f eixo = new Vector3f(-reto.y * s, reto.x * s, 0).normalize();
		if (eixo.x < 0)
			eixo.negate();
		for (int i = 0; i < 4; i++) {
			float bate = agarra * Math.max(0, Mth.sin(t * 0.21F - i * 0.7F) - 0.72F) * 1.5F * (Mth.sin(t * 0.021F) > 0.2F ? 1 : 0);   // os dedos batem no tronco, um depois do outro
			float raiz = Mth.lerp(agarra, 0.16F + 0.05F * i + 0.05F * Mth.sin(t * 0.09F + i * 1.9F), 0.03F - bate), ponta = Mth.lerp(agarra, 0.34F + 0.05F * i, 0.16F + 0.06F * i);
			float leque = agarra * (i - 1.5F) * 0.10F * s;
			m.gira(m.osso("dedo" + i + l), new Quaternionf().rotateZ(leque).rotateAxis(-raiz - 0.03F * tremor - 0.5F * tranco, eixo));
			m.gira(m.osso("ponta" + i + l), new Quaternionf().rotateAxis(-ponta - 0.03F * tremor - 0.6F * tranco, eixo));
		}
		m.gira(m.osso("polegar0" + l), new Quaternionf().rotateAxis(-0.25F * (1 - agarra), eixo));
		m.gira(m.osso("polegar1" + l), new Quaternionf().rotateAxis(-0.3F, eixo));
	}

	/** quanto a pessoa ja foi levantada, em blocos */
	static float alto(float tc) {
		return 3.45F * (float) Mth.smoothstep(Mth.clamp((tc - Observador.CHEGA - 8) / 20, 0, 1));
	}

	private static Quaternionf r(float x, float y, float z) {
		return new Quaternionf().rotateZ(z).rotateY(y).rotateX(x);
	}

	/** a perna dobra o joelho para a frente ate o tornozelo chegar no alvo; ponta = quanto o pe aponta para baixo */
	private static void perna(Malha m, int s, Vector3f alvo, float ponta) {
		String l = s > 0 ? "_d" : "_e";
		int um = m.osso("coxa" + l), dois = m.osso("canela" + l), pe = m.osso("pe" + l);
		Vector3f ce = new Vector3f(m.junta[dois]).sub(m.junta[um]), fe = new Vector3f(m.junta[pe]).sub(m.junta[dois]), quadril = m.agora[m.osso("quadril")].transformPosition(new Vector3f(m.junta[um]));
		float a = ce.length(), b = fe.length();
		Vector3f d = new Vector3f(alvo).sub(quadril);
		float longe = Mth.clamp(d.length(), 0.5F, a + b - 0.004F);
		d.normalize();
		Vector3f frente = new Vector3f(s * 0.10F, 0, -1);
		frente.sub(new Vector3f(d).mul(d.dot(frente))).normalize();
		float x = (longe * longe + a * a - b * b) / (2 * longe), h = Mth.sqrt(Math.max(0, a * a - x * x));
		Vector3f joelho = new Vector3f(d).mul(x).add(new Vector3f(frente).mul(h)).add(quadril), tornozelo = new Vector3f(d).mul(longe).add(quadril), atras = new Vector3f(frente).negate();
		m.poe(um, quadril, leva(ce.normalize(), TRAS, new Vector3f(joelho).sub(quadril).normalize(), atras));
		m.poe(dois, joelho, leva(fe.normalize(), TRAS, new Vector3f(tornozelo).sub(joelho).normalize(), atras));
		m.poe(pe, tornozelo, new Quaternionf().rotateX(-ponta));
	}

	/**
	 * andando, correndo, de pe ou agarrando. As pernas seguem os pes que ja estao presos no chao (Observador.passos), e o corpo vai de um pe para o outro.
	 * Devolve quanto o corpo inteiro sai do lugar, na medida da escultura.
	 */
	private static Vector3f solto(Malha m, Observador o, float parte, Quaternionf volta, net.minecraft.world.phys.Vec3 onde, float mexe, float corrida, float ergue, float agarra, boolean pega, float tc, float t, float boca, float respira, float tremor, float desce) {
		float fica = Observador.apoio(corrida), ciclo = Mth.lerp(parte, o.cicloAntes, o.ciclo), corre = mexe * corrida, passeia = mexe * (1 - corrida);
		float giro = Mth.cos(Mth.TWO_PI * (ciclo - 1 + fica)) * mexe;                                 // 1 = a perna direita acabou de cair la na frente
		float apoia = Mth.cos(Mth.TWO_PI * (ciclo - 1 + fica / 2)) * mexe, quica = Mth.cos(2 * Mth.TWO_PI * (ciclo - 1 + fica / 2));   // 1 = o peso esta todo no pe direito / num pe so
		float sobe = agarra * (1 - Mth.clamp((tc - Observador.LEVANTA) / 12, 0, 1)), perto = Mth.clamp((tc - Observador.LEVANTA) / 14, 0, 1);
		Vector3f desvio = new Vector3f(apoia * (0.055F * passeia + 0.02F * corre), -0.03F - 0.11F * passeia - 0.25F * corre - 0.20F * sobe - 0.05F * agarra + quica * (0.028F * passeia - 0.07F * corre), 0);
		float curva = Mth.lerp(parte, o.curvaAntes, o.curva);
		m.gira(m.osso("quadril"), r(-0.34F * curva - 0.05F * passeia - 0.24F * corre - 0.10F * sobe, giro * (0.10F * passeia + 0.17F * corre), -0.045F * apoia));
		m.gira(m.osso("abdomen"), r(-0.30F * curva - 0.07F * (1 - ergue) - 0.05F * passeia - 0.16F * corre - 0.16F * sobe - 0.03F * quica * corre, -0.10F * giro, 0.04F * apoia));
		m.gira(m.osso("peito"), r(-0.26F * curva - 0.13F * (1 - ergue) + 0.07F * ergue - 0.06F * passeia - 0.16F * corre - 0.18F * sobe + 0.02F * respira * (1 + 2 * ergue), -giro * (0.12F * passeia + 0.24F * corre), 0.02F * apoia));
		m.gira(m.osso("pescoco"), r(-0.28F * (1 - 0.7F * ergue) + 0.12F * corre, 0.05F * giro, 0.03F * tremor));
		// a cabeca nao balanca com o corpo: fica presa em quem ele quer, um pouco torta
		m.gira(m.osso("cabeca"), r(0.62F * curva + 0.50F * (1 - ergue) + 0.14F * passeia + 0.42F * corre - 0.12F * perto + 0.05F * boca - (pega ? 0 : desce * 0.5F * ergue), 0.05F * giro, -0.03F * apoia + 0.10F * Mth.sin(t * 0.11F) * mexe + (0.10F + 0.03F * tremor) * perto + 0.012F * tremor + o.inclina));
		m.gira(m.osso("mandibula"), r(0.13F - 0.86F * boca * boca - 0.05F * tremor * boca, 0, 0.03F * tremor * boca));
		for (int s = -1; s < 2; s += 2) {
			int i = s > 0 ? 0 : 1;
			float f = Mth.frac(ciclo + 0.5F * i), u = f / (1 - fica), chao = (f - 1 + fica) / fica;
			var v = o.pe[i] == null ? onde.add(0, 0, 0) : o.peAntes[i].lerp(o.pe[i], parte).subtract(onde);
			Vector3f alvo = o.pe[i] == null ? new Vector3f(s * 0.11F, 0, 0) : volta.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z)).div(TAMANHO);
			float solta = u < 1 ? 1 - u : Math.max(0, chao - 0.55F) / 0.45F;                            // no fim do apoio o calcanhar sobe; no ar o pe volta e cai pelo calcanhar
			float ponta = mexe * (u < 1 ? Mth.lerp(u, 0.75F, -0.28F) : chao < 0.15F ? -0.28F * (1 - chao / 0.15F) : 0.75F * solta * solta);
			alvo.add(0, 0.09F + 0.10F * Math.max(0, ponta), 0.04F * 1).sub(desvio);
			perna(m, s, alvo, ponta);
		}
		for (int s = -1; s < 2; s += 2) {
			float w = -s * Mth.cos(Mth.TWO_PI * (ciclo - 1 + fica) - 0.45F);                              // o braco vai ao contrario da perna, um pouco atrasado
			Vector3f ombro = m.agora[m.osso("peito")].transformPosition(new Vector3f(m.junta[m.osso("braco" + (s > 0 ? "_d" : "_e"))]));
			Vector3f anda = new Vector3f(ombro).add(s * 0.09F, -1.18F + 0.07F * Math.abs(w), -0.12F - 0.55F * w), corrido = new Vector3f(ombro).add(s * (0.15F - 0.07F * w), -0.60F + 0.24F * w, -0.74F - 0.34F * w);
			// as duas maos fecham em volta do peito da pessoa, e levantam junto com ela
			Vector3f peito = new Vector3f(s * 0.17F, (alto(tc) + 1.15F) / TAMANHO + 0.02F * tremor, -2.18F / TAMANHO).sub(desvio);
			Vector3f alvo = entre(entre(anda, corrido, corrida), peito, agarra);
			Vector3f dedo = entre(entre(new Vector3f(0, -1, -0.25F - 0.3F * w), new Vector3f(0, -0.55F + 0.35F * w, -0.8F), corrida), new Vector3f(-s * 0.35F, 0.05F, -1), agarra).normalize();
			Vector3f pal = entre(new Vector3f(-s, 0, 0.3F), new Vector3f(-s, 0, 0.1F), agarra).normalize();
			if (ergue > 0) {                                                                       // de pe, inteiro, com os bracos abertos e as maos para baixo
				alvo.lerp(new Vector3f(ombro).add(s * 0.52F, -0.98F + 0.02F * respira, -0.16F), ergue);
				dedo.lerp(new Vector3f(s * 0.25F, -1, -0.25F), ergue).normalize();
			}
			int i = s > 0 ? 0 : 1;
			float vidro = o.encosta[i] == null ? 0 : Mth.lerp(parte, o.maoAntes[i], o.mao[i]);
			if (vidro > 0) {                                                                       // a palma aberta no vidro, com os dedos para cima
				var v = (o.encostaAntes[i] == null ? o.encosta[i] : o.encostaAntes[i].lerp(o.encosta[i], parte)).subtract(onde);
				float soco = i == 0 ? Mth.lerp(parte, o.socoAntes, o.soco) : 0;
				alvo.lerp(volta.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z)).div(TAMANHO).sub(desvio), vidro);
				dedo.lerp(o.beirada ? new Vector3f(0, 0.92F, -0.40F) : new Vector3f(s * 0.16F, 1, -0.04F), vidro).lerp(new Vector3f(0, 0.05F, -1), soco).normalize();
				pal.lerp(o.beirada ? new Vector3f(s, 0, 0) : new Vector3f(0, 0, -1), vidro).lerp(new Vector3f(0, -1, -0.05F), soco).normalize();
			}
			braco(m, s, Math.max(Math.max(Math.max(0.5F * passeia + corre, agarra), 0.95F * ergue), vidro), alvo, dedo, pal, t, tremor, 0, o.beirada ? -vidro : vidro);
		}
		return desvio;
	}

	@Override
	public void render(Observador o, float giro, float parte, PoseStack p, MultiBufferSource b, int luz) {
		Malha m = malha;
		float espia = Mth.lerp(parte, o.antes, o.agora), t = o.tickCount + parte, lado = espia < 0 ? -1 : 1, q = Math.abs(espia), k = lado * q;
		float respira = Mth.sin(t * 0.07F), tremor = Mth.sin(t * 2.1F) * Mth.sin(t * 0.37F + 1.3F), boca = Mth.lerp(parte, o.bocaAntes, o.boca);
		float tranco = Mth.sin(t * 0.9F) * Mth.sin(t * 0.13F) > 0.86F ? 1 : 0;                                          // um tranco seco, de vez em quando
		var olho = entityRenderDispatcher.camera.getPosition();
		float desce = (float) Math.atan2(o.getY() + 5.5 - olho.y, Math.max(3, Math.hypot(o.getX() - olho.x, o.getZ() - olho.z)));

		m.descansa();
		m.gira(m.osso("quadril"), r(-0.02F, 0, k * 0.05F + 0.008F * Mth.sin(t * 0.05F)));
		m.gira(m.osso("abdomen"), r(-0.07F - 0.012F * respira, 0, k * 0.07F));
		m.gira(m.osso("peito"), r(-0.13F + 0.022F * respira, k * 0.10F, k * 0.09F + 0.004F * tremor));
		m.gira(m.osso("pescoco"), r(-0.30F, 0, k * 0.17F));
		m.gira(m.osso("cabeca"), r(0.50F - desce + 0.05F * boca, -k * 0.10F + tranco * 0.30F * Mth.sin(t * 7.7F), k * (0.17F + 0.10F * boca) + 0.05F * Mth.sin(t * 0.031F) + 0.008F * tremor + tranco * 0.24F));
		m.gira(m.osso("mandibula"), r(0.13F - 0.80F * boca * boca - 0.015F * respira - 0.02F * tremor * boca, 0, 0.05F * boca * Mth.sin(t * 0.11F)));
		for (int s = -1; s < 2; s += 2) {
			String l = s > 0 ? "_d" : "_e";
			m.gira(m.osso("coxa" + l), r(0.09F, 0, -k * 0.05F - s * 0.02F));
			m.gira(m.osso("canela" + l), r(-0.14F, 0, 0));
			m.gira(m.osso("pe" + l), r(0.07F, 0, 0));
		}

		boolean pega = o.cena >= 0, cena = o.solto() && !(o.guiado && o.solta <= 0);
		float solta = cena ? (float) Mth.smoothstep(Mth.lerp(parte, o.soltaAntes, o.solta)) : 0;
		float tc = o.cena + parte, mexe = Mth.lerp(parte, o.andaAntes, o.anda), corrida = Mth.lerp(parte, o.corridaAntes, o.corrida), ergue = Mth.lerp(parte, o.ergueAntes, o.ergue), agarra = pega ? (float) Mth.smoothstep(Mth.clamp((tc - Observador.CHEGA + 6) / 12, 0, 1)) : 0;

		// a quina do tronco que fica do lado dele, e a face dela que quem olha enxerga
		Quaternionf mundo = Axis.YP.rotationDegrees(180 - giro), volta = new Quaternionf(mundo).conjugate();
		Vector3f quina = null, dedos = null, palma = null;
		float melhor = Float.MAX_VALUE;
		var onde = o.getPosition(parte);
		for (int c = 0; c < 4; c++) {
			int cx = c & 1, cz = c >> 1;
			Vector3f v = volta.transform(new Vector3f((float) (o.tronco().getX() + cx - onde.x), 0, (float) (o.tronco().getZ() + cz - onde.z)).div(TAMANHO));
			float nota = lado * v.x + 0.35F * v.z;
			if (nota < melhor) {
				melhor = nota;
				quina = v;
				Vector3f ex = volta.transform(new Vector3f(1 - 2 * cx, 0, 0)), ez = volta.transform(new Vector3f(0, 0, 1 - 2 * cz));
				boolean x = ez.z > ex.z;                                                                                  // a face virada para quem olha tem a palma mais para tras
				dedos = x ? ex : ez;
				palma = x ? ez : ex;
			}
		}
		float segura = o.tronco().equals(net.minecraft.core.BlockPos.ZERO) ? 0 : Mth.clamp(q * 1.6F, 0, 1);
		quina.add(new Vector3f(palma).mul(-0.035F)).add(new Vector3f(dedos).mul(-0.05F)).add(0, 2.36F, 0);
		Vector3f sobe = new Vector3f(dedos).add(0, 0.28F, 0).normalize();
		if (solta < 1) {
			braco(m, 1, lado > 0 ? segura : 0, quina, sobe, palma, t, tremor, tranco, 0);
			braco(m, -1, lado < 0 ? segura : 0, quina, sobe, palma, t, tremor, tranco, 0);
		}
		Vector3f desvio = new Vector3f();
		if (cena) {
			Matrix4f[] espiando = null;
			if (solta < 1) {
				espiando = new Matrix4f[m.agora.length];
				for (int i = 0; i < espiando.length; i++)
					espiando[i] = new Matrix4f(m.agora[i]);
			}
			desvio = solto(m, o, parte, volta, onde, mexe, corrida, ergue, agarra, pega, tc, t, boca, respira, tremor, desce);
			if (espiando != null) {                                                              // de uma pose para a outra, sem pulo
				for (int i = 0; i < espiando.length; i++) {
					Vector3f a = espiando[i].transformPosition(new Vector3f(m.junta[i])), c = m.agora[i].transformPosition(new Vector3f(m.junta[i]));
					m.poe(i, a.lerp(c, solta), espiando[i].getNormalizedRotation(new Quaternionf()).slerp(m.agora[i].getNormalizedRotation(new Quaternionf()), solta));
				}
				desvio.mul(solta);
			}
		}

		p.pushPose();
		p.mulPose(mundo);
		p.scale(TAMANHO, TAMANHO, TAMANHO);
		p.translate(desvio.x, desvio.y, desvio.z);
		int bloco = pega ? tc > Observador.LEVANTA + 20 ? 0xC0 : 0x68 : cena ? Math.max(o.guiado ? 0x80 : 0x58, luz & 0xFFFF) : (luz & 0xFFFF) * 3 / 4, ceu = cena ? 0x90 : (luz >> 16 & 0xFFFF) * 3 / 4;
		m.desenhar(p.last(), b, bloco | ceu << 16, Math.max(luz & 0xFFFF, 0xA0) | luz & 0xFFFF0000, cena || Mth.sin(t * 0.071F) < 0.985F);   // olhos brancos sem brilho: so nao apagam de vez no escuro
		p.popPose();
		super.render(o, giro, parte, p, b, luz);
	}

	/** os bracos passam da caixa dele: nao sumir na beirada da tela */
	@Override
	public boolean shouldRender(Observador o, Frustum f, double x, double y, double z) {
		return o.shouldRender(x, y, z) && f.isVisible(o.getBoundingBox().inflate(o.solto() ? 6 : 2.5));
	}

	@Override
	public ResourceLocation getTextureLocation(Observador o) {
		return PELE;
	}
}

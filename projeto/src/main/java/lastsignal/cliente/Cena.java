package lastsignal.cliente;

import java.lang.reflect.Method;

import lastsignal.Carro;
import lastsignal.Coisas;
import lastsignal.CasaMae;
import lastsignal.Fuga;
import lastsignal.LastSignal;
import lastsignal.Mata;
import lastsignal.Observador;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Os filmes. PEGA: o final de quem entrega o medalhao (ele espera no fim da trilha, vem correndo, agarra, levanta e abre a boca).
 * MOSTRA: depois do poco, ele sai de tras da arvore e se mostra inteiro. PARTIDA: quem joga corre ate a caminhonete e vai embora.
 * E tambem quem vira a cabeca da pessoa para o olho da lagoa.
 */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Cena {
	private static final Method MOVER = ObfuscationReflectionHelper.findMethod(Camera.class, "setPosition", Vec3.class);
	private static final int VE = 54, LADO = 76, COSTAS = Observador.CHEGA + 6, PERTO = Observador.LEVANTA + 20;
	private static final int PEGA = 0, MOSTRA = 1, PARTIDA = 2, MAE = 3, DESABA = 4, VILA = 5, IGREJA = 6, ESTRADA = 7, FIM_DESABA = 172;
	private static int qual;
	private static Fuga.Cenario lugar;
	private static Carro carro;
	private static lastsignal.Mae mae;
	private static net.minecraft.world.entity.animal.Wolf pipoca;
	/** -1 = sem cena */
	static int foi = -1;
	private static Observador ele;
	private static CameraType era;
	private static Vec3 pe;
	private static boolean outroLado;
	private static final java.util.Set<BlockPos> LUZES = new java.util.HashSet<>();
	private static Vec3 alvo;
	private static int olhando;
	private static long antes;

	private record Quadro(Vec3 onde, Vec3 para, double lente, double treme) {
	}

	/** vira a cabeca de quem joga para um ponto, sem trancar o corpo */
	static void olhe(double x, double y, double z) {
		alvo = new Vec3(x, y, z);
		olhando = 56;
		antes = net.minecraft.Util.getMillis();
	}

	static void comecar(String nome, int lado) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel m = mc.level;
		if (m == null || mc.player == null)
			return;
		parar();
		mc.setScreen(null);
		era = mc.options.getCameraType();
		if (!nome.equals("pega") && !nome.equals("agarra")) {
			qual = nome.equals("mostra") ? MOSTRA : nome.equals("mae") ? MAE : nome.equals("desaba") ? DESABA : nome.equals("vila") ? VILA : nome.equals("igreja") ? IGREJA : nome.equals("estrada") ? ESTRADA : PARTIDA;
			outra(m, lado);
			foi = 0;
			return;
		}
		qual = PEGA;
		if (nome.equals("agarra")) {                                                    // na fuga: ele ja alcancou, agarra ali mesmo
			agarra(m, mc.player.position(), lado);
			return;
		}
		pe = Observador.trilha(0);
		ele = new Observador(Coisas.OBSERVADOR.get(), m);
		ele.setId(-770077);
		ele.cena = 0;
		Vec3 v = Observador.trilha(Observador.falta(0)), d = pe.subtract(v);
		ele.moveTo(v.x, v.y, v.z, (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90, 0);
		ele.setOldPosAndRot();
		m.addEntity(ele);
		foi = 0;
		for (double f : new double[] { 1.5, 6, 11, 16 })                                // um resto de luz da lua na trilha, so nesta tela
			luz(m, Observador.trilha(f).add(0, 3.4, 0), f < 3 ? 9 : 7);
	}

	/** lado = para que lado ele esta, em graus */
	private static void agarra(ClientLevel m, Vec3 eu, int lado) {
		double a = Math.toRadians(lado);
		Vec3 f = new Vec3(-Math.sin(a), 0, Math.cos(a)), v = eu.add(f.scale(Observador.falta(Observador.CHEGA)));
		pe = new Vec3(eu.x, Observador.chao(eu.x, eu.z), eu.z);
		ele = new Observador(Coisas.OBSERVADOR.get(), m);
		ele.setId(-770077);
		ele.fica = new Vec3(v.x, pe.y, v.z);
		ele.cena = foi = Observador.CHEGA - 3;
		ele.bocaAntes = ele.boca = 0.75F;
		ele.moveTo(v.x, pe.y, v.z, lado + 180, 0);
		ele.setOldPosAndRot();
		m.addEntity(ele);
		luz(m, pe.add(f.scale(0.5)).add(0, 5, 0), 8);
		luz(m, pe.add(f.scale(-1.5)).add(0, 2.4, 0), 7);
	}

	/** na fuga a cena e em qualquer lugar da mata: a camera nunca fica atras de um tronco */
	private static Vec3 livre(Vec3 de, Vec3 para) {
		var m = Minecraft.getInstance().level;
		var h = m.clip(new net.minecraft.world.level.ClipContext(para, de, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, ele));
		return h.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? de : h.getLocation().lerp(para, 0.12);
	}

	private static void luz(ClientLevel m, Vec3 v, int forca) {
		BlockPos p = BlockPos.containing(v);
		boolean agua = m.getBlockState(p).is(Blocks.WATER);
		if (agua || m.getBlockState(p).isAir()) {
			m.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, agua).setValue(LightBlock.LEVEL, forca), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			LUZES.add(p);
		}
	}

	/** na vila, o lugar da cena vem do servidor */
	static Fuga.Cenario onde;

	/** prepara os dois filmes da fuga */
	private static void outra(ClientLevel m, int lado) {
		ele = new Observador(Coisas.OBSERVADOR.get(), m);
		ele.setId(-770077);
		ele.guiado = true;
		if (qual == VILA) {
			ele.largar();
			ele.setPos(Mata.LAGOA_X, 2, Mata.LAGOA_Z);
		} else if (qual == ESTRADA) {                                                   // o comeco: quem joga chega no proprio carro
			ele.largar();
			ele.setPos(Mata.LAGOA_X, 2, Mata.LAGOA_Z);
			esperou = 0;
			carro = new Carro(Coisas.CARRO.get(), m);
			carro.setId(-770078);
			carro.guiado = true;
			carro.moveTo(vindo(-VIAGEM).x, Mata.CHAO + 1, Carro.FAIXA, 90, 0);
			carro.setOldPosAndRot();
			m.addEntity(carro);
		} else if (qual == IGREJA) {
			ele.largar();
			pe = Observador.NAVE;
			ele.setPos(Observador.corpo(0));
			ele.setYRot(90);
			luz(m, new Vec3(161.5, Mata.CHAO + 6, -61.5), 9);
			luz(m, new Vec3(166.5, Mata.CHAO + 8, -63.5), 8);
		} else if (qual == DESABA) {                                                    // ele nao esta nesta: fica guardado debaixo da terra
			ele.largar();
			ele.setPos(Mata.LAGOA_X, 2, Mata.LAGOA_Z);
			pe = Minecraft.getInstance().player.position();
			for (int i = 0; i < 6; i++)                                                 // um clarao em volta do poco, para se ver a pedra caindo
				luz(m, new Vec3(Mata.LAGOA_X + 0.5 + 5.5 * Math.cos(i * Math.PI / 3 + 0.4), Mata.CHAO - 9.5, Mata.LAGOA_Z + 0.5 + 5.5 * Math.sin(i * Math.PI / 3 + 0.4)), 15);
		} else if (qual == MOSTRA) {
			lugar = lado == 0 || onde == null ? Fuga.cenario(lado) : onde;
			pe = lugar.pessoa();
			if (lugar.volta().isEmpty())
				ele.espiar(lugar.arvore(), pe, 0);
			else {                                                                      // na vila ele vem andando de tras da casa
				ele.largar();
				ele.setPos(volta(0));
				ele.setYRot(giro(volta(0), volta(1)));
			}
			Vec3 d = lugar.pessoa().subtract(lugar.meio()).normalize();
			luz(m, lugar.meio().add(d.scale(3)).add(0, 4.2, 0), 9);
			luz(m, lugar.meio().add(d.scale(8)).add(0, 3.4, 0), 6);
		} else if (qual == MAE) {
			ele.largar();
			ele.setPos(espreita(0));
			ele.setYRot(180);
			mae = new lastsignal.Mae(Coisas.MAE.get(), m);
			mae.setId(-770079);
			mae.setNoGravity(true);
			mae.moveTo(CasaMae.FOGAO.x, CasaMae.FOGAO.y, CasaMae.FOGAO.z, 0, 0);
			mae.yBodyRot = mae.yBodyRotO = mae.yHeadRot = mae.yHeadRotO = 0;
			mae.setOldPosAndRot();
			m.addEntity(mae);
			pipoca = new net.minecraft.world.entity.animal.Wolf(net.minecraft.world.entity.EntityType.WOLF, m);
			pipoca.setId(-770080);
			pipoca.setNoGravity(true);
			pipoca.setVariant(m.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.WOLF_VARIANT).getHolderOrThrow(net.minecraft.world.entity.animal.WolfVariants.RUSTY));
			pipoca.setTame(true, false);
			pipoca.setInSittingPose(true);
			pipoca.moveTo(CasaMae.X + 2.6, CasaMae.Y + 0.07, CasaMae.Z + 5.7, 140, 0);
			pipoca.yBodyRot = pipoca.yBodyRotO = pipoca.yHeadRot = pipoca.yHeadRotO = 140;
			pipoca.setOldPosAndRot();
			m.addEntity(pipoca);
			luz(m, CasaMae.JANELA.add(0, 1.3, 0.9), 8);
			carro = new Carro(Coisas.CARRO.get(), m);
			carro.setId(-770078);
			carro.guiado = true;
			cadeira = null;
			carro.moveTo(CasaMae.X + 34, Mata.CHAO + 1, Carro.FAIXA, 90, 0);
			carro.setOldPosAndRot();
			m.addEntity(carro);
		} else {
			pe = correria(0);
			ele.largar();
			ele.setPos(vem(0));
			carro = new Carro(Coisas.CARRO.get(), m);
			carro.setId(-770078);
			carro.guiado = true;
			carro.desligar(true);
			carro.moveTo(Carro.PARA, Mata.CHAO + 1, Carro.VAGA, 90, 0);
			carro.setOldPosAndRot();
			m.addEntity(carro);
			luz(m, new Vec3(60.5, Mata.CHAO + 5, 136.5), 8);
			luz(m, new Vec3(56.5, Mata.CHAO + 5, 128.5), 8);
			luz(m, new Vec3(38.5, Mata.CHAO + 5.5, 150.5), 7);
		}
		ele.setOldPosAndRot();
		m.addEntity(ele);
	}

	/** um ponto de um caminho feito de retas, a tantos blocos do comeco */
	private static Vec3 linha(double d, double[]... p) {
		for (int i = 1; i < p.length; i++) {
			double l = Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
			if (d <= l || i == p.length - 1) {
				double k = Mth.clamp(d / l, 0, 1);
				return new Vec3(Mth.lerp(k, p[i - 1][0], p[i][0]), 0, Mth.lerp(k, p[i - 1][1], p[i][1]));
			}
			d -= l;
		}
		throw new IllegalArgumentException();
	}

	/** um ponto do caminho do carro: as quinas viram curvas, e as pontas continuam retas */
	private static Vec3 rota(double d, double r, double[]... p) {
		Vec3 s = Vec3.ZERO;
		double soma = 0;
		for (int k = -14; k < 15; k++) {                                                 // o meio pesa mais que as pontas: a curva comeca e acaba de mansinho
			double q = d + k * r * 1.5 / 14, l = 0, peso = 1 + Math.cos(k * Math.PI / 15);
			int i = 1;
			for (; ; i++) {
				l = Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
				if (q <= l || i == p.length - 1)
					break;
				q -= l;
			}
			s = s.add(peso * Mth.lerp(q / l, p[i - 1][0], p[i][0]), 0, peso * Mth.lerp(q / l, p[i - 1][1], p[i][1]));
			soma += peso;
		}
		return s.scale(1 / soma).add(0, Mata.CHAO + 1, 0);
	}

	private static float rumo(double d, double r, double[]... p) {
		return giro(rota(d - 0.4, r, p), rota(d + 0.4, r, p));
	}

	/** da vaga, de re, ate ficar de frente para a porteira; e de la para a estrada */
	private static final double[][] RE = { { Carro.PARA, Carro.VAGA }, { 60.5, Carro.VAGA }, { 60.5, 120 } }, SAIDA = { { 60.5, 129.5 }, { 60.5, Carro.FAIXA }, { 20, Carro.FAIXA } };
	private static final int ENTRA = 60, ARRANCA = 88, VIRA = 124, FOGE = 128;

	/** quem joga, da trilha ate a porta do carro */
	private static Vec3 correria(double t) {
		Vec3 v = linha(Math.min(1, t / ENTRA) * 17.7, new double[] { 60.5, 122 }, new double[] { 55.2, 131.5 }, new double[] { 55.1, 134.9 }, new double[] { Carro.PARA + 0.4, Carro.VAGA + 1.9 });
		return v.add(0, v.z > 127 ? Mata.CHAO + 1 : Observador.chao(v.x, v.z), 0);
	}

	/** ele, pela trilha, ate a estrada; corre atras do carro e desiste no meio do asfalto */
	private static Vec3 vem(double t) {
		double d = Math.max(0, t < 205 ? t * 0.40 - 12 : 70 + 0.40 * 14 * (1 - Math.exp(-(t - 205) / 14)));
		Vec3 v = linha(d, new double[] { 30, 88 }, new double[] { 44, 110 }, new double[] { 60.5, 127 }, new double[] { 60.5, 142 }, new double[] { 56, 149.5 }, new double[] { 20, 150 });
		return v.add(0, v.z > 127 ? Mata.CHAO + 1 : Observador.chao(v.x, v.z), 0);
	}

	/** quantos blocos o carro ja andou na saida: arranca, pega velocidade e, longe dali, vai mais calmo */
	private static double foge(double t) {
		double q = Math.max(0, t - FOGE), k = Mth.clamp((t - 300) / 80, 0, 1);
		return (q < 36 ? 0.01 * q * q : 12.96 + 0.72 * (q - 36)) - 0.22 * (80 * (k * k * k - k * k * k * k / 2) + Math.max(0, t - 380));
	}

	private static float giro(Vec3 de, Vec3 para) {
		return (float) Math.toDegrees(Math.atan2(para.z - de.z, para.x - de.x)) - 90;
	}

	private static void som(String nome, float tom, float volume) {
		Recebe.tocar(nome, tom, volume);
	}

	/** um ponto do caminho em volta da casa, a tantos blocos do comeco, com as quinas arredondadas */
	private static Vec3 volta(double d) {
		Vec3 r = Vec3.ZERO;
		for (int i = -2; i < 3; i++)
			r = r.add(cru(d + i * 0.45));
		r = r.scale(0.2);
		return new Vec3(r.x, Observador.chao(r.x, r.z), r.z);
	}

	private static Vec3 cru(double d) {
		return linha(Math.max(0, d), lugar.volta().stream().map(v -> new double[] { v.x, v.z }).toArray(double[][]::new));
	}

	private static double comprida() {
		double r = 0;
		for (int i = 1; i < lugar.volta().size(); i++)
			r += lugar.volta().get(i).subtract(lugar.volta().get(i - 1)).horizontalDistance();
		return r;
	}

	/** o ponto em que a cabeca dele aparece na quina: ele para ali um instante, olhando */
	private static double aparece() {
		var m = Minecraft.getInstance().level;
		double d = 0, fim = comprida();
		for (; d < fim * 0.7; d += 0.25)
			if (m.clip(new net.minecraft.world.level.ClipContext(lugar.pessoa().add(0, 1.62, 0), volta(d).add(0, 5.2, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, ele)).getType() == net.minecraft.world.phys.HitResult.Type.MISS)
				break;
		return d + 0.3;
	}

	private static double quina;

	/** sai de tras do tronco, vai ate o meio da trilha, se endireita e grita */
	private static void mostra() {
		Vec3 a = lugar.arvore().getBottomCenter(), q = lugar.meio(), p = lugar.pessoa();
		float t = foi;
		Vec3 d = a.subtract(p).multiply(1, 0, 1).normalize(), l = new Vec3(-d.z, 0, d.x);
		int lado = l.dot(q.subtract(a)) < 0 ? -1 : 1;                                         // espia e sai pelo lado da trilha, sem atravessar o tronco
		if (!lugar.volta().isEmpty()) {
			if (foi == 1)
				quina = aparece();
			double fim = comprida(), s = quina * entre(t, 2, 34) + (fim - quina) * entre(t, 54, 124);
			Vec3 v = volta(s), w = volta(s + 0.5);
			ele.guiar(v, t > 34 && t < 56 || s > fim - 1 ? giro(v, p) : giro(v, w), (float) (0.15 * entre(t, 124, 150) + 0.85 * entre(t, 172, 184)), (float) entre(t, 126, 154));
			if (ele.pisou && t < 150) {
				som(SoundEvents.RAVAGER_STEP, 0.5F, 0.8F);
				som(SoundEvents.WARDEN_STEP, 0.6F, 0.8F);
			}
		} else if (t < 58)
			ele.espiar(lugar.arvore(), p, (float) (lado * entre(t, 14, 46)));
		else {
			Vec3 tras = a.add(d.scale(0.78)).add(l.scale(0.52 * lado)), passa = a.add(l.scale(2.0 * lado)).add(d.scale(0.35));
			double k = entre(t, 60, 122), k2 = Math.min(1, k + 0.12);
			Vec3 v = tras.lerp(passa, k).lerp(passa.lerp(q, k), k), w = tras.lerp(passa, k2).lerp(passa.lerp(q, k2), k2);
			v = new Vec3(v.x, Observador.chao(v.x, v.z), v.z);
			float vai = k > 0.80 ? giro(v, p) : giro(v, w);
			ele.guiar(v, vai, (float) (0.15 * entre(t, 124, 150) + 0.85 * entre(t, 172, 184)), (float) entre(t, 122, 152));
			if (ele.pisou && t < 146) {                                                       // o som sai quando o pe bate no chao
				som(SoundEvents.RAVAGER_STEP, 0.5F, 0.8F);
				som(SoundEvents.WARDEN_STEP, 0.6F, 0.8F);
			}
		}
		if (foi == 8 || foi == 28 || foi == 48)
			som(SoundEvents.WARDEN_HEARTBEAT, 0.7F, 1);
		if (foi == 20)
			som("galho", 0.8F, 1);
		if (foi == 58)
			som(SoundEvents.WARDEN_NEARBY_CLOSER, 0.6F, 1);
		if (foi == 116)
			som(SoundEvents.WARDEN_EMERGE, 0.6F, 0.8F);
		if (foi == 172) {
			som(SoundEvents.WARDEN_ROAR, 0.6F, 1);
			som(SoundEvents.GHAST_SCREAM, 0.5F, 0.6F);
		}
	}

	private static void partida() {
		float t = foi;
		var j = Minecraft.getInstance().player;
		float porta = (float) (entre(t, 34, 46) * (1 - entre(t, 64, 70)));
		if (foi < FOGE) {
			double r = 13 * entre(t, ARRANCA, VIRA);
			carro.guiar(rota(r, 2.4, RE), rumo(r, 2.4, RE) + 180, porta);
		} else
			carro.guiar(rota(foge(t), 4, SAIDA), rumo(foge(t), 4, SAIDA), porta);
		carro.frear(foi > VIRA - 14 && foi < FOGE);
		if (foi == 76)                                                                    // o motor pega e os farois acendem
			carro.desligar(false);
		Vec3 v = vem(t), w = vem(t + 1);
		float para = (float) entre(t, 208, 236);
		ele.guiar(v, w.distanceToSqr(v) > 1e-4 ? giro(v, w) : 90, 0.6F + 0.4F * (float) (entre(t, 236, 244) * (1 - entre(t, 264, 272))), para);
		if (foi < 236 && ele.pisou)
			som(SoundEvents.RAVAGER_STEP, 0.55F, foi < 80 ? 0.3F : 0.6F);
		if (foi < ENTRA && foi % 5 == 0)
			som(foi < 36 ? SoundEvents.ROOTED_DIRT_STEP : SoundEvents.GRAVEL_STEP, 0.9F, 0.6F);
		if (foi < ENTRA && foi % 3 == 0)
			j.walkAnimation.setSpeed(0.9F);
		switch (foi) {
			case 6, 26, 46, 100, 130 -> som(SoundEvents.WARDEN_HEARTBEAT, 0.9F, 1);
			case 24 -> Recebe.dizer("q", "partida.1");
			case 36 -> som("porta_carro", 1.3F, 0.4F);
			case 68 -> som("porta_carro", 1, 0.8F);
			case 74 -> Recebe.dizer("q", "partida.2");
			case 112 -> som(SoundEvents.WARDEN_ROAR, 0.7F, 1);
			case VIRA - 4 -> som("freada", 1.25F, 0.2F);
			case 198 -> Recebe.dizer("q", "partida.3");
			case 238 -> som(SoundEvents.WARDEN_ROAR, 0.5F, 0.6F);
			case 288 -> Recebe.dizer("q", "partida.4");
			case 390 -> Recebe.dizer("q", "partida.5");
			case 520 -> Recebe.dizer("q", "partida.6");
			case 622 -> Recebe.dizer("q", "partida.7");
			case 712 -> Recebe.dizer("q", "partida.8");
			case 838 -> Recebe.dizer("q", "partida.9");
			case 930 -> Recebe.dizer("q", "partida.10");
			case Fuga.PARTIDA - 10 -> Recebe.FALAS.clear();
			default -> {
			}
		}
		Vec3 eu = foi < ENTRA ? correria(t) : carro.position();
		float g = foi < ENTRA ? giro(eu, correria(t + 1.5)) : carro.getYRot();
		j.setYRot(g);
		j.setXRot(4);
		j.yBodyRot = j.yHeadRot = g;
		j.setDeltaMovement(Vec3.ZERO);
		if (foi < ENTRA)
			j.walkAnimation.update(0.7F, 1);
		j.setPos(eu);
		j.setInvisible(foi > ENTRA + 1);                                                // sem a sombra dela embaixo do carro
	}

	private static final int DENTRO = CasaMae.SENTOU, FRENTE = DENTRO + 152, PERGUNTA = DENTRO + 326, RESPOSTA = DENTRO + 502, VIDRO = DENTRO + 616, ROSTO = DENTRO + 688, BATE = DENTRO + 832;
	/** da estrada para o quintal */
	private static final double[][] QUINTAL = { { CasaMae.X + 34, Carro.FAIXA }, { CasaMae.CARRO.x, Carro.FAIXA }, { CasaMae.CARRO.x, CasaMae.CARRO.z } };
	private static Vec3 cadeira;

	/** vem pela estrada, freia, vira para o quintal e para */
	private static double quintal(double t) {
		double q = 1 - Mth.clamp(t / CasaMae.PAROU, 0, 1);
		return (CasaMae.X + 34 - CasaMae.CARRO.x + CasaMae.CARRO.z - Carro.FAIXA) * (1 - q * q);
	}

	/** o carro para no quintal; a pessoa desce, vai ate a porta, abre, entra e senta */
	private static void chegando() {
		float t = foi;
		var j = Minecraft.getInstance().player;
		if (foi <= DENTRO) {
			double d = quintal(t);
			carro.guiar(rota(d, 4, QUINTAL), foi >= CasaMae.PAROU ? 0 : rumo(d, 4, QUINTAL), (float) (entre(t, CasaMae.SAI - 12, CasaMae.SAI) * (1 - entre(t, CasaMae.ANDA + 6, CasaMae.ANDA + 14))));
			carro.frear(foi > 34 && foi < CasaMae.PAROU + 4);
		}
		switch (foi) {
			case 40 -> som("freada", 1.1F, 0.2F);
			case CasaMae.PAROU + 6 -> carro.desligar(true);
			case CasaMae.SAI - 12 -> som("porta_carro", 1.3F, 0.4F);
			case CasaMae.ANDA + 13 -> som("porta_carro", 1, 0.7F);
			case CasaMae.ENTRA + 8 -> Recebe.dizer("mae", "mae.1");
			default -> {
			}
		}
		j.setInvisible(foi < CasaMae.SAI);
		if (foi >= DENTRO + 2)
			return;
		Vec3 eu = CasaMae.entrando(t);
		double andou = eu.distanceTo(CasaMae.entrando(t - 1));
		if (j.isPassenger()) {                                                            // o jogo ja a pos na cadeira: aqui ela so escorrega ate la
			if (cadeira == null)
				cadeira = j.position();
			j.setPos(eu.lerp(cadeira, entre(t, CasaMae.SENTA, DENTRO - 4)));
		} else
			j.setPos(eu);
		float quer = andou > 0.01 ? giro(CasaMae.entrando(t - 1), eu) : foi < CasaMae.ANDA + 4 ? -90 : foi < CasaMae.ENTRA + 4 ? 0 : 0;
		float g = foi < CasaMae.SAI ? -90 : j.getYRot() + Mth.wrapDegrees(quer - j.getYRot()) * 0.25F;
		j.setYRot(g);
		j.setXRot(6);
		j.yBodyRot = j.yHeadRot = g;
		j.setDeltaMovement(Vec3.ZERO);
		j.walkAnimation.update((float) Math.min(0.7, andou * 5), 0.5F);
		if (foi == CasaMae.ABRE - 2)
			j.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		if (andou > 0.03 && foi % 7 == 0)
			som(foi < CasaMae.ENTRA + 4 ? SoundEvents.GRAVEL_STEP : SoundEvents.WOOD_STEP, 0.9F, 0.5F);
	}


	/** ele, agachado do lado de fora da janela da cozinha; sobe ate os olhos aparecerem */
	private static Vec3 espreita(double t) {
		return CasaMae.JANELA.add(0, -8.6 + 1.6 * entre(t, RESPOSTA + 40, VIDRO - 10) + 2.14 * entre(t, ROSTO, ROSTO + 46), 1.15);
	}

	/** os seis vidros da janela, do lado da mao direita dele para o outro */
	private static BlockPos vidro(int i) {
		return BlockPos.containing(CasaMae.JANELA).offset(new int[] { 1, 0, 1, 0, -1, -1 }[i], new int[] { 0, 0, -1, -1, 0, -1 }[i], 0);
	}

	private static final java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> VIDROS = new java.util.HashMap<>();

	/** o primeiro vidro racha tanto (0 a 9), e os seguintes um pouco menos */
	private static void trinca(int quanto, int vidros) {
		var m = Minecraft.getInstance().level;
		for (int i = 0; i < vidros; i++) {
			m.destroyBlockProgress(-770100 - i, vidro(i), Math.max(1, quanto - i));
			for (int k = 0; k < 5; k++)
				m.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), vidro(i).getX() + m.random.nextDouble(), vidro(i).getY() + m.random.nextDouble(), vidro(i).getZ() + 0.35, 0, 0, -0.05);
		}
		som(SoundEvents.GLASS_HIT, 0.5F, 1);
		som(SoundEvents.GLASS_BREAK, 1.7F, 0.35F);
	}

	private static void quebra() {
		var mc = Minecraft.getInstance();
		for (int i = 0; i < 6; i++) {
			BlockPos p = vidro(i);
			mc.level.destroyBlockProgress(-770100 - i, p, -1);
			VIDROS.put(p, mc.level.getBlockState(p));
			mc.level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			for (int k = 0; k < 26; k++)                                                      // os cacos voam para dentro da cozinha
				mc.level.addParticle(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, new net.minecraft.world.item.ItemStack(k % 3 == 0 ? net.minecraft.world.item.Items.WHITE_STAINED_GLASS : net.minecraft.world.item.Items.LIGHT_BLUE_STAINED_GLASS)), p.getX() + mc.level.random.nextDouble(), p.getY() + mc.level.random.nextDouble(), p.getZ() + 0.4, (mc.level.random.nextDouble() - 0.5) * 0.3, mc.level.random.nextDouble() * 0.2, -0.15 - 0.45 * mc.level.random.nextDouble());
		}
	}

	/** o cafe na casa da mae: ela serve, pergunta se esta tudo bem, volta para o fogao, e ele esta la fora olhando */
	private static void cozinha() {
		float t = foi;
		var j = Minecraft.getInstance().player;
		chegando();
		Vec3 de = mae.position(), fogao = CasaMae.FOGAO, mesa = CasaMae.SERVE, canto = new Vec3(fogao.x + 0.6, fogao.y, mesa.z);
		double vai = entre(t, DENTRO + 14, DENTRO + 50), volta = entre(t, RESPOSTA + 34, RESPOSTA + 80);
		Vec3 v = volta > 0 ? mesa.lerp(canto, volta).lerp(canto.lerp(fogao, volta), volta) : fogao.lerp(canto, vai).lerp(canto.lerp(mesa, vai), vai);
		double andou = v.subtract(de).horizontalDistance();
		mae.setPos(v);
		mae.setDeltaMovement(Vec3.ZERO);
		mae.walkAnimation.update((float) Math.min(1, andou * 7), 0.4F);
		float quer = andou > 0.012 ? giro(de, v) : volta > 0 || foi < CasaMae.ENTRA + 4 ? 0 : giro(v, j.position());
		mae.yBodyRotO = mae.yBodyRot;
		mae.yHeadRotO = mae.yHeadRot;
		mae.yBodyRot += Mth.wrapDegrees(quer - mae.yBodyRot) * 0.2F;
		mae.yHeadRot = mae.yBodyRot;
		mae.setYRot(mae.yBodyRot);
		mae.setXRot(foi > DENTRO + 50 && volta <= 0 ? 6 : 14);
		Vec3 ve = foi < VIDRO ? j.position() : CasaMae.JANELA;                              // ele olha para quem chegou; depois, para a janela
		pipoca.yHeadRotO = pipoca.yHeadRot;
		pipoca.yHeadRot += Mth.wrapDegrees(giro(pipoca.position(), ve) - pipoca.yHeadRot) * 0.15F;
		pipoca.setInSittingPose(foi < VIDRO + 10);
		if (foi == CasaMae.ENTRA + 20 || foi == CasaMae.ENTRA + 34)
			som(SoundEvents.WOLF_AMBIENT, 1, 0.6F);
		if (foi == VIDRO + 14 || foi == ROSTO + 30)
			som(SoundEvents.WOLF_GROWL, 0.9F, 0.8F);
		mae.serveAntes = mae.serve;
		mae.serve = (float) (entre(t, DENTRO + 54, DENTRO + 66) * (1 - entre(t, DENTRO + 108, DENTRO + 122)));
		mae.afligeAntes = mae.aflige;
		mae.aflige = (float) (entre(t, PERGUNTA - 4, PERGUNTA + 14) * (1 - entre(t, RESPOSTA + 16, RESPOSTA + 34)));
		mae.bule = foi < FRENTE + 60;
		float toque = 0.10F * Mth.sin(t * 0.045F);
		double sobe = entre(t, ROSTO, ROSTO + 46), recua = entre(t, BATE - 16, BATE - 4), fura = Mth.clamp((t - BATE + 3) / 5, 0, 1);
		ele.socoAntes = ele.soco;
		ele.soco = (float) recua;
		for (int i = 0; i < 2; i++) {                                                     // primeiro uma mao no vidro, depois a outra, e so entao o rosto
			ele.encostaAntes[i] = ele.encosta[i];
			ele.encosta[i] = CasaMae.JANELA.add(i == 0 ? 0.92 : -0.92, i == 0 ? -0.27 : -0.15, 0.17).add((i == 0 ? 0.12 : -0.12) * sobe, 0.30 * sobe, 0);
			if (i == 0)                                                                       // recua o braco e atravessa o vidro
				ele.encosta[0] = ele.encosta[0].add(0.10 * recua, 0.25 * recua, 0.75 * recua).add(-0.05 * fura, -0.20 * fura, -2.6 * fura);
			ele.maoAntes[i] = ele.mao[i];
			ele.mao[i] = (float) entre(t, VIDRO + 34 * i, VIDRO + 14 + 34 * i);
		}
		ele.guiar(espreita(t), 180, 0.10F * (float) entre(t, ROSTO + 40, BATE) + (foi >= BATE ? 0.9F : 0), 0);
		ele.inclina = (float) entre(t, ROSTO + 60, ROSTO + 116) * 0.55F + toque * 0.2F;
		if (andou > 0.02 && foi % 8 == 0)
			som(SoundEvents.WOOD_STEP, 1.1F, 0.25F);
		if (foi >= DENTRO && foi < BATE && foi % 30 == 4)
			som(SoundEvents.SMOKER_SMOKE, 1, 0.25F);
		switch (foi) {
			case DENTRO + 62, DENTRO + 84 -> som(SoundEvents.BOTTLE_EMPTY, 0.8F, 0.6F);
			case FRENTE -> Recebe.dizer("q", "mae.2");
			case PERGUNTA -> Recebe.dizer("mae", "mae.3");
			case RESPOSTA -> Recebe.dizer("q", "mae.4");
			case VIDRO + 30, ROSTO - 6, ROSTO + 24, ROSTO + 54, ROSTO + 84, ROSTO + 114 -> som(SoundEvents.WARDEN_HEARTBEAT, 0.6F, 1);
			case VIDRO + 12, VIDRO + 46 -> {                                                  // a palma bate no vidro
				som(SoundEvents.GLASS_HIT, 0.45F, 1);
				som(SoundEvents.HONEY_BLOCK_PLACE, 0.5F, 0.5F);
			}
			case ROSTO + 66 -> trinca(2, 1);                                                  // a mao aperta e o vidro trinca, cada vez mais
			case ROSTO + 92 -> trinca(4, 2);
			case ROSTO + 110 -> trinca(6, 4);
			case BATE - 14 -> trinca(8, 6);
			case BATE -> {
				Recebe.FALAS.clear();
				som(SoundEvents.WARDEN_ROAR, 0.55F, 1);
				som(SoundEvents.GHAST_SCREAM, 0.5F, 0.7F);
				som(SoundEvents.GLASS_BREAK, 0.6F, 1);
				som(SoundEvents.GLASS_BREAK, 0.9F, 1);
				quebra();
			}
			default -> {
			}
		}
		if (foi < DENTRO + 2)
			return;
		j.setYRot(0);
		j.setXRot(foi > DENTRO && foi < FRENTE - 40 ? 14 : 4);
		j.yBodyRot = j.yHeadRot = 0;
		j.setDeltaMovement(Vec3.ZERO);
	}

	private static Quadro cozinhaQuadro(double t, float parte) {
		double x = CasaMae.X, y = CasaMae.Y, z = CasaMae.Z;
		Vec3 ela = mae.getPosition(parte).add(0, 1.38, 0), eu = CasaMae.CADEIRA.add(0, 0.95, 0), v = CasaMae.JANELA;
		if (t < CasaMae.SAI - 14)                                                     // o carro sai da estrada e para no quintal, ainda cedo
			return new Quadro(new Vec3(x - 16 + 1.8 * entre(t, 0, CasaMae.PAROU), y + 3.4, z - 12), new Vec3(x, y + 2.0, z - 8).lerp(new Vec3(x - 0.5, y + 1.4, z - 4), entre(t, 40, 110)), 66, 0);
		Vec3 quem = Minecraft.getInstance().player.getPosition(parte);
		if (t < CasaMae.ANDA + 8)                                                     // a pessoa desce
			return new Quadro(new Vec3(x + 3.0, y + 1.7, z - 2.6), new Vec3(x - 1.2, y + 1.0, z - 5.7), 62, 0.15);
		if (t < CasaMae.ENTRA + 4)                                                    // vai ate a porta e abre
			return new Quadro(new Vec3(x + 6.4, y + 1.9, z - 7.4), quem.lerp(new Vec3(x + 2.5, y, z), 0.4).add(0, 1.2, 0), 58, 0.15);
		if (t < DENTRO)                                                               // la de dentro: ela entra e senta
			return new Quadro(new Vec3(x - 3.3, y + 1.75, z + 5.0), quem.add(0, 1.05, 0), 64, 0);
		if (t < DENTRO + 100)                                                         // a cozinha inteira
			return new Quadro(new Vec3(x + 4.3 - 0.3 * entre(t, DENTRO, FRENTE), y + 2.35, z + 1.7), new Vec3(x - 0.4, y + 1.15, z + 6), 72, 0);
		if (t < FRENTE)                                                               // pelos olhos de quem joga
			return new Quadro(eu, ela.add(0, -0.08, 0), 56, 0);
		if (t < PERGUNTA)                                                             // quem joga, com a xicara na frente
			return new Quadro(new Vec3(x - 0.9 + 0.3 * entre(t, FRENTE, PERGUNTA), y + 1.75, z + 6.3), eu.add(0, -0.1, 0), 50, 0);
		if (t < RESPOSTA)
			return new Quadro(eu, ela, Mth.lerp(entre(t, PERGUNTA, RESPOSTA), 52, 40), 0);
		double k = 0.62 * entre(t, VIDRO - 34, VIDRO + 30) + 0.38 * entre(t, ROSTO, BATE);                                                   // por tras da cadeira: ela sai da frente da janela
		return new Quadro(new Vec3(x + 1.75 - 0.3 * k, y + 2.0 + 0.1 * k, z + 1.6 + 1.9 * k), new Vec3(v.x, v.y + Mth.lerp(k, -0.35, 0.42), v.z), Mth.lerp(k, 62, 24), t >= BATE ? 0.8 : 0);
	}

	/** a camera rente ao chao nunca entra num degrau do terreno */
	private static Vec3 noChao(Vec3 v, double alto) {
		double y = v.y;
		for (int i = 0; i < 9; i++)
			y = Math.max(y, Observador.chao(v.x + (i % 3 - 1) * 0.4, v.z + (i / 3 - 1) * 0.4));
		return new Vec3(v.x, y + alto, v.z);
	}

	private static Quadro mostraQuadro(double t, float parte) {
		Vec3 a = lugar.arvore().getBottomCenter(), q = lugar.meio(), p = lugar.pessoa(), d = p.subtract(q).multiply(1, 0, 1).normalize(), e = ele.getPosition(parte);
		if (t < 58)                                                                   // pelos olhos: alguma coisa espia de tras do tronco
			return new Quadro(null, lugar.volta().isEmpty() ? a.lerp(e, 0.6).add(0, 4.4, 0) : volta(quina).lerp(q, 0.25 * (1 - entre(t, 10, 50))).add(0, 4.4, 0), Mth.lerp(entre(t, 10, 50), 70, 34), 0.15);
		if (t < 124)                                                                  // rente ao chao da trilha: ele sai
			return new Quadro(noChao(q.add(d.scale(7.2)), 1.0), e.lerp(q, 0.2).add(0, Mth.lerp(entre(t, 58, 120), 3.3, 2.9), 0), Mth.lerp(entre(t, 58, 120), 68, 76), 0.25);
		if (t < 170) {                                                                // dos pes a cabeca
			double k = entre(t, 124, 168);
			return new Quadro(noChao(q.add(d.scale(6.4)), 1.0).lerp(noChao(q.add(d.scale(5.8)), 1.8), k), e.add(0, Mth.lerp(k, 1.0, 4.6), 0), Mth.lerp(k, 56, 62), 0.2);
		}
		if (t < 206)                                                                  // o rosto, gritando
			return new Quadro(q.add(d.scale(3.0)).add(0, 4.6, 0), e.add(0, 5.35, 0), Mth.lerp(entre(t, 170, 200), 58, 44), 2.4 * entre(t, 172, 178));
		return new Quadro(null, e.add(0, 3.6, 0), 66, 1.0);
	}

	private static Quadro partidaQuadro(double t, float parte) {
		double y = Mata.CHAO + 1;
		Vec3 e = ele.getPosition(parte), c = carro.getPosition(parte), eu = Minecraft.getInstance().player.getPosition(parte);
		if (t < 36)                                                                   // do estacionamento: a pessoa sai da mata, correndo
			return new Quadro(new Vec3(56.6, y + 0.8, 138.4), eu.add(0, 1.3, 0), Mth.lerp(entre(t, 0, 36), 50, 66), 0.7);
		if (t < 84)                                                                   // do lado da porta
			return new Quadro(new Vec3(48.9, y + 1.7, 138.2), new Vec3(51.5, y + 0.9, 133.6), 62, 0.4);
		if (t < 130)                                                                  // da porteira: ele sai de re, e o outro vem pela trilha
			return new Quadro(new Vec3(63.2, y + 1.9, 138.8), c.lerp(new Vec3(60, y, 122), 0.35).add(0, 1.4, 0), 66, 0.5 + 0.6 * entre(t, 108, 118));
		if (t < 178)                                                                  // da estrada: o carro estoura pela porteira
			return new Quadro(new Vec3(66.5, y + 1.2, 154.2), c.lerp(e, 0.25).add(0, 1.3, 0), 60, 0.8);
		if (t < 218)                                                                  // preso ao carro, olhando para tras
			return new Quadro(c.add(-4.4, 2.1, 2.7), c.add(2.6, 1.3, -0.2), 72, 0.7);
		if (t < 276)                                                                  // ele para no asfalto, inteiro, e o carro some na neblina
			return new Quadro(e.add(8.2, 1.2 + 0.9 * entre(t, 218, 276), 2.0), e.add(-6, 4.4, -0.6), 70, 0.3);
		if (t < 390)                                                                  // do lado de quem dirige, com a mata passando
			return new Quadro(c.add(-2.4 + 2.2 * entre(t, 276, 390), 1.7, 4.4), c.add(-0.3, 1.4, 0), 58, 0.25);
		if (t < 520)                                                                  // atras do carro
			return new Quadro(c.add(8.6 - 1.6 * entre(t, 390, 520), 2.7, 1.4), c.add(-7, 0.9, 0), 62, 0.25);
		if (t < 622)                                                                  // ele passa por quem olha da beira da estrada
			return new Quadro(new Vec3(rota(foge(566), 4, SAIDA).x, y + 1.3, 156.4), c.add(0, 1.1, 0), 58, 0.15);
		if (t < 712)                                                                  // de frente, pelo para-brisa
			return deFrente(c, t, 622, 712);
		if (t < 838)                                                                  // de perto, na janela
			return naJanela(c, t, 712, 838);
		if (t < 930)
			return new Quadro(c.add(7.8, 3.6 + 0.8 * entre(t, 838, 930), -2.2), c.add(-6, 0.8, 0.3), 62, 0.2);
		return new Quadro(c.add(-3.4 + 2.4 * entre(t, 930, 1036), 1.6, 4.6), c.add(-0.2, 1.3, 0), 56, 0.2);
	}

	/** o carro sempre vai para oeste nas duas viagens: a camera anda na frente dele, olhando para tras */
	private static Quadro deFrente(Vec3 c, double t, double a, double b) {
		return new Quadro(c.add(-6.4 + 0.9 * entre(t, a, b), 1.75, 1.5), c.add(0, 1.25, 0.2), 48, 0.2);
	}

	private static Quadro naJanela(Vec3 c, double t, double a, double b) {
		return new Quadro(c.add(-1.9 + 0.5 * entre(t, a, b), 1.72, 3.1), c.add(0.05, 1.45, 0.2), 50, 0.2);
	}

	static void parar() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null)
			for (BlockPos p : LUZES)
				if (mc.level.getBlockState(p).is(Blocks.LIGHT))
					mc.level.setBlock(p, (mc.level.getBlockState(p).getValue(LightBlock.WATERLOGGED) ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		LUZES.clear();
		if (mc.level != null) {
			VIDROS.forEach((p, e) -> mc.level.setBlock(p, e, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
			for (int i = 0; qual == MAE && i < 6; i++)
				mc.level.destroyBlockProgress(-770100 - i, vidro(i), -1);
		}
		VIDROS.clear();
		if (ele != null && mc.level != null)
			mc.level.removeEntity(ele.getId(), Entity.RemovalReason.DISCARDED);
		if (carro != null && mc.level != null)
			mc.level.removeEntity(carro.getId(), Entity.RemovalReason.DISCARDED);
		if (mae != null && mc.level != null)
			mc.level.removeEntity(mae.getId(), Entity.RemovalReason.DISCARDED);
		if (pipoca != null && mc.level != null)
			mc.level.removeEntity(pipoca.getId(), Entity.RemovalReason.DISCARDED);
		carro = null;
		mae = null;
		pipoca = null;
		if ((qual == PARTIDA || qual == ESTRADA || qual == MAE) && mc.player != null)
			mc.player.setInvisible(false);		if (foi >= 0 && era != null)
			mc.options.setCameraType(era);
		ele = null;
		foi = -1;
		olhando = 0;
	}

	private static void som(SoundEvent s, float tom, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, tom, volume));
	}

	private static boolean dentro(double t) {                                          // pelos olhos de quem joga
		return qual == PEGA ? t < VE || t >= PERTO : qual == MOSTRA && (t < 58 || t >= 206) || qual == IGREJA && t >= DE_PE || qual == ESTRADA && t >= lastsignal.Missao.VINDA - 14;
	}

	@SubscribeEvent
	public static void tique(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.isPaused())
			return;
		if (olhando > 0)
			olhando--;
		if (foi < 0)
			return;
		if (mc.player == null || mc.level == null || ele == null || ele.level() != mc.level) {
			parar();
			return;
		}
		if (qual == ESTRADA && foi == 1 && esperou++ < 700 && !(chegouMata(mc.level) && esperou > 30))
			return;                                                                      // a estrada ainda esta chegando: a tela espera no escuro
		foi++;
		if (qual == ESTRADA && foi == 2)
			Celular.pedir("vinda");                                                       // agora sim o filme comecou: o servidor conta junto
		mc.options.setCameraType(dentro(foi) ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
		var j = mc.player;
		if (qual != PEGA) {
			if (qual == PARTIDA)
				partida();
			else if (qual == MAE)
				cozinha();
			else if (qual == VILA)
				vila();
			else if (qual == ESTRADA)
				estrada();
			else if (qual == IGREJA) {
				igreja();
				j.setYRot(-90);
				j.setXRot(-8);
				j.yBodyRot = j.yHeadRot = -90;
				j.setDeltaMovement(Vec3.ZERO);
				j.setPos(pe);
			} else if (qual == DESABA) {
				j.setDeltaMovement(Vec3.ZERO);
				j.setPos(pe);
			}
			else {
				mostra();
				Vec3 d = ele.position().subtract(pe);
				float g = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
				j.setYRot(g);
				j.setXRot(-8);
				j.yBodyRot = j.yHeadRot = g;
				j.setDeltaMovement(Vec3.ZERO);
				j.setPos(pe);
			}
			if (qual == DESABA && foi == FIM_DESABA - 2) {                                    // volta para os olhos dela ja virada para o olho
				parar();
				olhe(Mata.LAGOA_X + 0.5, Mata.CHAO - 13, Mata.LAGOA_Z + 0.5);
				return;
			}
			if (foi >= (qual == ESTRADA ? lastsignal.Missao.VINDA : qual == IGREJA ? lastsignal.Missao.ENTRADA + 8 : qual == VILA ? lastsignal.Missao.CHEGADA : qual == DESABA ? 9999 : qual == MOSTRA ? Fuga.MOSTRA : qual == MAE ? Fuga.MAE + 2 : Fuga.PARTIDA) - 2)
				parar();
			return;
		}
		Vec3 d = ele.position().subtract(pe);
		float giro = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		j.setYRot(giro);
		j.setXRot(foi > PERTO ? 0 : -6);
		j.yBodyRot = j.yHeadRot = giro;
		j.setDeltaMovement(Vec3.ZERO);
		j.setPos(pe.x, pe.y + Homem.alto(foi), pe.z);
		if (foi == 4 || foi == 24)
			som(SoundEvents.WARDEN_HEARTBEAT, 0.7F, 1);
		if (foi == Observador.CORRE - 6) {
			som(SoundEvents.WARDEN_ROAR, 0.7F, 1);
			som(SoundEvents.RAVAGER_ROAR, 0.5F, 0.8F);
		}
		if (foi > Observador.CORRE && foi < Observador.CHEGA) {                          // cada passada bate no chao
			if (ele.pisou) {
				float perto = 1 - (float) Observador.falta(foi) / 24;
				som(SoundEvents.RAVAGER_STEP, 0.55F, 0.5F + 0.5F * perto);
				som(SoundEvents.WARDEN_STEP, 0.7F, 0.5F + 0.5F * perto);
			}
		}
		if (foi == Observador.CHEGA + 2) {
			som(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.5F, 1);
			som(SoundEvents.WARDEN_ATTACK_IMPACT, 0.6F, 1);
			som(SoundEvents.PLAYER_HURT, 0.8F, 1);
		}
		if (foi == Observador.LEVANTA)
			som(SoundEvents.WARDEN_NEARBY_CLOSEST, 0.6F, 1);
		if (foi == Observador.BOCA) {
			som(SoundEvents.WARDEN_ROAR, 0.55F, 1);
			som(SoundEvents.GHAST_SCREAM, 0.5F, 0.7F);
		}
		if (foi == Observador.FECHA - 1) {
			som(SoundEvents.WARDEN_SONIC_BOOM, 0.5F, 1);
			som(SoundEvents.PLAYER_BIG_FALL, 0.5F, 1);
		}
		if (foi > Observador.FECHA + 12)
			parar();
	}

	private static double entre(double t, double a, double b) {
		return Mth.smoothstep(Mth.clamp((t - a) / (b - a), 0, 1));
	}

	private static Quadro quadro(double t, float parte) {
		if (qual != PEGA)
			return qual == ESTRADA ? estradaQuadro(t, parte) : qual == IGREJA ? igrejaQuadro(t, parte) : qual == VILA ? vilaQuadro(t) : qual == DESABA ? desabaQuadro(t) : qual == MOSTRA ? mostraQuadro(t, parte) : qual == MAE ? cozinhaQuadro(t, parte) : partidaQuadro(t, parte);
		Vec3 e = ele.getPosition(parte), eu = pe.add(0, Homem.alto((float) t), 0), f = e.subtract(pe).multiply(1, 0, 1).normalize(), l = new Vec3(-f.z, 0, f.x);
		if (t < VE)                                                                   // la no fim da trilha, parado
			return new Quadro(null, e.add(0, 4.2, 0), Mth.lerp(entre(t, 8, Observador.CORRE), 70, 46), 0.15 + 0.5 * entre(t, Observador.CORRE - 6, Observador.CORRE));
		if (t < LADO) {                                                               // do lado dele, rente ao chao
			Vec3 a = e.add(f.scale(-3.6)).add(l.scale(4.3));
			return new Quadro(new Vec3(a.x, e.y + 1.5, a.z), e.add(0, 3.0, 0), 74, 1.2);
		}
		if (t < COSTAS)                                                               // por cima do ombro de quem joga
			return new Quadro(pe.add(f.scale(-2.5)).add(l.scale(-1.15)).add(0, 1.9, 0), e.add(0, Mth.lerp(entre(t, LADO, COSTAS), 3.4, 4.4), 0), 66, 0.5 + 1.8 * entre(t, LADO, Observador.CHEGA));
		if (t < PERTO) {                                                              // de lado: ele agarra e levanta
			double q = entre(t, COSTAS, PERTO);
			Vec3 de = pe.add(f.scale(1.1 - 0.8 * q)).add(l.scale(6.2 - 1.0 * q)).add(0, 1.5 + 0.9 * q, 0), para = pe.add(f.scale(1.1)).add(0, 2.6 + 1.2 * q, 0);
			if (ele.fica != null) {                                                       // do lado que estiver mais aberto
				Vec3 a = livre(de, para), b = livre(de.add(l.scale(-2 * (6.2 - 1.0 * q))), para);
				if (t < COSTAS + 1.5)
					outroLado = b.distanceTo(para) > a.distanceTo(para) + 0.5;
				de = outroLado ? b : a;
			}
			return new Quadro(de, para, 62, 0.35);
		}
		return new Quadro(null, e.add(f.scale(-0.9)).add(0, 5.2, 0), Mth.lerp(entre(t, PERTO, Observador.FECHA), 62, 38), 0.6 + 2.6 * entre(t, Observador.BOCA, Observador.FECHA));
	}

	/** a chegada na vila: das primeiras casas ate a igreja, e a torre acima ate o sino; depois volta para onde a pessoa esta */
	private static Quadro vilaQuadro(double t) {
		double anda = entre(t, 0, 150), sobe = entre(t, 96, 178), y = Mata.CHAO;
		Vec3 de = new Vec3(96.5 + 39.5 * anda, y + 3.0 + 3.9 * entre(t, 8, 62) + 8.4 * sobe, -63.5), sino = new Vec3(147.5, y + 16.3, -63.5);
		Vec3 para = new Vec3(147.5, y + 3.4 + 3 * entre(t, 30, 100), -63.5).lerp(sino, sobe);
		return new Quadro(de, para, Mth.lerp(entre(t, 150, 236), 66, 40), 0.25);
	}

	private static void vila() {
		if (foi == 2)
			som(SoundEvents.AMBIENT_CAVE.value(), 0.6F, 0.7F);
		if (foi == 96)
			som(SoundEvents.WARDEN_HEARTBEAT, 0.7F, 0.7F);
		Minecraft.getInstance().player.setDeltaMovement(Vec3.ZERO);
	}

	private static int esperou;
	private static final int ESTACIONA = 150, SAI = 178, ANDA = 188, CHEGA = 218;
	private static final int VIAGEM = lastsignal.Missao.VIAGEM, FICA = lastsignal.Missao.VINDA - VIAGEM - 14;
	/** a velocidade na estrada, e o comeco de cada fala da viagem, em tiques */
	private static final double CORRE = 0.72;
	private static final int[] CONTA = { 24, 100, 222, 351, 442, 554, 673, 807, 917, 1042 };
	private static final double[][] VINDO = { { 120 + CORRE * VIAGEM, Carro.FAIXA }, { 60.5, Carro.FAIXA }, { 60.5, Carro.VAGA }, { Carro.PARA, Carro.VAGA } };
	private static double[] anda;

	/** quantos blocos do caminho o carro ja fez: vem depressa, freia para entrar na porteira e para na vaga */
	private static double feito(double t) {
		if (t < 0)                                                                     // ainda na viagem
			return feito(0) + CORRE * t;
		if (anda == null) {
			double[] a = new double[ESTACIONA + 2];
			for (int i = 1; i < a.length; i++)
				a[i] = a[i - 1] + Mth.lerp(entre(i, 8, 64), CORRE, 0.28) * (1 - entre(i, ESTACIONA - 30, ESTACIONA));
			double inteiro = 59.5 + CORRE * VIAGEM + Carro.FAIXA - Carro.VAGA + 60.5 - Carro.PARA, sobra = inteiro - a[ESTACIONA];
			for (int i = 0; i < a.length; i++)
				a[i] += sobra;
			anda = a;
		}
		int i = (int) Mth.clamp(t, 0, ESTACIONA);
		return Mth.lerp(Mth.clamp(t - i, 0, 1), anda[i], anda[i + 1]);
	}

	private static Vec3 vindo(double t) {
		return rota(feito(t), 4, VINDO);
	}

	private static boolean chegouMata(ClientLevel m) {
		int x = (int) vindo(-VIAGEM).x >> 4;
		for (int i = -4; i < 2; i++)
			for (int z = 8; z < 11; z++)
				if (!m.getChunkSource().hasChunk(x + i, z))
					return false;
		return true;
	}

	/** quem joga, da porta do carro ate o meio do estacionamento */
	private static Vec3 aPe(double t) {
		return linha(entre(t, ANDA, CHEGA) * 2.3, new double[] { Carro.PARA + 0.4, Carro.VAGA + 1.9 }, new double[] { Fuga.CHEGOU.x, Fuga.CHEGOU.z }).add(0, Mata.CHAO + 1, 0);
	}

	/** o comeco do jogo: o carro vem pela estrada, a porteira se abre, ele entra e para no estacionamento; a pessoa desce e lembra do detector */
	private static void estrada() {
		int f = foi - VIAGEM;
		float t = f;
		var j = Minecraft.getInstance().player;
		carro.guiar(vindo(t), rumo(feito(t), 4, VINDO), (float) (entre(t, SAI - 12, SAI) * (1 - entre(t, ANDA + 10, ANDA + 18))));
		carro.frear(f > 14 && f < 60 || f > ESTACIONA - 30 && f < ESTACIONA + 6);
		for (int i = 0; i < CONTA.length; i++)
			if (foi == CONTA[i])
				Recebe.dizer("q", "viagem." + (i + 1));
		Vec3 eu = aPe(t), segue = aPe(t + 2);
		double andou = eu.distanceTo(aPe(t - 1));
		float quer = andou > 0.01 && segue.distanceToSqr(eu) > 1e-4 ? giro(eu, segue) : f < ANDA + 4 ? 0 : giro(eu, new Vec3(Carro.PARA, 0, Carro.VAGA)), g = f < SAI ? carro.getYRot() : j.getYRot() + Mth.wrapDegrees(quer - j.getYRot()) * 0.25F;
		j.setInvisible(f < SAI);
		j.setPos(f < SAI ? carro.position() : eu);                                        // vai junto com o carro, para a mata ir chegando
		j.setDeltaMovement(Vec3.ZERO);
		j.walkAnimation.update((float) Math.min(0.7, andou * 5), 0.5F);
		j.setYRot(g);
		j.setXRot(8);
		j.yBodyRot = j.yHeadRot = g;
		if (andou > 0.03 && foi % 8 == 0)
			som(SoundEvents.GRAVEL_STEP, 0.9F, 0.5F);
		switch (f) {
			case 10 -> Recebe.dizer("q", "vinda.1");
			case 34 -> som("freada", 1.15F, 0.2F);
			case 46 -> som(SoundEvents.FENCE_GATE_OPEN, 0.5F, 0.9F);
			case 50 -> som(SoundEvents.WOODEN_DOOR_OPEN, 0.5F, 0.7F);
			case ESTACIONA + 8 -> carro.desligar(true);
			case SAI - 12 -> som("porta_carro", 1.3F, 0.4F);
			case ANDA + 17 -> som("porta_carro", 1, 0.7F);
			case ANDA + 24 -> Recebe.dizer("q", "vinda.2");
			default -> {
			}
		}
	}

	/** a viagem, um plano para cada parte da historia do cachorro */
	private static Quadro viagemQuadro(double t, Vec3 c) {
		double y = Mata.CHAO + 1;
		if (t < CONTA[1] - 4)                                                         // do alto, atras: a estrada vazia e a mata dos dois lados
			return new Quadro(c.add(13 - 4 * entre(t, 0, CONTA[1]), 5.6 - 2.4 * entre(t, 0, CONTA[1]), 2.2), c.add(-6, 0.9, 0), 62, 0.2);
		if (t < CONTA[2] - 4)
			return naJanela(c, t, CONTA[1], CONTA[2]);
		if (t < CONTA[4] - 4)                                                         // do lado, com a mata passando
			return new Quadro(c.add(-3.2 + 3.4 * entre(t, CONTA[2], CONTA[4]), 1.6, 4.7), c.add(-0.2, 1.3, 0), 56, 0.25);
		if (t < CONTA[5] - 4)
			return deFrente(c, t, CONTA[4], CONTA[5]);
		if (t < CONTA[6] - 4)
			return new Quadro(c.add(8.4 - 1.4 * entre(t, CONTA[5], CONTA[6]), 2.4, 1.3), c.add(-7, 0.9, 0), 62, 0.25);      // olha para a frente: a mata de la ja fica pronta para o plano seguinte
		if (t < CONTA[7] - 4)                                                         // ele passa por quem olha da beira da estrada
			return new Quadro(new Vec3(vindo(CONTA[6] + 76 - VIAGEM).x, y + 1.3, 156.4), c.add(0, 1.1, 0), 58, 0.15);
		if (t < CONTA[8] - 4)
			return deFrente(c, t, CONTA[7], CONTA[8]);
		if (t < CONTA[9] - 4)                                                         // bem de perto, na janela
			return new Quadro(c.add(-1.2 + 0.4 * entre(t, CONTA[8], CONTA[9]), 1.62, 2.7), c.add(0.05, 1.5, 0.3), 46, 0.2);
		return deFrente(c, t, CONTA[9], VIAGEM);
	}

	private static Quadro estradaQuadro(double t, float parte) {
		double y = Mata.CHAO + 1;
		Vec3 c = carro.getPosition(parte), eu = Minecraft.getInstance().player.getPosition(parte);
		t -= VIAGEM;
		if (t < 0)
			return viagemQuadro(t + VIAGEM, c);
		if (t < 40)                                                                   // do lado do carro, com a mata passando
			return new Quadro(c.add(-3.4 + 1.6 * entre(t, 0, 40), 1.5, 4.9), c.add(0.2, 1.1, 0), 62, 0.35);
		if (t < 92)                                                                   // da estrada: a porteira se abre e ele entra
			return new Quadro(new Vec3(53.6, y + 1.7, 151.6), c.lerp(new Vec3(60.5, y, 140), 0.5).add(0, 1.6, 0), 66, 0.3);
		if (t < SAI - 14)                                                             // de dentro: ele faz a curva e para na vaga
			return new Quadro(new Vec3(59.4, y + 2.5 - 0.5 * entre(t, 92, SAI), 127.9), c.lerp(new Vec3(53, y, 134), 0.4).add(0, 0.9, 0), 66, 0.2);
		if (t < ANDA + 12)                                                            // a pessoa desce
			return new Quadro(new Vec3(48.7, y + 1.6, 138.0), new Vec3(51.7, y + 1.0, 134.2), 62, 0.2);
		if (t < FICA)                                                                 // por tras dela, com o carro na frente
			return new Quadro(new Vec3(57.6, y + 2.0, 138.4), eu.lerp(c, 0.45).add(0, 1.2, 0), 60, 0.2);
		return new Quadro(null, c.add(0, 0.9, 0), 66, 0);
	}

	/** ele esta parado atras da vidraca; ela estoura; ele poe uma mao de cada lado do buraco, devagar, e entra pelo meio */
	private static final int MAO_1 = 54, MAO_2 = 80, PASSA = 112, DE_PE = 206;

	private static void igreja() {
		float t = foi;
		double k = Mth.clamp((t - PASSA) / (DE_PE - 8 - PASSA), 0, 1);
		ele.atravessa(k, true, (float) entre(t, MAO_1, MAO_1 + 22), (float) entre(t, MAO_2, MAO_2 + 22), (float) (0.75 * entre(t, lastsignal.Missao.ESTOURA - 4, lastsignal.Missao.ESTOURA + 4) * (1 - entre(t, 50, 66)) + entre(t, DE_PE + 4, DE_PE + 12)));
		ele.inclina = (float) (0.28 * entre(t, 8, 30) * (1 - entre(t, 40, 60)));
		switch (foi) {
			case 2, 20 -> som(SoundEvents.WARDEN_HEARTBEAT, 0.7F, 1);
			case 6 -> som(SoundEvents.WARDEN_NEARBY_CLOSEST, 0.6F, 0.8F);
			case MAO_1 + 18, MAO_2 + 18 -> {                                                  // a palma se fecha na pedra
				som(SoundEvents.STONE_HIT, 0.5F, 1);
				som(SoundEvents.GLASS_HIT, 0.6F, 0.6F);
			}
			case MAO_2 + 30 -> som(SoundEvents.WARDEN_NEARBY_CLOSER, 0.5F, 1);
			case PASSA + 28, PASSA + 60, PASSA + 82 -> {
				som(SoundEvents.RAVAGER_STEP, 0.5F, 1);
				som(SoundEvents.STONE_STEP, 0.5F, 1);
			}
			case DE_PE + 4 -> som(SoundEvents.WARDEN_ROAR, 0.65F, 1);
			default -> {
			}
		}
	}

	private static Quadro igrejaQuadro(double t, float parte) {
		double y = Mata.CHAO + 1;
		Vec3 e = ele.getPosition(parte);
		if (t < 46)                                                                   // por cima do ombro de quem lia, para as velas e a vidraca
			return new Quadro(new Vec3(153.0 + 0.9 * entre(t, 0, 46), y + 2.7, -62.7), new Vec3(164.5, y + 3.9, -63.5), Mth.lerp(entre(t, 0, 44), 58, 44), 0.2 + entre(t, 30, 36));
		if (t < PASSA)                                                                // as maos, uma de cada lado do buraco
			return new Quadro(new Vec3(158.8 + 0.5 * entre(t, 46, PASSA), y + 3.0, -63.2), new Vec3(164.4, y + 4.3, -63.5), 52, 0.2);
		if (t < DE_PE)                                                                // de lado, la de dentro: ele entra
			return new Quadro(new Vec3(157.6 - 0.8 * entre(t, PASSA, DE_PE), y + 1.7, -67.0), new Vec3(Math.min(164, e.x), y + 3.2, -63.5), 66, 0.3);
		return new Quadro(null, e.add(0, 4.7, 0), 62, 0.8);
	}

	/** no filme da vila a nevoa abre um pouco, para se ver a rua e a torre */
	static boolean naVila() {
		return foi >= 0 && qual == VILA;
	}

	/** rente a pedra rachando; do alto, com ela caindo no escuro; e da beirada, com o olho subindo */
	private static Quadro desabaQuadro(double t) {
		Vec3 c = new Vec3(Mata.LAGOA_X + 0.5, Mata.CHAO - 12, Mata.LAGOA_Z + 0.5), f = pe.subtract(c).multiply(1, 0, 1).normalize(), l = new Vec3(-f.z, 0, f.x);
		if (t < 46)
			return new Quadro(c.add(f.scale(7.6 - 0.012 * t)).add(l.scale(1.5)).add(0, 2.2, 0), c.add(0, -0.4, 0), 66, 0.6);
		if (t < 98)
			return new Quadro(c.add(l.scale(5.2)).add(f.scale(3)).add(0, 7.6 - 0.012 * (t - 46), 0), c.add(0, -2.5, 0), 74, 0.7);
		double q = entre(t, 98, FIM_DESABA);
		return new Quadro(c.add(f.scale(8.2 - 1.4 * q)).add(0, 5.6 + 0.8 * q, 0), c.add(0, Mth.lerp(q, -7, -1.6), 0), Mth.lerp(q, 74, 60), 0.8);
	}

	@SubscribeEvent(priority = EventPriority.LOW)
	public static void camera(ViewportEvent.ComputeCameraAngles event) {
		Minecraft mc = Minecraft.getInstance();
		float parte = (float) event.getPartialTick();
		if (foi < 0) {
			if (olhando <= 0 || mc.player == null || !mc.options.getCameraType().isFirstPerson())
				return;
			long agora = net.minecraft.Util.getMillis();
			float k = 1 - (float) Math.exp(-Math.min(100, agora - antes) / 190.0);          // a mesma pressa em qualquer taxa de quadros
			antes = agora;
			Vec3 d = alvo.subtract(event.getCamera().getPosition());
			var j = mc.player;
			j.setYRot(j.getYRot() + Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - j.getYRot()) * k);
			j.setXRot(j.getXRot() + ((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())) - j.getXRot()) * k);
			event.setYaw(j.getYRot());
			event.setPitch(j.getXRot());
			return;
		}
		double t = foi + parte;
		Quadro q = quadro(t, parte);
		Vec3 de = q.onde != null ? q.onde : mc.player.getEyePosition(parte), d = q.para.subtract(de);
		double treme = Math.min(0.45, 0.25 * q.treme);                                     // um balanco leve de camera na mao; nem no grito ela sacode
		event.setYaw((float) (Math.toDegrees(Math.atan2(-d.x, d.z)) + treme * Math.sin(t * 0.61)));
		event.setPitch((float) (-Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())) + treme * Math.sin(t * 0.83 + 1)));
		event.setRoll((float) (0.6 * treme * Math.sin(t * 0.47 + 2)));
	}

	/** o jogo poe a camera no lugar logo depois dos angulos; a lente e pedida em seguida, antes de desenhar: aqui ela muda de lugar */
	@SubscribeEvent
	public static void lente(ViewportEvent.ComputeFov event) {
		if (foi < 0 || ele == null)
			return;
		Quadro q = quadro(foi + event.getPartialTick(), (float) event.getPartialTick());
		if (q.onde != null)
			try {
				MOVER.invoke(event.getCamera(), q.onde);
			} catch (ReflectiveOperationException x) {
				throw new IllegalStateException(x);
			}
		if (event.usedConfiguredFov())
			event.setFOV(q.lente);
	}

	@SubscribeEvent
	public static void anda(MovementInputUpdateEvent event) {
		if (foi < 0)
			return;
		var i = event.getInput();
		i.forwardImpulse = i.leftImpulse = 0;
		i.up = i.down = i.left = i.right = i.jumping = i.shiftKeyDown = false;
	}

	@SubscribeEvent
	public static void mexe(InputEvent.InteractionKeyMappingTriggered event) {
		if (foi >= 0) {
			event.setSwingHand(false);
			event.setCanceled(true);
		}
	}

	@SubscribeEvent
	public static void mao(net.neoforged.neoforge.client.event.RenderHandEvent event) {
		if (foi >= 0)
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void camadas(RenderGuiLayerEvent.Pre event) {
		if (foi >= 0 && !event.getName().getNamespace().equals(LastSignal.ID))
			event.setCanceled(true);
	}

	/** a pessoa esta sentada no carro */
	static boolean dirige() {
		return foi >= 0 && (qual == PARTIDA && foi > ENTRA + 2 || qual == ESTRADA && foi < VIAGEM + SAI || qual == MAE && foi < CasaMae.SAI);
	}

	/** depois que a pessoa entra no carro, o corpo dela nao aparece */
	@SubscribeEvent
	public static void corpo(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) {
		if (foi >= 0 && (dirige() || qual == MOSTRA || qual == MAE && (foi >= DENTRO + 100 && foi < FRENTE || foi >= PERGUNTA && foi < RESPOSTA)) && event.getEntity() == Minecraft.getInstance().player)
			event.setCanceled(true);
	}

	private static net.minecraft.world.item.ItemStack naMao, naOutra;

	/** na mesa do cafe a pessoa nao segura nada: so no desenho, os itens continuam com ela */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void larga(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) {
		if (foi < 0 || qual != MAE || event.getEntity() != Minecraft.getInstance().player)
			return;
		var i = event.getEntity().getInventory();
		naMao = i.items.set(i.selected, net.minecraft.world.item.ItemStack.EMPTY);
		naOutra = i.offhand.set(0, net.minecraft.world.item.ItemStack.EMPTY);
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public static void pegaDeNovo(net.neoforged.neoforge.client.event.RenderPlayerEvent.Post event) {
		if (naMao == null || event.getEntity() != Minecraft.getInstance().player)
			return;
		var i = event.getEntity().getInventory();
		i.items.set(i.selected, naMao);
		i.offhand.set(0, naOutra);
		naMao = naOutra = null;
	}

	/** as faixas de cinema, a piscada do comeco e o preto do fim */
	static void faixas(GuiGraphics g, float parte) {
		double t = foi + parte;
		int w = g.guiWidth(), h = g.guiHeight(), f = (int) (h * 0.11 * entre(t, 0, 10));
		g.fill(0, 0, w, f, 0xFF000000);
		g.fill(0, h - f, w, h, 0xFF000000);
		double some = qual == PEGA ? t >= Observador.FECHA ? 1 : 0 : qual == MOSTRA || qual == DESABA || qual == VILA || qual == IGREJA || qual == ESTRADA ? 0 : qual == PARTIDA ? entre(t, Fuga.PARTIDA - 24, Fuga.PARTIDA - 6) : t >= BATE + 17 ? 1 : 0;
		int a = (int) (255 * Math.max(some, 1 - entre(t, 3, 12)));
		if (a > 3)
			g.fill(0, 0, w, h, a << 24);
	}
}

package lastsignal.cliente;

import java.util.ArrayList;
import java.util.List;

import lastsignal.Coisas;
import lastsignal.LastSignal;
import lastsignal.Missao;
import lastsignal.Rede;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Guarda o que o servidor contou, passa as falas uma por uma e faz o detector apitar. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Recebe {
	private static final Rede.Estado NADA = new Rede.Estado(0, 0, 0, new BlockPos(0, -1, 0), 0, new BlockPos(0, -1, 0), false, "", 0, 0, 0, 0, false);
	static Rede.Estado estado = NADA;
	static boolean chegou;
	/** falas que faltam; a primeira e a da tela */
	static final List<String> FALAS = new ArrayList<>();
	static String quem = "q", qual = "1";
	/** maior que 0 = ele esta procurando: o objetivo discreto do lado esquerdo */
	static int esconda;
	static int falando, dura, fim, foto, piscou, aviso;
	/** a foto na tela; e, quando ela acabou de ser achada, por quanto tempo ainda aparece sozinha */
	static String qualFoto = "foto_1991";
	private static int mostra;
	/** de quem e a mensagem que acabou de chegar */
	static String deQuem = "";
	/** de quem sao as mensagens que ainda nao fizeram barulho */
	static final List<String> AVISOS = new ArrayList<>();
	private static int espera = 40;
	private static float proximo;

	private static final java.util.Set<Integer> LIGA = java.util.Set.of(0, 3, 6, 7, 10, 14, 19, 21, 27);
	private static int tocou = -9;

	/** a missao que aparece agora; vazia enquanto o telefone ainda nao tocou */
	static String passo() {
		if (LIGA.contains(estado.etapa()) && tocou != estado.etapa())
			return "";
		var j = Minecraft.getInstance().player;
		return net.minecraft.client.resources.language.I18n.get(estado.etapa() == -1 && j != null && !Coisas.tem(j, Coisas.DETECTOR.get()) ? "lastsignal.passo.carro" : "lastsignal.passo." + estado.etapa(), estado.moedas());
	}

	public static void estado(Rede.Estado e) {
		if (chegou)
			Conteudo.novidade(estado, e);
		else if (e.etapa() == 0 && (e.lidas() >> 3 & 1) == 0)                      // acabou de chegar: as duas do Sr. Miller
			AVISOS.addAll(List.of("m:3", "m:4"));
		estado = e;
		if (!e.liga().isEmpty())
			tocou = e.etapa();
		chegou = true;
	}

	public static void aviso(String o) {
		String[] p = o.split(":");
		switch (p[0]) {
			case "conversa" -> {
				FALAS.clear();
				quem = p[2];
				for (int i = 1; i <= Integer.parseInt(p[3]); i++)
					FALAS.add(I18n.get("lastsignal.fala." + p[1] + "." + i));
				falando = 0;
				voz();
			}
			case "cala" -> FALAS.clear();
			case "esconda" -> esconda = p[1].equals("1") ? 60 : 0;
			case "fim" -> {
				qual = p[1];
				fim = dura = qual.equals("0") ? 80 : Missao.PRETO;                           // 0 = nao e um final: ele achou a pessoa, e ela tenta de novo
			}
			case "cena" -> {
				Cena.onde = null;
				if (p.length > 8 && !p[8].isEmpty())                                       // na vila: a cena e onde a pessoa esta, e ele da a volta na casa
					Cena.onde = lastsignal.Fuga.daqui(new net.minecraft.world.phys.Vec3(Double.parseDouble(p[5]), Double.parseDouble(p[6]), Double.parseDouble(p[7])), java.util.Arrays.stream(p[8].split(",")).map(v -> {
						double x = Double.parseDouble(v.split(";")[0]), z = Double.parseDouble(v.split(";")[1]);
						return new net.minecraft.world.phys.Vec3(x, lastsignal.Observador.chao(x, z), z);
					}).toList());
				Cena.comecar(p.length > 1 ? p[1] : "pega", p.length > 2 ? Integer.parseInt(p[2]) : 0);
			}
			case "olhe" -> Cena.olhe(Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
			case "foto" -> {
				foto = foto > 0 && mostra == 0 ? 0 : 1;
				qualFoto = p[1];
				mostra = 0;
			}
			case "mostra" -> {
				foto = 1;
				qualFoto = p[1];
				mostra = 130;
			}
			default -> {
			}
		}
	}

	/** a porta da igreja, vista daqui: sem a chave (ou antes da hora) ela nao abre */
	public static boolean trancada() {
		return estado.etapa() < 16 || estado.etapa() == 16 && !Coisas.tem(Minecraft.getInstance().player, Coisas.CHAVE.get());
	}

	/** uma fala da cena: troca a que estiver na tela */
	static void dizer(String de, String fala) {
		FALAS.clear();
		quem = de;
		FALAS.add(I18n.get("lastsignal.fala." + fala));
		falando = 0;
	}

	private static void voz() {
		if (quem.equals("r")) {                                                         // mensagem escrita: so o barulhinho
			tocar("mensagem", 1, 0.5F);
			return;
		}
		String som = switch (quem) {
			case "m" -> "voz_miller";
			case "d" -> "voz_agua";
			default -> null;
		};
		if (som != null)
			tocar(som, 0.94F + 0.12F * (float) Math.random(), 0.3F);
	}

	static void tocar(String nome, float tom, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Coisas.som(nome), tom, volume));
	}

	@SubscribeEvent
	public static void saiu(ClientPlayerNetworkEvent.LoggingOut event) {
		Cena.parar();
		estado = NADA;
		tocou = -9;
		chegou = false;
		FALAS.clear();
		AVISOS.clear();
		espera = 40;
		fim = foto = mostra = aviso = esconda = 0;
	}

	@SubscribeEvent
	public static void tique(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.isPaused())
			return;
		if (!FALAS.isEmpty() && ++falando > Missao.dura(FALAS.get(0))) {
			FALAS.remove(0);
			falando = 0;
			if (!FALAS.isEmpty())
				voz();
		}
		if (fim > 0)
			fim--;
		if (mostra > 0 ? --mostra == 0 : foto > 0 && !mc.player.isHolding(i -> i.getItem() instanceof Coisas.Foto f && f.nome.equals(qualFoto)))
			foto = 0;
		if (foto > 0)
			foto++;
		if (aviso > 0)
			aviso--;
		if (esconda > 0)
			esconda--;
		avisar();
		if (piscou > 0)
			piscou--;
		apitar();
	}

	/** um barulhinho para cada mensagem, com um intervalo; espera a conversa acabar para dar para ouvir */
	private static void avisar() {
		AVISOS.removeIf(a -> a.contains(":") && Conteudo.lida(Integer.parseInt(a.substring(a.indexOf(':') + 1))));      // ja leu: nao faz mais barulho
		if (espera > 0)
			espera--;
		if (espera > 0 || AVISOS.isEmpty() || !FALAS.isEmpty())
			return;
		deQuem = AVISOS.remove(0).split(":")[0];
		aviso = 110;
		espera = 45;
		tocar("mensagem", 1, 0.42F);
	}

	/** fraco e espacado de longe; quase sem parar em cima do alvo; o estranho treme e muda de tom */
	private static void apitar() {
		int s = estado.sinal();
		if (s <= 0) {
			proximo = 4;
			return;
		}
		if (--proximo > 0)
			return;
		float f = s / 100F;
		proximo = s < 30 ? 34 - 50 * f : 17 - 14.5F * f;
		piscou = 3;
		tocar(estado.estranho() ? "bipe_estranho" : "bipe", estado.estranho() ? 0.75F + 0.4F * (float) Math.random() : s < 30 ? 0.7F : 0.85F + 0.5F * f, s < 30 ? 0.14F : 0.22F + 0.2F * f);
	}
}

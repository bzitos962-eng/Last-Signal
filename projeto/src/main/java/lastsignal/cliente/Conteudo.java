package lastsignal.cliente;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import lastsignal.Rede;

/** Tudo o que existe dentro do celular e quando chega. Os textos estao em gerar_textos.py; n e o numero que marca como lido. */
class Conteudo {
	/** de = conversa (m, mae, d); minha = quem joga escreveu; foto = nome da imagem, ou "" para texto */
	record Mensagem(int n, String de, int etapa, int moedas, String hora, boolean minha, String foto) {
		boolean chegou(Rede.Estado e) {
			return e.etapa() >= etapa && e.moedas() >= moedas && !(etapa == 32 && e.etapa() == 33)         // 33 = ele alcancou: as mensagens de quem escapou nao chegam
					&& !(n == TRANQUE && e.etapa() == etapa && !e.emCasa());
		}
	}

	record Email(int n, int etapa, String hora, String... fotos) {
	}

	record Ligacao(String de, int etapa, String hora) {
	}

	record Foto(String nome, int etapa) {
	}

	/** "Durma bem. Tranque a porta.": so chega quando a pessoa entra na cabana */
	private static final int TRANQUE = 40;
	static final String[] PESSOAS = { "m", "mae", "d" };

	/** em ordem de chegada */
	static final List<Mensagem> MENSAGENS = List.of(texto(0, "mae", -1, 0, "14:52"), texto(1, "mae", -1, 0, "14:53"), new Mensagem(2, "mae", 0, 0, "15:10", true, ""), texto(3, "m", 0, 0, "15:28"), texto(4, "m", 0, 0, "15:29"),
			texto(5, "m", 1, 0, "15:30"), texto(6, "m", 1, 0, "15:30"), new Mensagem(7, "m", 1, 0, "15:30", true, ""), texto(8, "d", 2, 2, "18:12"), texto(9, "m", 2, 3, "18:48"), texto(10, "d", 2, 4, "19:24"), texto(11, "m", 4, 0, "20:12"),
			texto(12, "d", 5, 0, "22:41"), texto(13, "mae", 7, 0, "22:49"), texto(14, "m", 8, 0, "22:52"), texto(15, "m", 9, 0, "22:55"), texto(16, "mae", 9, 0, "22:57"), new Mensagem(17, "d", 9, 0, "23:00", false, "foto_noite"), texto(18, "d", 9, 0, "23:00"),
			texto(19, "m", 10, 0, "07:30"), texto(20, "m", 11, 0, "07:33"), new Mensagem(21, "m", 11, 0, "07:33", true, ""), texto(22, "mae", 11, 0, "07:40"), new Mensagem(55, "mae", 11, 0, "07:42", false, "foto_pipoca"), texto(56, "mae", 11, 0, "07:42"), texto(23, "d", 12, 0, "08:05"), texto(24, "m", 13, 0, "18:40"), texto(25, "m", 13, 0, "18:41"), texto(26, "d", 13, 0, "18:44"),
			texto(27, "m", 14, 0, "07:30"), texto(28, "mae", 14, 0, "07:52"), texto(29, "m", 15, 0, "07:41"), texto(30, "d", 16, 0, "16:20"), texto(31, "d", 18, 0, "18:37"), texto(40, "m", 20, 0, "20:58"), texto(41, "mae", 20, 0, "21:03"),
			texto(42, "m", 21, 0, "07:30"), texto(43, "m", 22, 0, "07:36"), texto(44, "mae", 23, 0, "11:10"), texto(45, "d", 24, 0, "14:05"), texto(46, "m", 28, 0, "22:16"), texto(47, "m", 28, 0, "22:16"),
			new Mensagem(48, "m", 29, 0, "23:40", false, ""), texto(49, "mae", 29, 0, "23:41"), texto(51, "m", 30, 0, "22:31"), texto(52, "m", 30, 0, "22:31"), texto(53, "m", 30, 0, "22:32"), texto(50, "d", 32, 0, "05:58"), texto(54, "mae", 32, 0, "06:10"));
	/** o mais novo primeiro */
	static final List<Email> EMAILS = List.of(new Email(39, 21, "06:15"), new Email(38, 14, "06:40"), new Email(37, 9, "22:55"), new Email(36, 6, "22:44"), new Email(35, 4, "20:05"), new Email(33, -1, "13:40", "foto_cabana", "foto_trilha"), new Email(32, -1, "09:12"), new Email(34, -1, "08:30"));
	static final List<Ligacao> LIGACOES = List.of(new Ligacao("d", 28, "22:14"), new Ligacao("m", 22, "07:34"), new Ligacao("m", 20, "20:55"), new Ligacao("m", 15, "07:35"), new Ligacao("m", 11, "07:31"), new Ligacao("m", 8, "22:51"), new Ligacao("d", 7, "22:47"), new Ligacao("m", 4, "20:12"), new Ligacao("m", 1, "15:30"), new Ligacao("mae", -1, "14:50"));
	static final List<Foto> FOTOS = List.of(new Foto("foto_pipoca", 11), new Foto("foto_noite", 9), new Foto("foto_1991", 5), new Foto("foto_trilha", -1), new Foto("foto_cabana", -1));

	/** as achadas nas casas primeiro, depois as que chegaram pelo celular */
	static List<Foto> fotos() {
		List<Foto> r = new ArrayList<>();
		for (int i = lastsignal.Coisas.RETRATOS.size() - 1; i >= 0; i--)
			if ((Recebe.estado.fotos() >> i & 1) == 1)
				r.add(new Foto(lastsignal.Coisas.RETRATOS.get(i), -1));
		r.addAll(FOTOS);
		return r;
	}

	private static Mensagem texto(int n, String de, int etapa, int moedas, String hora) {
		return new Mensagem(n, de, etapa, moedas, hora, false, "");
	}

	/** as mensagens que quem joga responde (nunca as do numero desconhecido), sozinho, sem precisar abrir o celular; o texto da resposta e o 100 + n */
	private static final Set<Integer> RESPONDE = Set.of(4, 9, 11, 13, 14, 15, 16, 19, 22, 25, 27, 28, 29, 40, 41, 42, 43, 44, 47, 48, 49, 53, 54);
	static final int RESPOSTA = 100;

	static boolean responde(int n) {
		return RESPONDE.contains(n);
	}

	/** a conversa toda; cada resposta ja foi mandada, logo depois da mensagem dela, mesmo com o celular fechado */
	static List<Mensagem> conversa(String de) {
		List<Mensagem> todas = new ArrayList<>();
		for (Mensagem m : MENSAGENS)
			if (m.de.equals(de) && m.chegou(Recebe.estado)) {
				todas.add(m);
				if (responde(m.n))
					todas.add(new Mensagem(RESPOSTA + m.n, de, m.etapa, m.moedas, m.hora, true, ""));
			}
		return todas;
	}

	static List<Email> emails() {
		return EMAILS.stream().filter(e -> Recebe.estado.etapa() >= e.etapa).toList();
	}

	/** o que quem joga ja tinha lido antes de o jogo comecar: os e-mails do trabalho que aceitou e as mensagens da mae que respondeu */
	private static final long JA_LIDAS = 1L | 1L << 1 | 1L << 32 | 1L << 33 | 1L << 34;

	static boolean lida(int n) {
		return lida(Recebe.estado, n);
	}

	private static boolean lida(Rede.Estado e, int n) {
		return ((JA_LIDAS | e.lidas()) >> n & 1) == 1;
	}

	static int novas(String de) {
		return (int) MENSAGENS.stream().filter(m -> (de.isEmpty() || m.de.equals(de)) && !m.minha && m.chegou(Recebe.estado) && !lida(m.n)).count();
	}

	static int emailsNovos() {
		return (int) emails().stream().filter(e -> !lida(e.n)).count();
	}

	/** chegou coisa nova: cada mensagem entra na fila e ganha o seu barulhinho e o nome na tela (Recebe.avisar) */
	static void novidade(Rede.Estado antes, Rede.Estado agora) {
		if (antes.entrega() == 1 && agora.entrega() == 2)
			Recebe.AVISOS.add("loja");
		if (antes.etapa() == agora.etapa() && antes.moedas() == agora.moedas() && antes.emCasa() == agora.emCasa())
			return;
		int desde = agora.etapa() - antes.etapa() > 3 ? agora.etapa() : 0;                  // pulou a historia com o comando: as antigas nao chegam de novo
		List<String> quem = new ArrayList<>();
		MENSAGENS.stream().filter(m -> !m.minha && m.etapa >= desde && !lida(agora, m.n) && !m.chegou(antes) && m.chegou(agora) && !((m.etapa == 29 || m.etapa == 30) && agora.etapa() == m.etapa)).forEach(m -> quem.add(m.de + ":" + m.n));      // no fim o celular fica quieto
		EMAILS.stream().filter(e -> e.etapa >= desde && !lida(agora, e.n) && antes.etapa() < e.etapa && agora.etapa() >= e.etapa).forEach(e -> quem.add("email:" + e.n));
		Recebe.AVISOS.addAll(quem);
	}
}

package lastsignal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A planta da vila para alguem de seis blocos: onde ele cabe em pe, e por onde passa sem encostar em parede. A unica ligacao com a nave da igreja e a janela do fundo. */
final class Rota {
	static final int X0 = 92, Z0 = -94, X = 82, Z = 62;
	/** de um lado e do outro da janela da igreja */
	static final int DENTRO = 162, FORA = 166;
	private final boolean[] cabe = new boolean[X * Z], folga = new boolean[X * Z];

	Rota(ServerLevel m) {
		for (int i = 0; i < X * Z; i++)
			cabe[i] = livre(m, X0 + i % X, Z0 + i / X);
		for (int i = 0; i < X * Z; i++)
			folga[i] = emVolta(i);
	}

	private static boolean livre(ServerLevel m, int x, int z) {
		int y = Mata.altura(x, z);
		var p = new BlockPos.MutableBlockPos();
		for (int k = 1; k < 7; k++) {
			var f = m.getBlockState(p.set(x, y + k, z)).getCollisionShape(m, p);
			if (!m.getFluidState(p).isEmpty() || !f.isEmpty() && (k > 1 || f.max(Direction.Axis.Y) > 0.5))
				return false;
		}
		return true;
	}

	private boolean emVolta(int i) {
		int x = i % X, z = i / X;
		if (x == 0 || z == 0 || x == X - 1 || z == Z - 1)
			return false;
		for (int a = -1; a < 2; a++)
			for (int b = -1; b < 2; b++)
				if (!cabe[i + a + b * X])
					return false;
		return true;
	}

	private static int casa(double x, double z) {
		int i = Mth.floor(x) - X0, k = Mth.floor(z) - Z0;
		return i < 0 || k < 0 || i >= X || k >= Z ? -1 : i + k * X;
	}

	private static Vec3 meio(int i) {
		double x = X0 + i % X + 0.5, z = Z0 + i / X + 0.5;
		return new Vec3(x, Observador.chao(x, z), z);
	}

	boolean cabe(double x, double z) {
		int i = casa(x, z);
		return i >= 0 && cabe[i];
	}

	/** ele vai daqui ate la em linha reta, com o corpo inteiro? */
	boolean reto(Vec3 a, Vec3 b) {
		Vec3 d = b.subtract(a).multiply(1, 0, 1);
		double l = d.length();
		if (l < 0.01)
			return true;
		Vec3 s = new Vec3(-d.z / l, 0, d.x / l).scale(0.48);
		for (double k = 0; k <= l + 0.2; k += 0.25) {
			Vec3 p = a.add(d.scale(Math.min(1, k / l)));
			if (!cabe(p.x, p.z) || !cabe(p.x + s.x, p.z + s.z) || !cabe(p.x - s.x, p.z - s.z))
				return false;
		}
		return true;
	}

	/** vizinhos de uma casa, sem cortar quina; pela janela da igreja se pula de um lado para o outro */
	private int[] vizinhos(int i, boolean[] onde) {
		int[] r = new int[9];
		int n = 0, x = i % X, z = i / X;
		for (int a = -1; a < 2; a++)
			for (int b = -1; b < 2; b++) {
				if (a == 0 && b == 0 || x + a < 0 || z + b < 0 || x + a >= X || z + b >= Z)
					continue;
				int k = i + a + b * X;
				if (onde[k] && onde[i + a] && onde[i + b * X] && Math.abs(Mata.altura(X0 + x + a, Z0 + z + b) - Mata.altura(X0 + x, Z0 + z)) < 2)
					r[n++] = k;
			}
		if (onde == cabe && z + Z0 == -64 && (x + X0 == DENTRO || x + X0 == FORA))
			r[n++] = i + (x + X0 == DENTRO ? FORA - DENTRO : DENTRO - FORA);
		return Arrays.copyOf(r, n);
	}

	/** o caminho ate a casa mais perto daquele ponto a que ele consegue chegar */
	List<Vec3> ir(Vec3 de, Vec3 ate) {
		int c = perto(de);
		if (c < 0)
			return List.of();
		double[] custo = new double[X * Z];
		int[] veio = new int[X * Z];
		Arrays.fill(custo, 1e9);
		Arrays.fill(veio, -1);
		var fila = new PriorityQueue<double[]>((p, q) -> Double.compare(p[0], q[0]));
		custo[c] = 0;
		fila.add(new double[] { 0, c });
		int melhor = c;
		double falta = 1e9;
		while (!fila.isEmpty()) {
			double[] q = fila.poll();
			int i = (int) q[1];
			if (q[0] > custo[i])
				continue;
			double l = Math.hypot(X0 + i % X + 0.5 - ate.x, Z0 + i / X + 0.5 - ate.z);
			if (l < falta - 1e-6) {
				falta = l;
				melhor = i;
				if (l < 0.75)
					break;
			}
			for (int k : vizinhos(i, cabe)) {
				double anda = Math.abs(k % X - i % X) > 1 ? 9 : Math.hypot(k % X - i % X, k / X - i / X), g = custo[i] + anda * (folga[k] ? 1 : 2.5);
				if (g < custo[k]) {
					custo[k] = g;
					veio[k] = i;
					fila.add(new double[] { g, k });
				}
			}
		}
		var r = new ArrayDeque<Vec3>();
		for (int i = melhor; i >= 0 && i != c; i = veio[i])
			r.addFirst(meio(i));
		return new ArrayList<>(r);
	}

	/** a casa onde ele esta, ou a livre mais perto */
	private int perto(Vec3 p) {
		int melhor = -1;
		double nota = 9;
		for (int a = -2; a < 3; a++)
			for (int b = -2; b < 3; b++) {
				int i = casa(p.x + a, p.z + b);
				if (i >= 0 && cabe[i] && meio(i).subtract(p).horizontalDistanceSqr() < nota) {
					nota = meio(i).subtract(p).horizontalDistanceSqr();
					melhor = i;
				}
			}
		return melhor;
	}

	/**
	 * de tras de uma casa ate a frente de quem olha daquele ponto. Em todo o caminho ha um bloco livre em volta dele: nenhum pedaco do corpo entra em parede.
	 * O primeiro ponto esta escondido; o ultimo e onde ele para. Nada = daqui nao ha lugar bom.
	 */
	List<Vec3> detras(ServerLevel m, java.util.function.Predicate<Vec3> aberto, Vec3 p) {
		byte[] ve = new byte[X * Z];                                                      // 1 = da para ver algum pedaco dele ali; 2 = escondido por uma casa
		for (int i = 0; i < X * Z; i++) {
			Vec3 v = meio(i);
			if (!folga[i] || v.distanceTo(p) > 34)
				continue;
			ve[i] = (byte) (aberto.test(v.add(0, 0.8, 0)) || aberto.test(v.add(0, 3, 0)) || aberto.test(v.add(0, 5.6, 0)) ? 1 : 2);
		}
		int[] longe = new int[X * Z], veio = new int[X * Z];
		Arrays.fill(longe, -1);
		var fila = new ArrayDeque<Integer>();
		for (int i = 0; i < X * Z; i++)
			if (ve[i] == 2 && casaAoLado(m, i) && todosEscondidos(i, ve)) {
				longe[i] = 0;
				veio[i] = -1;
				fila.add(i);
			}
		while (!fila.isEmpty()) {
			int i = fila.poll();
			for (int k : vizinhos(i, folga))
				if (longe[k] < 0 && ve[k] > 0) {
					longe[k] = longe[i] + 1;
					veio[k] = i;
					fila.add(k);
				}
		}
		int melhor = -1;
		double nota = 1e9;
		for (int i = 0; i < X * Z; i++) {
			Vec3 v = meio(i);
			double l = v.subtract(p).horizontalDistance(), n = Math.abs(l - 10.5) + 0.8 * Math.abs(longe[i] - 7);
			if (ve[i] != 1 || longe[i] < 5 || longe[i] > 16 || l < 8 || l > 15 || n >= nota || !aberto.test(v.add(0, 1, 0)) || !aberto.test(v.add(0, 5.2, 0)))
				continue;
			Vec3 d = v.subtract(p).multiply(1, 0, 1).normalize();
			if (reto(v, p.add(d.scale(2.5)))) {
				nota = n;
				melhor = i;
			}
		}
		var r = new ArrayDeque<Vec3>();
		for (int i = melhor; i >= 0; i = veio[i])
			r.addFirst(meio(i));
		return new ArrayList<>(r);
	}

	private static boolean casaAoLado(ServerLevel m, int i) {
		int x = X0 + i % X, z = Z0 + i / X;
		for (int[] d : new int[][] { { 3, 0 }, { -3, 0 }, { 0, 3 }, { 0, -3 }, { 2, 0 }, { -2, 0 }, { 0, 2 }, { 0, -2 } }) {
			BlockPos p = new BlockPos(x + d[0], Mata.altura(x + d[0], z + d[1]) + 3, z + d[1]);
			if (m.getBlockState(p).isCollisionShapeFullBlock(m, p))
				return true;
		}
		return false;
	}

	private static boolean todosEscondidos(int i, byte[] ve) {
		for (int a = -1; a < 2; a++)
			for (int b = -1; b < 2; b++) {
				int k = i + a + b * X;
				if (k >= 0 && k < ve.length && ve[k] == 1)
					return false;
			}
		return true;
	}
}

package lastsignal;

import lastsignal.cliente.Recebe;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** O que o servidor conta para a tela de cada pessoa. */
@EventBusSubscriber(modid = LastSignal.ID)
public class Rede {
	/** passo da historia, moedas achadas, creditos, para onde ir (y negativo = lugar nenhum), sinal do detector (0 a 100), onde esta o metal (y negativo = nao se sabe) e se ele e estranho; quem esta ligando agora ("" = ninguem) e o que ja foi lido no celular; o que ja foi comprado na loja e a entrega (0 nada, 1 a caminho, 2 na varanda); as fotos de moradores ja achadas, um bit para cada; se ja voltou para a cabana na noite do cemiterio */
	public record Estado(int etapa, int moedas, int creditos, BlockPos alvo, int sinal, BlockPos metal, boolean estranho, String liga, long lidas, int compras, int entrega, int fotos, boolean emCasa) implements CustomPacketPayload {
		static final Type<Estado> TIPO = new Type<>(LastSignal.id("estado"));
		static final StreamCodec<RegistryFriendlyByteBuf, Estado> CODIGO = StreamCodec.of((b, e) -> {
			b.writeVarInt(e.etapa).writeVarInt(e.moedas).writeVarInt(e.creditos);
			b.writeBlockPos(e.alvo);
			b.writeVarInt(e.sinal);
			b.writeBlockPos(e.metal);
			b.writeBoolean(e.estranho);
			b.writeUtf(e.liga);
			b.writeLong(e.lidas);
			b.writeVarInt(e.compras).writeVarInt(e.entrega).writeVarInt(e.fotos).writeBoolean(e.emCasa);
		}, b -> new Estado(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBlockPos(), b.readVarInt(), b.readBlockPos(), b.readBoolean(), b.readUtf(), b.readLong(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean()));

		@Override
		public Type<Estado> type() {
			return TIPO;
		}
	}

	/** uma conversa, um pensamento, um acontecimento: "tipo:detalhe" */
	public record Aviso(String o) implements CustomPacketPayload {
		static final Type<Aviso> TIPO = new Type<>(LastSignal.id("aviso"));
		static final StreamCodec<RegistryFriendlyByteBuf, Aviso> CODIGO = StreamCodec.of((b, a) -> b.writeUtf(a.o), b -> new Aviso(b.readUtf()));

		@Override
		public Type<Aviso> type() {
			return TIPO;
		}
	}

	/** o que a pessoa fez no celular */
	public record Pedido(String o) implements CustomPacketPayload {
		static final Type<Pedido> TIPO = new Type<>(LastSignal.id("pedido"));
		static final StreamCodec<RegistryFriendlyByteBuf, Pedido> CODIGO = StreamCodec.of((b, a) -> b.writeUtf(a.o), b -> new Pedido(b.readUtf(64)));

		@Override
		public Type<Pedido> type() {
			return TIPO;
		}
	}

	@SubscribeEvent
	public static void registrar(RegisterPayloadHandlersEvent event) {
		var r = event.registrar("1");
		r.playToClient(Estado.TIPO, Estado.CODIGO, (e, c) -> Recebe.estado(e));
		r.playToClient(Aviso.TIPO, Aviso.CODIGO, (a, c) -> Recebe.aviso(a.o));
		r.playToServer(Pedido.TIPO, Pedido.CODIGO, (a, c) -> {
			if (c.player() instanceof ServerPlayer j && Lugar.aqui(j.level()))
				Missao.pediu(j, a.o);
		});
	}

	static void avisar(ServerPlayer j, String o) {
		mandar(j, new Aviso(o));
	}

	/** quem nao tem o mod na tela (ou os testes) fica sem receber, em vez de derrubar o servidor */
	static void mandar(ServerPlayer j, CustomPacketPayload o) {
		if (j.connection != null && j.connection.hasChannel(o))
			PacketDistributor.sendToPlayer(j, o);
	}
}

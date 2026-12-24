package lastsignal;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Tudo o que se registra: ferramentas, achados, aparelhos da cabana, o Observador e os sons. */
public class Coisas {
	private static final DeferredRegister.Blocks BLOCOS = DeferredRegister.createBlocks(LastSignal.ID);
	private static final DeferredRegister.Items ITENS = DeferredRegister.createItems(LastSignal.ID);
	private static final DeferredRegister<EntityType<?>> BICHOS = DeferredRegister.create(Registries.ENTITY_TYPE, LastSignal.ID);
	private static final DeferredRegister<CreativeModeTab> ABAS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LastSignal.ID);

	/** LIGADO: lampiao = aceso; caixas = tampa fechada */
	public static final DeferredBlock<Aparelho> LAMPIAO = aparelho("lampiao", SoundType.LANTERN, 14, Block.box(4, 3, 4, 12, 16, 12)),
			LAMPADA = aparelho("lampada", SoundType.LANTERN, 14, Block.box(4, 4, 4, 12, 16, 12)), EQUIPAMENTO = aparelho("caixa_equipamento", SoundType.WOOD, 0, Block.box(0, 0, 2, 16, 11, 14)), ENTREGA = aparelho("caixa_entrega", SoundType.METAL, 0, Block.box(2, 0, 3, 14, 15, 13)),
			PACOTE = aparelho("pacote", SoundType.WOOL, 0, Block.box(2, 0, 4, 14, 8, 12)), CAFE = aparelho("cafe", SoundType.GLASS, 0, Block.box(1, 0, 2, 15, 5, 14));
	static final DeferredBlock<Block> PORTA_CABANA = porta("porta_cabana", net.minecraft.world.level.block.state.properties.BlockSetType.SPRUCE), PORTA_CASA = porta("porta_casa", net.minecraft.world.level.block.state.properties.BlockSetType.DARK_OAK);
	static final DeferredBlock<Sino> SINO = BLOCOS.register("sino", () -> new Sino(BlockBehaviour.Properties.of().strength(-1, 3600000).sound(SoundType.ANVIL).noOcclusion().noCollission()));
	private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> CORPOS = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LastSignal.ID);
	public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<Sino.Corpo>> CORPO_SINO = CORPOS.register("sino",
			() -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Sino.Corpo::new, SINO.get()).build(null));
	static final DeferredBlock<Block> REMEXIDA = BLOCOS.registerSimpleBlock("terra_remexida", BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.GRAVEL));

	public static final DeferredItem<Item> DETECTOR = unico("detector"), DETECTOR_AGUA = unico("detector_agua"), DETECTOR_SINAIS = unico("detector_sinais"), LANTERNA = unico("lanterna");
	public static final DeferredItem<Pa> PA = ITENS.register("pa", () -> new Pa(new Item.Properties().stacksTo(1)));
	public static final DeferredItem<Celular> CELULAR = ITENS.register("celular", () -> new Celular(new Item.Properties().stacksTo(1)));
	public static final DeferredItem<Foto> FOTO = ITENS.register("foto_1991", () -> new Foto("foto_1991", new Item.Properties().stacksTo(1)));
	/** as fotos dos moradores, em porta-retratos: as tres primeiras na vila, as duas ultimas na casa sozinha; a ordem e o bit de cada uma em Dados.fotos */
	public static final List<String> RETRATOS = List.of("foto_familias", "foto_criancas", "foto_casal", "foto_dono", "foto_dono_noite");
	static final List<DeferredBlock<Aparelho>> MOLDURAS = RETRATOS.stream().map(n -> aparelho(n, SoundType.WOOD, 0, Block.box(2, 0, 2, 14, 10, 14))).toList();
	static final List<DeferredItem<Foto>> FOTOS = RETRATOS.stream().map(n -> ITENS.register(n, () -> new Foto(n, new Item.Properties().stacksTo(1)))).toList();

	/** qual das fotos dos moradores e este bloco; -1 = nenhuma */
	public static int retrato(Block b) {
		for (int i = 0; i < MOLDURAS.size(); i++)
			if (MOLDURAS.get(i).get() == b)
				return i;
		return -1;
	}

	public static final DeferredItem<Item> MOEDA = achado("moeda_antiga"), PREGO = achado("pregos_tortos"), LATA = achado("lata_enferrujada"), FERRADURA = achado("ferradura"), CHAVE = achado("chave_velha"),
			FIVELA = achado("fivela"), COLHER = achado("colher"), ANZOL = achado("anzol"), RELOGIO = achado("relogio_parado"), METADE = unico("metade_medalhao"), CILINDRO = ITENS.registerItem("cilindro", q -> new Roupa(q, net.minecraft.world.entity.EquipmentSlot.CHEST), new Item.Properties().stacksTo(1)), OCULOS = ITENS.registerItem("oculos_mergulho", q -> new Roupa(q, net.minecraft.world.entity.EquipmentSlot.HEAD), new Item.Properties().stacksTo(1)), MEDALHAO = unico("medalhao");

	public static final DeferredHolder<EntityType<?>, EntityType<Observador>> OBSERVADOR = BICHOS.register("observador",
			() -> EntityType.Builder.<Observador>of(Observador::new, MobCategory.MISC).sized(0.9F, 6F).eyeHeight(5.5F).clientTrackingRange(8).updateInterval(1).noSave().fireImmune().build("observador"));
	public static final DeferredHolder<EntityType<?>, EntityType<Gigante>> GIGANTE = BICHOS.register("gigante",
			() -> EntityType.Builder.<Gigante>of(Gigante::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(8).updateInterval(1).noSave().fireImmune().build("gigante"));

	public static final DeferredHolder<EntityType<?>, EntityType<Mae>> MAE = BICHOS.register("mae",
			() -> EntityType.Builder.<Mae>of(Mae::new, MobCategory.MISC).sized(0.6F, 1.7F).eyeHeight(1.5F).clientTrackingRange(8).fireImmune().build("mae"));
	public static final DeferredHolder<EntityType<?>, EntityType<Carro>> CARRO = BICHOS.register("carro",
			() -> EntityType.Builder.<Carro>of(Carro::new, MobCategory.MISC).sized(2, 1.7F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune().build("carro"));

	static {
		ABAS.register("aba", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.lastsignal")).icon(() -> new ItemStack(DETECTOR.get())).displayItems((p, s) -> {
			for (var i : List.of(DETECTOR, DETECTOR_SINAIS, DETECTOR_AGUA, PA, LANTERNA, CELULAR, CILINDRO, OCULOS, FOTO, MOEDA, PREGO, LATA, FERRADURA, CHAVE, FIVELA, COLHER, ANZOL, RELOGIO, METADE, MEDALHAO))
				s.accept(i.get());
			FOTOS.forEach(i -> s.accept(i.get()));
		}).build());
	}

	static void registrar(IEventBus b) {
		BLOCOS.register(b);
		ITENS.register(b);
		BICHOS.register(b);
		b.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> e.put(MAE.get(), net.minecraft.world.entity.Mob.createMobAttributes().build()));
		CORPOS.register(b);
		ABAS.register(b);
	}

	private static DeferredBlock<Block> porta(String nome, net.minecraft.world.level.block.state.properties.BlockSetType tipo) {
		return BLOCOS.register(nome, () -> new Porta(tipo, BlockBehaviour.Properties.of().strength(3).sound(SoundType.WOOD).ignitedByLava().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
	}

	private static DeferredBlock<Aparelho> aparelho(String nome, SoundType som, int luz, VoxelShape forma) {
		return BLOCOS.register(nome, () -> new Aparelho(BlockBehaviour.Properties.of().strength(-1, 3600000).sound(som).noOcclusion().lightLevel(e -> e.getValue(Aparelho.LIGADO) ? luz : 0), forma));
	}

	private static DeferredItem<Item> unico(String nome) {
		return ITENS.registerSimpleItem(nome, new Item.Properties().stacksTo(1));
	}

	private static DeferredItem<Item> achado(String nome) {
		return ITENS.registerSimpleItem(nome, new Item.Properties());
	}

	static void dar(Player j, ItemStack i) {
		if (!j.getInventory().add(i))
			j.drop(i, false);
	}

	public static boolean tem(Player j, Item i) {
		return j.getInventory().contains(new ItemStack(i));
	}

	/** entrega o que estiver faltando; a lanterna vai para a outra mao */
	static void equipar(Player j) {
		if (!tem(j, LANTERNA.get()) && j.getOffhandItem().isEmpty())
			j.setItemInHand(InteractionHand.OFF_HAND, LANTERNA.toStack());
		for (var i : List.of(DETECTOR, PA, LANTERNA, CELULAR))
			if (!tem(j, i.get()))
				dar(j, i.toStack());
	}

	// ------------------------------------------------------------ sons (gerar_sons.py); nao precisam de registro
	public static SoundEvent som(String nome) {
		return SoundEvent.createVariableRangeEvent(LastSignal.id(nome));
	}

	static void tocar(Level m, BlockPos p, String nome, float volume, float tom) {
		m.playSound(null, p, som(nome), SoundSource.MASTER, volume, tom);
	}

	static void tocar(ServerPlayer j, String nome, float volume, float tom) {
		j.playNotifySound(som(nome), SoundSource.MASTER, volume, tom);
	}

	/** lampiao e caixas da cabana: viram para um lado e mudam de cara */
	public static class Aparelho extends Block {
		public static final BooleanProperty LIGADO = BooleanProperty.create("ligado");
		public static final DirectionProperty LADO = BlockStateProperties.HORIZONTAL_FACING;
		private final VoxelShape forma;

		Aparelho(Properties p, VoxelShape forma) {
			super(p);
			this.forma = forma;
			registerDefaultState(stateDefinition.any().setValue(LIGADO, true).setValue(LADO, Direction.NORTH));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(LIGADO, LADO);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext c) {
			return defaultBlockState().setValue(LADO, c.getHorizontalDirection().getOpposite());
		}

		@Override
		protected VoxelShape getShape(BlockState e, BlockGetter m, BlockPos p, CollisionContext c) {
			return forma;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState e, Level m, BlockPos p, Player j, BlockHitResult h) {
			if (this == LAMPIAO.get() || this == LAMPADA.get())
				return InteractionResult.PASS;
			if (j instanceof ServerPlayer s)
				Missao.mexeu(s, this, p);
			return InteractionResult.sidedSuccess(m.isClientSide);
		}
	}

	/** tres golpes no mesmo lugar abrem o chao */
	public static class Pa extends Item {
		Pa(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult useOn(UseOnContext c) {
			Level m = c.getLevel();
			BlockPos p = c.getClickedPos();
			Player j = c.getPlayer();
			if (j == null)
				return InteractionResult.PASS;
			if (!m.getFluidState(p).isEmpty() || !m.getBlockState(p).isCollisionShapeFullBlock(m, p))      // mirou no mato: cava o chao embaixo dele
				p = p.below();
			BlockState e = m.getBlockState(p);
			if (!e.is(net.minecraft.tags.BlockTags.DIRT) && !e.is(net.minecraft.world.level.block.Blocks.GRAVEL) && !e.is(REMEXIDA.get()))
				return InteractionResult.PASS;
			j.getCooldowns().addCooldown(this, 9);
			if (m instanceof ServerLevel s) {
				s.playSound(null, p, SoundEvents.SHOVEL_FLATTEN, SoundSource.BLOCKS, 0.9F, 0.7F + 0.2F * m.random.nextFloat());
				s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, e), p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 26, 0.3, 0.1, 0.3, 0.08);
				Missao.cavou((ServerPlayer) j, p);
			}
			return InteractionResult.sidedSuccess(m.isClientSide);
		}
	}

	/** abre na tela: ligacoes, mensagens, e-mails, fotos, banco e notas */
	/** os oculos e o cilindro: no lugar da armadura, ou com o botao direito */
	public static class Roupa extends Item implements net.minecraft.world.item.Equipable {
		private final net.minecraft.world.entity.EquipmentSlot onde;

		Roupa(Properties p, net.minecraft.world.entity.EquipmentSlot onde) {
			super(p);
			this.onde = onde;
		}

		@Override
		public net.minecraft.world.entity.EquipmentSlot getEquipmentSlot() {
			return onde;
		}

		@Override
		public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level m, Player j, InteractionHand mao) {
			return swapWithEquipmentSlot(this, m, j, mao);
		}
	}

	public static class Celular extends Item {
		Celular(Properties p) {
			super(p);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level m, Player j, InteractionHand mao) {
			if (m.isClientSide)
				lastsignal.cliente.Celular.abrir();
			return InteractionResultHolder.consume(j.getItemInHand(mao));
		}
	}

	/** a foto de 1991: abre na tela */
	public static class Foto extends Item {
		public final String nome;

		Foto(String nome, Properties p) {
			super(p);
			this.nome = nome;
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level m, Player j, InteractionHand mao) {
			if (j instanceof ServerPlayer s)
				Rede.avisar(s, "foto:" + nome);
			return InteractionResultHolder.consume(j.getItemInHand(mao));
		}
	}
}

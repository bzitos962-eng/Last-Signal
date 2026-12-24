package lastsignal.cliente;

import com.mojang.blaze3d.vertex.PoseStack;

import lastsignal.Coisas;
import lastsignal.LastSignal;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Os oculos na cabeca e o cilindro nas costas de quem os veste. A textura sai de ferramentas/gerar_roupa.py. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class Roupa extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ModelLayerLocation MOLDE = new ModelLayerLocation(LastSignal.id("mergulho"), "main");
	private static final ResourceLocation PELE = LastSignal.id("textures/entity/mergulho.png");
	private final ModelPart oculos, cilindro;

	private Roupa(PlayerRenderer r, ModelPart m) {
		super(r);
		oculos = m.getChild("oculos");
		cilindro = m.getChild("cilindro");
	}

	@SubscribeEvent
	public static void moldes(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(MOLDE, () -> {
			MeshDefinition m = new MeshDefinition();
			m.getRoot().addOrReplaceChild("oculos", CubeListBuilder.create()
					.texOffs(0, 0).addBox(-4, -5.2F, -4, 8, 2, 8, new CubeDeformation(0.62F, 0, 0.62F))
					.texOffs(32, 0).addBox(-4, -6.2F, -6.1F, 8, 4, 2, new CubeDeformation(0.25F, 0, 0)), PartPose.ZERO);
			m.getRoot().addOrReplaceChild("cilindro", CubeListBuilder.create()
					.texOffs(0, 40).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.42F))
					.texOffs(0, 12).addBox(-2, 1.2F, 2.5F, 4, 10, 4)
					.texOffs(16, 12).addBox(-1.5F, 0.3F, 3, 3, 1, 3)
					.texOffs(28, 12).addBox(-0.5F, -1.5F, 4, 1, 2, 1)
					.texOffs(32, 12).addBox(-1.5F, -1.7F, 4, 3, 1, 1, new CubeDeformation(0.1F))
					.texOffs(0, 30).addBox(-3.1F, -1.3F, -2.9F, 1, 1, 7)
					.texOffs(16, 30).addBox(-3.1F, -0.6F, -3.3F, 1, 5, 1)
					.texOffs(20, 30).addBox(-3.6F, 4.2F, -3.8F, 2, 2, 1), PartPose.ZERO);
			return LayerDefinition.create(m, 64, 64);
		});
	}

	@SubscribeEvent
	public static void vestir(EntityRenderersEvent.AddLayers event) {
		for (var s : event.getSkins())
			if (event.getSkin(s) instanceof PlayerRenderer r)
				r.addLayer(new Roupa(r, event.getEntityModels().bakeLayer(MOLDE)));
	}

	@Override
	public void render(PoseStack p, MultiBufferSource b, int luz, AbstractClientPlayer j, float a, float c, float parte, float d, float e, float f) {
		if (j.isInvisible())
			return;
		veste(p, b, luz, getParentModel().head, oculos, j.getItemBySlot(EquipmentSlot.HEAD).is(Coisas.OCULOS.get()));
		veste(p, b, luz, getParentModel().body, cilindro, j.getItemBySlot(EquipmentSlot.CHEST).is(Coisas.CILINDRO.get()));
	}

	private static void veste(PoseStack p, MultiBufferSource b, int luz, ModelPart corpo, ModelPart peca, boolean tem) {
		if (!tem)
			return;
		p.pushPose();
		corpo.translateAndRotate(p);
		peca.render(p, b.getBuffer(RenderType.entityCutoutNoCull(PELE)), luz, OverlayTexture.NO_OVERLAY);
		p.popPose();
	}
}

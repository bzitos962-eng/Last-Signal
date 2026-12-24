package lastsignal.cliente;

import com.mojang.blaze3d.vertex.PoseStack;

import lastsignal.LastSignal;
import lastsignal.Mae;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A mae: corpo de personagem do jogo, com coque, avental e o bule de cafe na mao (pele em ferramentas/gerar_mae.py). */
public class MaeDesenho extends LivingEntityRenderer<Mae, MaeDesenho.Corpo> {
	static final ModelLayerLocation CAMADA = new ModelLayerLocation(LastSignal.id("mae"), "main");
	private static final ResourceLocation PELE = LastSignal.id("textures/entity/mae.png");

	MaeDesenho(EntityRendererProvider.Context c) {
		super(c, new Corpo(c.bakeLayer(CAMADA)), 0.45F);
	}

	static LayerDefinition corpo() {
		var m = PlayerModel.createMesh(CubeDeformation.NONE, true);
		var r = m.getRoot();
		r.getChild("head").addOrReplaceChild("coque", CubeListBuilder.create().texOffs(0, 64).addBox(-2, -7.5F, 4, 4, 4, 3), PartPose.ZERO);
		r.getChild("body").addOrReplaceChild("saia", CubeListBuilder.create().texOffs(16, 64).addBox(-4.4F, 11, -2.6F, 8.8F, 8, 5.2F), PartPose.ZERO);
		var bule = r.getChild("right_arm").addOrReplaceChild("bule", CubeListBuilder.create().texOffs(48, 64).addBox(-2, 9.5F, -5.5F, 3, 4, 3), PartPose.ZERO);
		bule.addOrReplaceChild("bico", CubeListBuilder.create().texOffs(48, 72).addBox(-1, 10, -7, 1, 1, 2), PartPose.ZERO);
		return LayerDefinition.create(m, 64, 80);
	}

	@Override
	public void render(Mae o, float giro, float parte, PoseStack p, net.minecraft.client.renderer.MultiBufferSource b, int luz) {
		model.parte = parte;
		super.render(o, giro, parte, p, b, luz);
	}

	@Override
	protected void scale(Mae o, PoseStack p, float parte) {
		p.scale(0.90F, 0.90F, 0.90F);
	}

	@Override
	protected boolean shouldShowName(Mae o) {
		return false;
	}

	@Override
	public ResourceLocation getTextureLocation(Mae o) {
		return PELE;
	}

	static class Corpo extends PlayerModel<Mae> {
		private final ModelPart bule;
		float parte;

		Corpo(ModelPart r) {
			super(r, true);
			bule = r.getChild("right_arm").getChild("bule");
		}

		@Override
		public void setupAnim(Mae o, float passo, float quanto, float t, float vira, float olha) {
			super.setupAnim(o, passo, quanto * 0.7F, t, vira, olha);
			float serve = Mth.lerp(parte, o.serveAntes, o.serve), aflige = Mth.lerp(parte, o.afligeAntes, o.aflige);
			bule.visible = o.bule;
			if (o.bule) {                                                                       // carrega na frente; servindo, estica e inclina
				rightArm.xRot = Mth.lerp(serve, -0.75F, -1.25F);
				rightArm.yRot = -0.15F;
				rightArm.zRot = Mth.lerp(serve, 0, 0.10F);
				bule.xRot = 0;
			}
			body.xRot += 0.10F * serve;
			head.xRot += 0.25F * serve;
			leftArm.xRot = Mth.lerp(aflige, leftArm.xRot, -1.55F);                                  // a mao no peito
			leftArm.yRot = Mth.lerp(aflige, leftArm.yRot, 0.75F);
			if (!o.bule) {
				rightArm.xRot = Mth.lerp(aflige, rightArm.xRot, -1.35F);
				rightArm.yRot = Mth.lerp(aflige, rightArm.yRot, -0.75F);
			}
			head.zRot = 0.10F * aflige;
			hat.copyFrom(head);
			leftSleeve.copyFrom(leftArm);
			rightSleeve.copyFrom(rightArm);
			jacket.copyFrom(body);
		}
	}
}

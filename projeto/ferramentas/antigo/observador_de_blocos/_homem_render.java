	/** um braco: solto ele pende ao lado do corpo; com agarra > 0 o cotovelo vai para tras e a mao se apoia no tronco */
	private static void braco(ModelPart braco, ModelPart ante, ModelPart mao, ModelPart polegar, ModelPart[] dedos, ModelPart[] pontas, int s, float agarra, float t, float respira, float tremor, boolean tranco) {
		float esp = tranco ? 0.22F * Mth.sin(t * 5.3F) : 0;                       // espasmo junto com o tranco da cabeca
		braco.xRot = Mth.lerp(agarra, 0.06F + 0.025F * Mth.sin(t / 19) + 0.02F * respira, -0.45F);
		braco.zRot = Mth.lerp(agarra, s * 0.04F, s * 0.07F);
		braco.yRot = 0;
		ante.xRot = Mth.lerp(agarra, 0.16F + 0.03F * respira, 1.25F);
		ante.zRot = Mth.lerp(agarra, 0, -s * 0.58F);
		mao.xRot = Mth.lerp(agarra, -0.05F, 0.10F);
		mao.zRot = Mth.lerp(agarra, 0, -s * 0.12F);
		for (int i = 0; i < dedos.length; i++) {
			float solta = 0.12F + 0.07F * i + 0.05F * Mth.sin(t * 0.8F + i * 1.9F) + 0.04F * tremor;
			float presa = 1.05F + 0.13F * i + 0.04F * Mth.sin(t * 1.7F + i) + 0.06F * tremor;
			dedos[i].xRot = Mth.lerp(agarra, solta, presa) + esp * (0.5F + 0.2F * i);
			dedos[i].zRot = -s * 0.07F * agarra * (i - 1.5F);                      // os dedos se juntam como uma garra
			pontas[i].xRot = Mth.lerp(agarra, 0.18F + 0.03F * Mth.sin(t * 1.1F + i * 2.3F), 0.72F + 0.07F * i + 0.05F * tremor) + esp;
			pontas[i].zRot = 0;
		}
		polegar.xRot = Mth.lerp(agarra, 0.10F + 0.04F * Mth.sin(t * 0.6F + 1), 0.75F + 0.05F * tremor) + esp;
		polegar.zRot = s * (0.22F + 0.50F * agarra + 0.06F * Mth.sin(t * 0.6F + 0.4F));
	}

	@Override
	public void render(Observador o, float giro, float parte, PoseStack p, MultiBufferSource b, int luz) {
		float espia = Mth.lerp(parte, o.antes, o.agora), t = o.tickCount + parte, lado = Math.signum(espia), quanto = Math.abs(espia);
		float respira = Mth.sin(t * 0.06F), tremor = Mth.sin(t * 2.1F) * Mth.sin(t * 0.37F + 1.3F);
		boolean tranco = Mth.sin(t * 0.9F) * Mth.sin(t * 0.13F) > 0.93F;            // um tranco, de vez em quando
		float tique = tranco ? 0.16F : 0;

		// tronco: corcunda, respiracao lenta; o corpo inclina para o lado do tronco e a cabeca pende para o outro
		quadril.zRot = -lado * 0.11F * quanto + 0.010F * Mth.sin(t * 0.05F);
		quadril.yRot = 0.03F * Mth.sin(t * 0.17F);
		quadril.xRot = 0;
		abdomen.xRot = 0.07F + 0.020F * respira;
		abdomen.zRot = lado * 0.03F * quanto;
		peito.xRot = 0.10F - 0.026F * respira;
		peito.zRot = lado * 0.05F * quanto + 0.006F * tremor;
		peito.yRot = -lado * 0.05F * quanto;
		pescoco.xRot = -0.05F + 0.018F * Mth.sin(t * 0.09F);
		pescoco.zRot = lado * 0.10F * quanto;
		pescoco.yRot = -lado * 0.12F * quanto;
		cabeca.zRot = lado * (0.12F + 0.36F * quanto) + tique + 0.012F * tremor;
		cabeca.xRot = 0.10F - 0.10F * quanto + 0.03F * Mth.sin(t / 23) + (tranco ? 0.05F : 0);
		cabeca.yRot = -lado * 0.10F * quanto + (tranco ? 0.10F * Mth.sin(t * 7.7F) : 0);

		// o braco do lado do tronco (modelo -X quando espia > 0) agarra; o outro pende
		braco(bracoD, anteD, maoD, polegarD, dedosD, pontasD, 1, lado < 0 ? quanto : 0, t, respira, tremor, tranco);
		braco(bracoE, anteE, maoE, polegarE, dedosE, pontasE, -1, lado > 0 ? quanto : 0, t, respira, tremor, tranco);

		p.pushPose();
		p.mulPose(Axis.YP.rotationDegrees(180 - giro));
		p.scale(-ESCALA, -ESCALA, ESCALA);
		raiz.render(p, b.getBuffer(RenderType.entityCutoutNoCull(PELE)), luz / 2 & 0xF000F0, OverlayTexture.NO_OVERLAY);
		float pisca = Mth.sin(t * 0.071F) > 0.985F ? 0 : 1;
		if (pisca > 0)                                                              // a raiz inteira: so os pixels dos olhos sao opacos na textura dos olhos
			raiz.render(p, b.getBuffer(RenderType.eyes(OLHOS)), 0xF000F0, OverlayTexture.NO_OVERLAY);
		p.popPose();
		super.render(o, giro, parte, p, b, luz);
	}

	@Override
	public ResourceLocation getTextureLocation(Observador o) {
		return PELE;
	}

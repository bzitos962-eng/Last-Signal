package lastsignal.cliente;

import java.io.IOException;
import java.lang.reflect.Method;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import lastsignal.LastSignal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Os pacotes de shader jogam fora a neblina do jogo. Com um deles ligado, a mesma neblina e pintada por cima da imagem pronta, pela distancia de cada ponto. Serve para qualquer pacote. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
class NeblinaComShader {
	private static ShaderInstance pintura;
	private static int quadro;
	private static Object iris;
	private static Method ligado;
	private static boolean procurou;

	@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
	static class Registro {
		@SubscribeEvent
		@SuppressWarnings("deprecation")
		static void portas(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {      // o desenho das portas tem partes vazadas
			for (String n : new String[] { "porta_cabana", "porta_casa" })
				net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(LastSignal.id(n)), net.minecraft.client.renderer.RenderType.cutout());
		}

		@SubscribeEvent
		static void registrar(RegisterShadersEvent event) throws IOException {
			event.registerShader(new ShaderInstance(event.getResourceProvider(), LastSignal.id("neblina"), DefaultVertexFormat.POSITION), s -> pintura = s);
		}
	}

	/** o Iris nao e obrigatorio: so se fala com ele se estiver instalado */
	private static boolean comShader() {
		if (!procurou) {
			procurou = true;
			if (ModList.get().isLoaded("iris"))
				try {
					Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
					iris = c.getMethod("getInstance").invoke(null);
					ligado = c.getMethod("isShaderPackInUse");
				} catch (ReflectiveOperationException e) {
					ligado = null;
				}
		}
		try {
			return ligado != null && (Boolean) ligado.invoke(iris);
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}

	@SubscribeEvent
	static void depois(RenderLevelStageEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || pintura == null || !Nevoa.aqui(mc.level) || event.getCamera().getFluidInCamera() != FogType.NONE || !comShader())
			return;
		var alvo = mc.getMainRenderTarget();
		if (quadro == 0)
			quadro = GlStateManager.glGenFramebuffers();
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, quadro);                // so a cor: a profundidade precisa ficar livre para ser lida
		GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_TEXTURE_2D, alvo.getColorTextureId(), 0);
		GlStateManager._viewport(0, 0, alvo.width, alvo.height);
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		pintura.setSampler("Fundo", alvo.getDepthTextureId());
		pintura.safeGetUniform("Volta").set(new Matrix4f(event.getProjectionMatrix()).invert());
		pintura.safeGetUniform("Distancia").set(Nevoa.perto, Nevoa.longe);
		pintura.safeGetUniform("Cor").set(Nevoa.cor[0], Nevoa.cor[1], Nevoa.cor[2]);
		RenderSystem.setShader(() -> pintura);
		var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
		b.addVertex(-1, -1, 0);
		b.addVertex(1, -1, 0);
		b.addVertex(1, 1, 0);
		b.addVertex(-1, 1, 0);
		BufferUploader.drawWithShader(b.buildOrThrow());
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
		alvo.bindWrite(true);
	}
}

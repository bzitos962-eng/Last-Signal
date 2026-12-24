package lastsignal.cliente;

import com.mojang.blaze3d.shaders.FogShape;

import lastsignal.Coisas;
import lastsignal.LastSignal;
import lastsignal.Mata;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** A atmosfera: nevoa fechada que respira devagar, ceu sem sol, vento e galhos que estalam longe. */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class Nevoa {
	private static float dentro, dentroAntes, limpa;
	private static int estalo = 400;
	private static Vento vento;

	@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
	public static class Registro {
		@SubscribeEvent
		public static void ceu(RegisterDimensionSpecialEffectsEvent event) {
			event.register(LastSignal.id("mata"), new DimensionSpecialEffects(Float.NaN, true, DimensionSpecialEffects.SkyType.NONE, false, false) {
				@Override
				public Vec3 getBrightnessDependentFogColor(Vec3 cor, float claro) {
					return cor;
				}

				/** a chuva do jogo e azul demais: aqui ela cai cinza e mais fina */
				@Override
				public boolean renderSnowAndRain(ClientLevel m, int t, float parte, net.minecraft.client.renderer.LightTexture l, double x, double y, double z) {
					com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.5F, 1.1F, 0.55F, 0.6F);
					return false;
				}

				@Override
				public boolean isFoggyAt(int x, int z) {
					return false;
				}
			});
		}
	}

	@SubscribeEvent
	public static void depoisDaChuva(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
		if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_WEATHER)
			com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
	}

	/** a neblina deste quadro, para quem precisa pintar igual (NeblinaComShader) */
	static float perto = 1.5F, longe = 58;
	static final float[] cor = new float[3];

	static boolean aqui(ClientLevel m) {
		return m != null && m.dimensionType().effectsLocation().equals(LastSignal.id("mata"));
	}

	/** 0 = noite fechada, 1 = dia cinzento */
	static float dia(float parte) {
		return Mth.clamp((Minecraft.getInstance().level.getSkyDarken(parte) - 0.2F) / 0.8F, 0, 1);
	}

	@SubscribeEvent
	public static void cor(ViewportEvent.ComputeFogColor event) {
		ClientLevel m = Minecraft.getInstance().level;
		if (!aqui(m))
			return;
		if (event.getCamera().getFluidInCamera() == FogType.WATER) {                    // agua verde-escura, cada vez mais preta para baixo
			float f = (0.35F + 0.65F * dia((float) event.getPartialTick())) * (float) Mth.clamp((event.getCamera().getPosition().y - 44) / 28, 0.12, 1);
			if (Coisas.tem(Minecraft.getInstance().player, Coisas.OCULOS.get()))
				f = Math.min(1.7F, f * 1.7F);
			event.setRed(0.045F * f);
			event.setGreen(0.115F * f);
			event.setBlue(0.115F * f);
			return;
		}
		if (event.getCamera().getFluidInCamera() != FogType.NONE)
			return;
		float d = dia((float) event.getPartialTick()), chuva = 1 - 0.25F * m.getRainLevel((float) event.getPartialTick());
		cor[0] = Mth.lerp(d, 0.088F, 0.50F) * chuva;
		cor[1] = Mth.lerp(d, 0.106F, 0.535F) * chuva;
		cor[2] = Mth.lerp(d, 0.128F, 0.55F) * chuva;
		event.setRed(cor[0]);
		event.setGreen(cor[1]);
		event.setBlue(cor[2]);
	}

	@SubscribeEvent
	public static void nevoa(ViewportEvent.RenderFog event) {
		Minecraft mc = Minecraft.getInstance();
		if (!aqui(mc.level))
			return;
		if (event.getType() == FogType.WATER) {
			event.setNearPlaneDistance(-1);
			event.setFarPlaneDistance(Mth.lerp(dia((float) event.getPartialTick()), 19, 25) * (Coisas.tem(mc.player, Coisas.OCULOS.get()) ? 1.75F : 1));
			event.setFogShape(FogShape.SPHERE);
			event.setCanceled(true);
			return;
		}
		if (event.getType() != FogType.NONE)
			return;
		float parte = (float) event.getPartialTick(), d = dia(parte), casa = Mth.lerp(parte, dentroAntes, dentro);
		double t = mc.level.getGameTime() + parte;
		float respira = 1 + 0.10F * (float) Math.sin(t / 170) + 0.05F * (float) Math.sin(t / 61);     // fecha e abre, sem ritmo certo
		longe = Mth.lerp(d, 34, 58) * respira * (1 + limpa);
		perto = Mth.lerp(casa, 1.5F, longe * 0.4F);
		event.setFarPlaneDistance(longe);
		event.setNearPlaneDistance(perto);
		event.setFogShape(FogShape.SPHERE);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public static void tique(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !aqui(mc.level) || mc.isPaused())
			return;
		dentroAntes = dentro;
		boolean estrada = (Recebe.estado.etapa() == 31 || Recebe.estado.etapa() == -1) && Mata.RUA - mc.player.getZ() < 45;       // na beira da estrada da para ver mais longe
		limpa += ((Cena.naVila() ? 1.1F : Recebe.estado.etapa() == 32 ? 1.2F : estrada ? 0.9F : 0) - limpa) * (estrada || Cena.naVila() ? 0.03F : limpa > 0.02F && Recebe.estado.etapa() < 31 ? 0.02F : 0.004F);          // saiu da mata: a neblina vai embora aos poucos
		boolean teto = mc.level.getBrightness(LightLayer.SKY, BlockPos.containing(mc.player.getEyePosition())) < 9;
		dentro += ((teto ? 1 : 0) - dentro) * 0.06F;
		var s = mc.getSoundManager();
		if (vento == null || !s.isActive(vento))
			s.play(vento = new Vento());
		if (mc.player.isUnderWater() || --estalo > 0)
			return;
		var r = mc.level.random;
		estalo = 380 + r.nextInt(900);
		double a = r.nextDouble() * Math.PI * 2, x = mc.player.getX() + 17 * Math.cos(a), z = mc.player.getZ() + 17 * Math.sin(a);
		switch (r.nextInt(4)) {                                                   // sempre longe, nunca se sabe o que foi
			case 0, 1 -> mc.level.playLocalSound(x, mc.player.getY() + 1, z, Coisas.som("galho"), SoundSource.AMBIENT, 1.5F, 0.8F + 0.3F * r.nextFloat(), false);
			case 2 -> mc.level.playLocalSound(x, mc.player.getY(), z, SoundEvents.ROOTED_DIRT_STEP, SoundSource.AMBIENT, 1.8F, 0.7F, false);
			default -> mc.level.playLocalSound(x, mc.player.getY() + 8, z, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 0.35F, 0.6F, false);
		}
	}

	private static class Vento extends AbstractTickableSoundInstance {
		Vento() {
			super(Coisas.som("vento"), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			looping = true;
			delay = 0;
			volume = 0.01F;
			relative = true;
			attenuation = Attenuation.NONE;
		}

		@Override
		public void tick() {
			if (!aqui(Minecraft.getInstance().level)) {
				stop();
				return;
			}
			volume = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isUnderWater() ? 0.01F : Mth.lerp(dentro, 0.07F, 0.025F);
			pitch = Mth.lerp(dentro, 1, 0.8F);
		}
	}
}

package lastsignal.cliente;

import lastsignal.LastSignal;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Ao criar um mundo, o tipo LastSignal ja vem escolhido; da para trocar no botao "Tipo de mundo". */
@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)
public class MundoPadrao {
	private static final ResourceKey<WorldPreset> MATA = ResourceKey.create(Registries.WORLD_PRESET, LastSignal.id("mata"));
	private static Screen feita;

	@SubscribeEvent
	public static void abriu(ScreenEvent.Init.Post event) {
		if (!(event.getScreen() instanceof CreateWorldScreen c) || feita == c)
			return;
		feita = c;                                                             // so uma vez por tela: depois vale o que a pessoa escolher
		var u = c.getUiState();
		if (u.getWorldType().preset() != null && u.getWorldType().preset().is(WorldPresets.NORMAL))
			u.getNormalPresetList().stream().filter(t -> t.preset() != null && t.preset().is(MATA)).findFirst().ifPresent(u::setWorldType);
	}
}

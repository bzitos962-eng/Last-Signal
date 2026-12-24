package lastsignal;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Ultimo Sinal: um homem rico paga voce para vasculhar o terreno dele com um detector de metais. */
@Mod(LastSignal.ID)
public class LastSignal {
	public static final String ID = "lastsignal";

	public LastSignal(IEventBus barramento) {
		Mata.registrar(barramento);
		Coisas.registrar(barramento);
	}

	public static ResourceLocation id(String nome) {
		return ResourceLocation.fromNamespaceAndPath(ID, nome);
	}
}

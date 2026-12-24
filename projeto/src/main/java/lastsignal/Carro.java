package lastsignal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** O carro de quem joga: chega no filme do comeco, fica no estacionamento, logo depois da porteira, a historia toda, e e nele que a pessoa foge. */
public class Carro extends Entity {
	private static final EntityDataAccessor<Boolean> FREIO = SynchedEntityData.defineId(Carro.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DESLIGADO = SynchedEntityData.defineId(Carro.class, EntityDataSerializers.BOOLEAN);
	/** a faixa em que ele anda, e o lugar dele no estacionamento: x e z */
	public static final double FAIXA = Mata.RUA - 2.5, PARA = 51.15, VAGA = 133;
	/** o raio das rodas, em blocos */
	public static final float RODA = 0.5F;
	private static final EntityDataAccessor<Boolean> ABERTA = SynchedEntityData.defineId(Carro.class, EntityDataSerializers.BOOLEAN);
	private int fecha;
	/** so na tela: quem comanda e a cena */
	public boolean guiado;
	/** quanto as rodas ja giraram, em blocos; a porta de quem pega carona, de 0 a 1; e se esta freando */
	public float rodasAntes, rodas, portaAntes, porta;
	public double anda;
	/** as molas, so na tela: o nariz sobe ou desce, o corpo deita na curva, a lataria flutua, e as rodas da frente viram; em radianos e blocos */
	public float arfaAntes, arfa, rolaAntes, rola, sobeAntes, sobe, volanteAntes, volante;
	private float vArfa, vRola;
	private double alvoX = Double.NaN;
	private int falta;

	public Carro(EntityType<?> t, Level m) {
		super(t, m);
		noPhysics = true;
	}

	/** o carro parado no estacionamento */
	static Carro estacionar(ServerLevel m) {
		Carro c = new Carro(Coisas.CARRO.get(), m);
		c.moveTo(PARA, Mata.CHAO + 1, VAGA, 90, 0);
		c.desligar(true);
		m.addFreshEntity(c);
		return c;
	}

	public boolean freando() {
		return entityData.get(FREIO);
	}

	public void frear(boolean sim) {
		entityData.set(FREIO, sim);
	}

	public boolean desligado() {
		return entityData.get(DESLIGADO);
	}

	public void desligar(boolean sim) {
		entityData.set(DESLIGADO, sim);
	}

	@Override
	public boolean isPickable() {
		return !guiado;
	}

	@Override
	public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player j, net.minecraft.world.InteractionHand mao) {
		if (j instanceof net.minecraft.server.level.ServerPlayer q && mao == net.minecraft.world.InteractionHand.MAIN_HAND)
			Missao.noCarro(q, this);
		return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
	}

	/** um passo da cena, virando; para tras quando a frente aponta para o lado contrario do passo */
	public void guiar(net.minecraft.world.phys.Vec3 v, float giro, float quantoPorta) {
		double dx = v.x - getX(), dz = v.z - getZ(), g = Math.toRadians(giro);
		rodasAntes = rodas;
		portaAntes = porta;
		porta = quantoPorta;
		double antes = anda;
		anda = -Math.sin(g) * dx + Math.cos(g) * dz;
		rodas += (float) anda;
		float virou = Mth.wrapDegrees(giro - getYRot());
		setYRot(getYRot() + virou);
		setPos(v.x, getY(), v.z);
		balanca(antes, virou);
	}

	private void balanca(double antes, float virou) {
		arfaAntes = arfa;
		rolaAntes = rola;
		sobeAntes = sobe;
		volanteAntes = volante;
		if (Math.abs(anda) > 3 || Math.abs(anda - antes) > 0.3) {                            // foi posto em outro lugar: nao e movimento
			rodas = rodasAntes;
			anda = 0;
			return;
		}
		float corre = (float) Math.min(1, Math.abs(anda) / 0.5);
		vArfa = (vArfa + (Mth.clamp((float) (anda - antes) * 4.2F, -0.05F, 0.05F) + 0.005F * corre * Mth.sin(rodas * 0.31F) - arfa) * 0.10F) * 0.80F;
		vRola = (vRola + (Mth.clamp((float) (virou * anda) * 0.045F, -0.055F, 0.055F) + 0.006F * corre * Mth.sin(rodas * 0.19F + 1) - rola) * 0.09F) * 0.80F;
		arfa += vArfa;
		rola += vRola;
		sobe = 0.013F * corre * Mth.sin(rodas * 0.23F + 2) + 0.007F * corre * Mth.sin(rodas * 0.47F);
		if (Math.abs(anda) > 0.02)                                                       // o quanto as rodas viram para fazer essa curva
			volante += (Mth.clamp((float) Math.atan(3.07 * Math.toRadians(virou) / anda), -0.6F, 0.6F) - volante) * 0.3F;
	}

	/** abre a porta um instante, para pegar o que esta la dentro */
	void abrir() {
		if (fecha == 0)
			level().playSound(null, this, Coisas.som("porta_carro"), net.minecraft.sounds.SoundSource.NEUTRAL, 0.5F, 1.3F);
		fecha = 34;
		entityData.set(ABERTA, true);
	}

	/** parado ele fica sempre deitado de leste a oeste: a caixa e comprida, para dar para clicar no carro todo */
	@Override
	protected AABB makeBoundingBox() {
		return guiado ? super.makeBoundingBox() : new AABB(getX() - 2.8, getY(), getZ() - 1.05, getX() + 2.8, getY() + 2.3, getZ() + 1.05);
	}

	/** um passo da cena */
	public void guiar(double x, float quantoPorta) {
		rodasAntes = rodas;
		portaAntes = porta;
		porta = quantoPorta;
		anda = getX() - x;
		rodas += (float) anda;
		setPos(x, getY(), getZ());
	}

	@Override
	public void tick() {
		super.tick();
		if (guiado)
			return;
		if (level().isClientSide) {
			rodasAntes = rodas;
			if (falta > 0)
				setPos(Mth.lerp(1.0 / falta--, getX(), alvoX), getY(), getZ());
			anda = xo - getX();
			rodas += (float) anda;
			portaAntes = porta;
			porta = Mth.approach(porta, entityData.get(ABERTA) ? 1 : 0, 0.12F);
			return;
		}
		if (fecha > 0 && --fecha == 0) {
			entityData.set(ABERTA, false);
			level().playSound(null, this, Coisas.som("porta_carro"), net.minecraft.sounds.SoundSource.NEUTRAL, 0.7F, 1);
		}
	}

	@Override
	public void lerpTo(double x, double y, double z, float giro, float olhar, int passos) {
		alvoX = x;
		falta = 3;
		setYRot(giro);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(FREIO, false);
		b.define(DESLIGADO, false);
		b.define(ABERTA, false);
	}

	/** o facho dos farois vai longe */
	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(16);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 160 * 160;
	}

	@Override
	public boolean canBeCollidedWith() {
		return !guiado;
	}

	@Override
	public boolean hurt(DamageSource s, float q) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag t) {
	}
}

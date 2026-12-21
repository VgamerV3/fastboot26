package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;

import java.util.HashMap;
import java.util.Map;

/**
 * Defers parsing equipment asset JSONs in {@link EquipmentAssetManager} during Stage-1 boot.
 */
@Mixin(value = SimpleJsonResourceReloadListener.class, priority = 900)
public abstract class EquipmentAssetManagerStageMixin<T> {
	@WrapMethod(method = "prepare(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)Ljava/util/Map;")
	private Map<Identifier, T> fastboot26$skipEquipmentAssetsInStage1(
		ResourceManager resourceManager,
		ProfilerFiller profiler,
		Operation<Map<Identifier, T>> original
	) {
		if (((Object) this instanceof EquipmentAssetManager) && FastBootReloadStage.isStage1Reloading()) {
			return new HashMap<>();
		}
		return original.call(resourceManager, profiler);
	}
}

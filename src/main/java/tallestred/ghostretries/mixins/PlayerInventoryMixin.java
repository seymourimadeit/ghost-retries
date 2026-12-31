package tallestred.ghostretries.mixins;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static tallestred.ghostretries.GhostRetries.PERSISTENCE;
import static tallestred.ghostretries.GhostRetries.getEnchant;

@Mixin(Inventory.class)
public abstract class PlayerInventoryMixin {

    @Shadow
    private final NonNullList<ItemStack> items = NonNullList.withSize(36, ItemStack.EMPTY);

    @Shadow
    @Final
    public Player player;

    @Inject(at = @At(value = "HEAD", target = "Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;"), method = "dropAll", cancellable = true)
    public void dropAll(CallbackInfo ci) {
        for (int i = 0; i < this.items.size(); i++) {
            ItemStack itemStack = this.items.get(i);
            if (itemStack.getEnchantmentLevel(getEnchant(PERSISTENCE, player.registryAccess())) > 0)
                ci.cancel();
        }
    }
}

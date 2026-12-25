package tallestred.ghostretries.client.render;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.item.component.ResolvableProfile;

public class GhostRenderState extends HumanoidRenderState {
    public ResolvableProfile profile;
    public String deathCause;
}

package tallestred.ghostretries.config;

import com.google.common.collect.ImmutableList;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;

public class Config {
    public static final ModConfigSpec COMMON_SPEC;
    public static final CommonConfig COMMON;
    public static final ModConfigSpec CLIENT_SPEC;
    public static final ClientConfig CLIENT;

    static {
        final Pair<CommonConfig, ModConfigSpec> specPair = new ModConfigSpec.Builder().configure(CommonConfig::new);
        COMMON = specPair.getLeft();
        COMMON_SPEC = specPair.getRight();
        final Pair<ClientConfig, ModConfigSpec> specPair2 = new ModConfigSpec.Builder().configure(ClientConfig::new);
        CLIENT = specPair2.getLeft();
        CLIENT_SPEC = specPair2.getRight();
    }

    public static class CommonConfig {
        public final ModConfigSpec.BooleanValue enableRecoveryCompassChange;
        public final ModConfigSpec.BooleanValue recoveryCompassDoDimensionCheck;
        public final ModConfigSpec.IntValue rangeLimit;
        public CommonConfig(ModConfigSpec.Builder builder) {
            this.enableRecoveryCompassChange = builder.define("Enable recovery compass change", true);
            this.recoveryCompassDoDimensionCheck = builder.define("Allow players to use recovery compass teleportation only if in the same dimension as the death point?", true);
            this.rangeLimit = builder.defineInRange("Range limit", 1000, -1, Integer.MAX_VALUE);
        }
    }

    public static class ClientConfig {
        public final ModConfigSpec.ConfigValue<List<? extends String>> deathCauseColors;
        public ClientConfig(ModConfigSpec.Builder builder) {
            this.deathCauseColors = builder.comment("Ghosts that spawn from specific death causes will have these colors. Format is deathcause:decimalColor. Use https://www.checkyourmath.com/convert/color/rgb_decimal.php to convert rgb values to decimal values.").comment("Example values: \"lava:16744192\", \"drown:255\"").defineListAllowEmpty("Death cause correlation with colors", ImmutableList.of(""), () -> "", obj -> true);
        }
    }
}

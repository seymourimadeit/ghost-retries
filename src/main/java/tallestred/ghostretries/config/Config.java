package tallestred.ghostretries.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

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
        public CommonConfig(ModConfigSpec.Builder builder) {

        }
    }

    public static class ClientConfig {
        public ClientConfig(ModConfigSpec.Builder builder) {

        }
    }
}

package net.chauvedev.woodencog.util;

import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.common.ForgeConfigSpec;

public final class TfcHeatTooltip {
    // TFC split the old temperature enum into climate and item enums.
    private static final ClassValue<Optional<Method>> FORMATTERS = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> style) {
            try {
                return Optional.of(style.getMethod("formatColored", float.class));
            } catch (NoSuchMethodException exception) {
                return Optional.empty();
            }
        }
    };

    private TfcHeatTooltip() {}

    public static MutableComponent formatColored(ForgeConfigSpec.EnumValue<?> config, float temperature) {
        Enum<?> style = config.get();
        Method formatter = FORMATTERS.get(style.getDeclaringClass()).orElse(null);
        if (formatter == null) {
            return null;
        }
        try {
            return (MutableComponent) formatter.invoke(style, temperature);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not format the TFC item temperature", exception);
        }
    }
}

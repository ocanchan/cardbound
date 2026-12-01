package com.cardbound.api;

/** Runs a custom {@code "action"}. Register with {@link com.cardbound.Cardbound#registerAction}. */
@FunctionalInterface
public interface EffectHandler {
    void apply(EffectContext ctx);
}

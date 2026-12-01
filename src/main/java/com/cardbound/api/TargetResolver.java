package com.cardbound.api;

import java.util.List;

/** Resolves a custom {@code "target"} to units. Register with {@link com.cardbound.Cardbound#registerTarget}. */
@FunctionalInterface
public interface TargetResolver {
    List<Unit> resolve(EffectContext ctx);
}

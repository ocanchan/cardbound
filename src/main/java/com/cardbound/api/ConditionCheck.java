package com.cardbound.api;

/** Answers a custom {@code "if"} condition (used by attack bonuses). Register with {@link com.cardbound.Cardbound#registerCondition}. */
@FunctionalInterface
public interface ConditionCheck {
    boolean test(EffectContext ctx);
}

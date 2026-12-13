package com.auranite.abloom.util;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Legacy metadata annotation. NeoForge and Abloom do not read it at runtime; use {@link
 * DamageModificationManager#registerModifier} to participate in the Abloom damage pipeline.
 *
 * @deprecated This annotation does not control event ordering.
 * @since 1.0.0
 */
@Deprecated(forRemoval = false)
@Retention(RetentionPolicy.RUNTIME)
@Target(java.lang.annotation.ElementType.METHOD)
@Documented
public @interface DamagePriority {
    int HIGHEST = 300;
    int HIGH = 200;
    int NORMAL = 0;
    int LOW = -100;
    int LOWEST = -300;

    /**
     * Значение приоритета обработки события урона.
     *
     * @return значение приоритета (по умолчанию 0)
     */
    int value() default NORMAL;
}

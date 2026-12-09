package com.auranite.abloom.handler;

/** Modified damage and the flags used by damage number packets. */
record CritResult(float damage, boolean isCrit, boolean isMultiCrit) {}

package com.smp.droidready

import org.junit.jupiter.api.Named
import org.junit.jupiter.params.provider.Arguments

/** One row of a test table, shown in reports as [name]. */
fun <T> case(name: String, value: T): Arguments = Arguments.of(Named.of(name, value))

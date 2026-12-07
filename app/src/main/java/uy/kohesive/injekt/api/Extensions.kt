package uy.kohesive.injekt.api

import uy.kohesive.injekt.Injekt

inline fun <reified T> InjektFactory.get(): T {
    return getInstance(T::class.java) as T
}

// Top-level getInjekt (non-generic) expected by extensions
fun getInjekt(): InjektScope = uy.kohesive.injekt.Injekt
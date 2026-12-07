package uy.kohesive.injekt.api

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

open class FullTypeReference<T> : TypeReference {
    override val type: Type by lazy {
        val superclass = javaClass.genericSuperclass
        if (superclass is ParameterizedType) {
            superclass.actualTypeArguments.firstOrNull() ?: Any::class.java
        } else {
            Any::class.java
        }
    }
}
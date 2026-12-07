package uy.kohesive.injekt

import android.app.Application
import android.content.Context
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.serialization.json.Json
import uy.kohesive.injekt.api.InjektFactory
import uy.kohesive.injekt.api.InjektScope
import java.lang.reflect.Type

object Injekt : InjektScope {
    private val instances = mutableMapOf<Type, Any>()

    fun register(type: Type, instance: Any) {
        instances[type] = instance
    }

    inline fun <reified T> addSingleton(instance: T) {
        register(T::class.java, instance as Any)
    }

    fun setApplication(app: Application) {
        register(Application::class.java, app)
        register(Context::class.java, app)
    }

    fun setNetwork(network: NetworkHelper) {
        register(NetworkHelper::class.java, network)
    }

    fun setJson(json: Json) {
        register(Json::class.java, json)
    }

    override fun getInstance(type: Type): Any? {
        instances[type]?.let { return it }
        // Subtype matching for Context/Application
        if (Context::class.java.isAssignableFrom(type as? Class<*> ?: return null)) {
            instances[Context::class.java]?.let { return it }
        }
        return null
    }
}

fun getInjekt(): uy.kohesive.injekt.api.InjektScope = Injekt

inline fun <reified T> injectLazy(): Lazy<T> = lazy { Injekt.getInstance(T::class.java) as T }

// Extension property helpers
val InjektScope_: Any? = null
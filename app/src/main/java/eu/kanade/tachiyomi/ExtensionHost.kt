package eu.kanade.tachiyomi

import android.app.Application
import android.content.Context
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import uy.kohesive.injekt.Injekt

object ExtensionHost {
    lateinit var application: Application
    lateinit var network: NetworkHelper

    @OptIn(ExperimentalSerializationApi::class)
    fun init(application: Application) {
        this.application = application
        network = NetworkHelper(application)
        Injekt.setApplication(application)
        Injekt.setNetwork(network)
        Injekt.setJson(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                explicitNulls = false
                coerceInputValues = true
            }
        )
    }

    val context: Context get() = application
}
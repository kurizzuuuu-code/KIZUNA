package tachiyomi.core.common.util.lang

import kotlinx.coroutines.suspendCancellableCoroutine
import rx.Observable
import rx.Subscriber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun <T> Observable<T>.awaitSingle(): T = suspendCancellableCoroutine { cont ->
    val subscription = subscribe(object : Subscriber<T>() {
        override fun onNext(t: T) {
            if (!cont.isCompleted) cont.resume(t)
        }

        override fun onError(e: Throwable) {
            if (!cont.isCompleted) cont.resumeWithException(e)
        }

        override fun onCompleted() {
            if (!cont.isCompleted) cont.resumeWithException(NoSuchElementException("Observable completed without emitting a value."))
        }
    })
    cont.invokeOnCancellation { subscription.unsubscribe() }
}
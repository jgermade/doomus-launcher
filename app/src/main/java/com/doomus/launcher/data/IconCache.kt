package com.doomus.launcher.data

import com.doomus.launcher.model.ComponentKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

fun interface IconLoader<T : Any> {
    fun load(key: ComponentKey, densityDpi: Int): T?
}

class IconCache<T : Any>(
    private val loader: IconLoader<T>,
    initialDensityDpi: Int,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val lock = Any()
    private val lru = object : LinkedHashMap<ComponentKey, T>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ComponentKey, T>?): Boolean =
            size > maxEntries
    }

    private val inFlightMutex = Mutex()
    private val inFlight = mutableMapOf<ComponentKey, CompletableDeferred<T?>>()

    @Volatile
    private var densityDpi: Int = initialDensityDpi

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    val size: Int
        get() = synchronized(lock) { lru.size }

    fun getCached(key: ComponentKey): T? = synchronized(lock) { lru[key] }

    suspend fun getOrLoad(key: ComponentKey): T? {
        while (true) {
            getCached(key)?.let { return it }

            val targetDensity = densityDpi
            var isOwner = false
            val deferred = inFlightMutex.withLock {
                getCached(key)?.let { return it }
                val existing = inFlight[key]
                if (existing != null && !existing.isCancelled) {
                    existing
                } else {
                    isOwner = true
                    CompletableDeferred<T?>().also { inFlight[key] = it }
                }
            }

            if (isOwner) {
                try {
                    val loaded = withContext(ioDispatcher) {
                        loader.load(key, targetDensity)
                    }
                    if (loaded != null && targetDensity == densityDpi) {
                        synchronized(lock) {
                            lru[key] = loaded
                        }
                    }
                    deferred.complete(loaded)
                    return loaded
                } catch (e: CancellationException) {
                    deferred.cancel(e)
                    throw e
                } catch (t: Throwable) {
                    deferred.completeExceptionally(t)
                    throw t
                } finally {
                    withContext(NonCancellable) {
                        inFlightMutex.withLock {
                            if (inFlight[key] === deferred) {
                                inFlight.remove(key)
                            }
                        }
                    }
                }
            } else {
                try {
                    return deferred.await()
                } catch (_: CancellationException) {
                    // If the owner was cancelled while this caller is still active, retry.
                    currentCoroutineContext().ensureActive()
                }
            }
        }
    }

    fun invalidatePackage(packageName: String, userSerial: Long) {
        val removed = synchronized(lock) {
            val iterator = lru.entries.iterator()
            var anyRemoved = false
            while (iterator.hasNext()) {
                val key = iterator.next().key
                if (key.packageName == packageName && key.userSerial == userSerial) {
                    iterator.remove()
                    anyRemoved = true
                }
            }
            anyRemoved
        }
        if (removed) {
            _version.update { it + 1 }
        }
    }

    fun updateDensity(newDensityDpi: Int) {
        if (newDensityDpi == densityDpi) return
        densityDpi = newDensityDpi
        clear()
    }

    fun clear() {
        synchronized(lock) {
            lru.clear()
        }
        _version.update { it + 1 }
    }

    suspend fun preload(keys: List<ComponentKey>) = withContext(ioDispatcher) {
        for (key in keys) {
            getOrLoad(key)
        }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 192
    }
}

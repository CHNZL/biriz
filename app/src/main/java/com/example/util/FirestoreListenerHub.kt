package com.example.util

import com.google.firebase.firestore.ListenerRegistration
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Aynı sınıf veya turnuva alt koleksiyonuna birden fazla ekran/ViewModel tarafından açılan
 * gerçek zamanlı Firestore dinleyicilerini tek bir paylaşımlı akışta birleştiren (multiplexer)
 * ve başvuru sayısı (reference counting) sıfıra düştüğünde dinleyiciyi otomatik kapatan yönetici.
 *
 * - İlk abone Firestore'dan canlı dinleyiciyi başlatır.
 * - Aynı kanala katılan sonraki ekranlar ek Firestore okuması yapmadan son anlık görüntüyü
 *   hemen alır ve canlı güncellemeleri paylaşır.
 * - İsteğe bağlı [keepAliveMs] (örn. 60 sn) verildiğinde son abone ekrandan ayrıldığında
 *   dinleyici kısa bir süre sıcak tutulur; kullanıcı sekmeler arasında geri döndüğünde
 *   sıfır ek Firestore okumasıyla anında kaldığı yerden devam eder.
 * - Oturum kapatma / sınıf değişikliğinde [clearClass] veya [clearAll] tüm bekleyen
 *   zamanlayıcıları iptal edip dinleyicileri anında kapatır.
 */
object FirestoreListenerHub {

    /**
     * Ekran / sekme geçişlerinde gereksiz koleksiyon yeniden okumalarını önleyen
     * varsayılan sıcak tutma (grace keep-alive) süresi.
     * Uygulama ön plandayken bu değerle açılan kanallar oturum boyunca sıcak kalır;
     * uygulama arka plana atıldığında [BACKGROUND_IDLE_CLOSE_MS] sonunda otomatik kapanır.
     */
    const val DEFAULT_SCREEN_KEEP_ALIVE_MS = 10L * 60_000L
    const val FOREGROUND_IDLE_CLOSE_MS = 90_000L
    const val BACKGROUND_IDLE_CLOSE_MS = 15L * 60_000L

    private class SharedChannel<T>(
        val key: String
    ) {
        var upstream: ListenerRegistration? = null
        var upstreamFactory: (((T) -> Unit) -> ListenerRegistration?)? = null
        var isCreatingUpstream: Boolean = false
        var isHibernated: Boolean = false
        var hadError: Boolean = false
        var hadQuotaError: Boolean = false
        var lastErrorAtMs: Long = 0L
        var hasLatest: Boolean = false
        var latestValue: T? = null
        var keepAliveMs: Long = 0L
        var pendingClose: ScheduledFuture<*>? = null
        val subscribers = LinkedHashMap<Long, (T) -> Unit>()
    }

    private val lock = Any()
    private val channels = HashMap<String, SharedChannel<Any?>>()
    private val nextToken = AtomicLong(1L)
    @Volatile
    private var isAppInForeground: Boolean = false
    private val keepAliveExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "biriz-firestore-hub-keepalive").apply { isDaemon = true }
    }

    fun isInForeground(): Boolean = isAppInForeground

    /**
     * Uygulama ön plana geçtiğinde bekleyen tüm kapatma zamanlayıcılarını iptal eder ve
     * uyku moduna alınmış aktif ekran kanallarını kesintisiz biçimde yeniden başlatır.
     * Uygulama arka plana atıldığında aktif abonesi kalmayan sıcak kanalları [BACKGROUND_IDLE_CLOSE_MS]
     * sonra temizce kapatır.
     */
    fun onAppForegroundChanged(inForeground: Boolean) {
        val toCloseNow = mutableListOf<ListenerRegistration>()
        val toResume = mutableListOf<Pair<String, (((Any?) -> Unit) -> ListenerRegistration?)>>()
        synchronized(lock) {
            isAppInForeground = inForeground
            if (inForeground) {
                channels.forEach { (key, ch) ->
                    ch.pendingClose?.cancel(false)
                    ch.pendingClose = null
                    if (ch.subscribers.isEmpty() && ch.upstream != null && ch.keepAliveMs > 0L) {
                        val effectiveFgDelayMs = ch.keepAliveMs.coerceAtMost(FOREGROUND_IDLE_CLOSE_MS)
                        ch.pendingClose = keepAliveExecutor.schedule({
                            closeChannelIfStillIdle(key)
                        }, effectiveFgDelayMs, TimeUnit.MILLISECONDS)
                    }
                    val factory = ch.upstreamFactory
                    val canRetryErrored = ch.hadError &&
                        (!ch.hadQuotaError || !FirestoreQuotaGuard.isForegroundCoolingDown())
                    if ((ch.isHibernated || canRetryErrored) &&
                        ch.upstream == null &&
                        !ch.isCreatingUpstream &&
                        ch.subscribers.isNotEmpty() &&
                        factory != null
                    ) {
                        ch.isHibernated = false
                        ch.hadError = false
                        ch.hadQuotaError = false
                        ch.isCreatingUpstream = true
                        toResume.add(key to factory)
                    }
                }
            } else {
                val keysToRemove = mutableListOf<String>()
                channels.forEach { (key, ch) ->
                    if (ch.subscribers.isEmpty() && ch.upstream != null) {
                        if (ch.keepAliveMs > 0L) {
                            if (ch.pendingClose == null) {
                                val delayMs = ch.keepAliveMs.coerceAtMost(BACKGROUND_IDLE_CLOSE_MS)
                                ch.pendingClose = keepAliveExecutor.schedule({
                                    closeChannelIfStillIdle(key)
                                }, delayMs, TimeUnit.MILLISECONDS)
                            }
                        } else {
                            ch.pendingClose?.cancel(false)
                            ch.pendingClose = null
                            ch.upstream?.let { toCloseNow.add(it) }
                            ch.upstream = null
                            keysToRemove.add(key)
                        }
                    }
                }
                keysToRemove.forEach { channels.remove(it) }
            }
        }
        toCloseNow.forEach {
            try {
                it.remove()
            } catch (_: Exception) {
            }
        }
        toResume.forEach { (key, factory) ->
            val upstreamReg = try {
                factory { value ->
                    dispatch(key, value)
                }
            } catch (_: Exception) {
                null
            }
            var shouldCloseImmediately = false
            synchronized(lock) {
                val ch = channels[key]
                if (ch != null) {
                    ch.isCreatingUpstream = false
                }
                if (upstreamReg == null) {
                    if (ch != null && ch.subscribers.isNotEmpty() && ch.upstream == null) {
                        ch.isHibernated = true
                    }
                } else if (ch == null || ch.subscribers.isEmpty() || !isAppInForeground) {
                    shouldCloseImmediately = true
                    if (ch != null && ch.subscribers.isNotEmpty() && !isAppInForeground && ch.upstream == null) {
                        ch.isHibernated = true
                    }
                } else if (ch.upstream == null) {
                    ch.upstream = upstreamReg
                    ch.isHibernated = false
                } else {
                    shouldCloseImmediately = true
                }
            }
            if (shouldCloseImmediately && upstreamReg != null) {
                try {
                    upstreamReg.remove()
                } catch (_: Exception) {
                }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> subscribe(
        key: String,
        createUpstream: ((T) -> Unit) -> ListenerRegistration?,
        onUpdate: (T) -> Unit,
        keepAliveMs: Long = 0L
    ): ListenerRegistration? {
        if (key.isBlank()) return null

        val safeKeepAlive = keepAliveMs.coerceAtLeast(0L)
        val token = nextToken.getAndIncrement()
        var needsUpstream = false
        var cachedValue: Any? = null
        var hasCached = false

        synchronized(lock) {
            val rawChannel = channels[key]
            val channel = if (rawChannel != null) {
                rawChannel as SharedChannel<T>
            } else {
                SharedChannel<T>(key).also { created ->
                    channels[key] = created as SharedChannel<Any?>
                }
            }
            // Yeni abone geldiği için varsa bekleyen kapatma zamanlayıcısını iptal et (0 ek okuma!)
            channel.pendingClose?.cancel(false)
            channel.pendingClose = null
            channel.upstreamFactory = createUpstream
            if (safeKeepAlive > channel.keepAliveMs) {
                channel.keepAliveMs = safeKeepAlive
            }

            channel.subscribers[token] = onUpdate
            val canRetryErrored = channel.hadError &&
                (!channel.hadQuotaError || !FirestoreQuotaGuard.isForegroundCoolingDown())
            if (channel.upstream == null && !channel.isCreatingUpstream && (!channel.hadError || canRetryErrored)) {
                channel.isCreatingUpstream = true
                channel.isHibernated = false
                channel.hadError = false
                channel.hadQuotaError = false
                needsUpstream = true
            } else if (channel.hasLatest) {
                hasCached = true
                cachedValue = channel.latestValue
            }
        }

        if (hasCached) {
            try {
                onUpdate(cachedValue as T)
            } catch (_: Exception) {
            }
        }

        if (needsUpstream) {
            val upstreamReg = try {
                createUpstream { value ->
                    dispatch(key, value)
                }
            } catch (_: Exception) {
                null
            }

            if (upstreamReg == null) {
                synchronized(lock) {
                    val channel = channels[key] as? SharedChannel<T>
                    if (channel != null) {
                        channel.isCreatingUpstream = false
                        channel.subscribers.remove(token)
                        if (channel.subscribers.isEmpty() && channel.upstream == null) {
                            channel.pendingClose?.cancel(false)
                            channel.pendingClose = null
                            channels.remove(key)
                        }
                    }
                }
                return null
            }

            var shouldCloseImmediately = false
            synchronized(lock) {
                val channel = channels[key] as? SharedChannel<T>
                if (channel != null) {
                    channel.isCreatingUpstream = false
                }
                if (channel == null || channel.subscribers.isEmpty()) {
                    shouldCloseImmediately = true
                    if (channel != null && channel.upstream == null) {
                        channel.pendingClose?.cancel(false)
                        channel.pendingClose = null
                        channels.remove(key)
                    }
                } else if (channel.upstream == null) {
                    channel.upstream = upstreamReg
                } else {
                    shouldCloseImmediately = true
                }
            }

            if (shouldCloseImmediately) {
                try {
                    upstreamReg.remove()
                } catch (_: Exception) {
                }
            }
        }

        return ListenerRegistration {
            unsubscribe(key, token)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> dispatch(key: String, value: T) {
        val snapshotCallbacks: List<(T) -> Unit> = synchronized(lock) {
            val channel = channels[key] as? SharedChannel<T> ?: return
            channel.hadError = false
            channel.hadQuotaError = false
            channel.latestValue = value
            channel.hasLatest = true
            channel.subscribers.values.toList()
        }
        snapshotCallbacks.forEach { callback ->
            try {
                callback(value)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Firestore snapshot dinleyicisi hata (ör. RESOURCE_EXHAUSTED veya geçici bağlantı hatası)
     * aldığında SDK ilgili [ListenerRegistration] akışını kalıcı olarak durdurur.
     * Bu metod ölü üst akışı temizleyerek ön plana dönüşte veya kota yenilendiğinde
     * [retryErroredChannels] / [onAppForegroundChanged] ile akışın yeniden kurulmasını sağlar.
     */
    fun reportUpstreamError(
        key: String,
        error: Throwable? = null,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (key.isBlank()) return
        val toRemove: ListenerRegistration? = synchronized(lock) {
            val ch = channels[key] ?: return
            val existing = ch.upstream
            ch.upstream = null
            ch.isCreatingUpstream = false
            ch.hadError = true
            ch.hadQuotaError = FirestoreQuotaGuard.isQuotaExceededError(error)
            ch.lastErrorAtMs = nowMs
            existing
        }
        if (toRemove != null) {
            try {
                toRemove.remove()
            } catch (_: Exception) {
            }
        }
    }

    fun hasErroredUpstream(key: String): Boolean {
        if (key.isBlank()) return false
        synchronized(lock) {
            val ch = channels[key] ?: return false
            return ch.upstream == null && ch.hadError
        }
    }

    fun retryErroredChannels(keyPrefix: String? = null, force: Boolean = false): Int {
        val toResume = mutableListOf<Pair<String, (((Any?) -> Unit) -> ListenerRegistration?)>>()
        val cooldownActive = !force && FirestoreQuotaGuard.isForegroundCoolingDown()
        synchronized(lock) {
            channels.forEach { (key, ch) ->
                if (!keyPrefix.isNullOrBlank() && !key.startsWith(keyPrefix)) return@forEach
                val factory = ch.upstreamFactory ?: return@forEach
                val eligible = ch.upstream == null &&
                    !ch.isCreatingUpstream &&
                    ch.subscribers.isNotEmpty() &&
                    (ch.hadError || ch.isHibernated) &&
                    (force || !ch.hadQuotaError || !cooldownActive)
                if (eligible) {
                    ch.isHibernated = false
                    ch.hadError = false
                    ch.hadQuotaError = false
                    ch.isCreatingUpstream = true
                    toResume.add(key to factory)
                }
            }
        }
        var resumedCount = 0
        toResume.forEach { (key, factory) ->
            val upstreamReg = try {
                factory { value ->
                    dispatch(key, value)
                }
            } catch (_: Exception) {
                null
            }
            var shouldCloseImmediately = false
            synchronized(lock) {
                val ch = channels[key]
                if (ch != null) {
                    ch.isCreatingUpstream = false
                }
                if (upstreamReg == null) {
                    if (ch != null && ch.subscribers.isNotEmpty() && ch.upstream == null) {
                        ch.hadError = true
                    }
                } else if (ch == null || ch.subscribers.isEmpty()) {
                    shouldCloseImmediately = true
                } else if (ch.upstream == null) {
                    ch.upstream = upstreamReg
                    ch.isHibernated = false
                    ch.hadError = false
                    ch.hadQuotaError = false
                    resumedCount++
                } else {
                    shouldCloseImmediately = true
                }
            }
            if (shouldCloseImmediately && upstreamReg != null) {
                try {
                    upstreamReg.remove()
                } catch (_: Exception) {
                }
            }
        }
        return resumedCount
    }

    private fun unsubscribe(key: String, token: Long) {
        var toCloseNow: ListenerRegistration? = null
        synchronized(lock) {
            val channel = channels[key] ?: return
            channel.subscribers.remove(token)
            if (channel.subscribers.isEmpty()) {
                val delayMs = channel.keepAliveMs
                if (delayMs > 0L && channel.upstream != null) {
                    channel.pendingClose?.cancel(false)
                    val effectiveDelayMs = if (isAppInForeground) {
                        delayMs.coerceAtMost(FOREGROUND_IDLE_CLOSE_MS)
                    } else {
                        delayMs.coerceAtMost(BACKGROUND_IDLE_CLOSE_MS)
                    }
                    channel.pendingClose = keepAliveExecutor.schedule({
                        closeChannelIfStillIdle(key)
                    }, effectiveDelayMs, TimeUnit.MILLISECONDS)
                } else if (!channel.isCreatingUpstream) {
                    channel.pendingClose?.cancel(false)
                    channel.pendingClose = null
                    channels.remove(key)
                    toCloseNow = channel.upstream
                    channel.upstream = null
                }
            }
        }
        if (toCloseNow != null) {
            try {
                toCloseNow?.remove()
            } catch (_: Exception) {
            }
        }
    }

    private fun closeChannelIfStillIdle(key: String) {
        val toClose: ListenerRegistration? = synchronized(lock) {
            val channel = channels[key] ?: return
            if (channel.subscribers.isNotEmpty()) {
                channel.pendingClose = null
                return
            }
            channel.pendingClose = null
            channels.remove(key)
            channel.upstream.also { channel.upstream = null }
        }
        if (toClose != null) {
            try {
                toClose.remove()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Belirli bir kanala artık aktif abone kalmadıysa (ör. dar `_home` kanalı yerine
     * tam koleksiyon kanalı açıldığında) ön planda bile beklemeden üst akışı hemen kapatır.
     */
    fun closeChannelIfIdle(key: String): Boolean {
        if (key.isBlank()) return false
        val toClose: ListenerRegistration? = synchronized(lock) {
            val channel = channels[key] ?: return false
            if (channel.subscribers.isNotEmpty() || channel.isCreatingUpstream) {
                return false
            }
            channel.pendingClose?.cancel(false)
            channel.pendingClose = null
            channels.remove(key)
            channel.upstream.also { channel.upstream = null }
        }
        if (toClose != null) {
            try {
                toClose.remove()
            } catch (_: Exception) {
            }
        }
        return true
    }

    fun closeIdleChannelsByPrefix(prefix: String): Int {
        if (prefix.isBlank()) return 0
        val toClose = mutableListOf<ListenerRegistration>()
        synchronized(lock) {
            val idleKeys = channels.entries
                .filter { (k, ch) -> k.startsWith(prefix) && ch.subscribers.isEmpty() && !ch.isCreatingUpstream }
                .map { it.key }
            idleKeys.forEach { k ->
                val ch = channels.remove(k)
                ch?.pendingClose?.cancel(false)
                ch?.pendingClose = null
                ch?.upstream?.let { toClose.add(it) }
                ch?.upstream = null
            }
        }
        toClose.forEach {
            try {
                it.remove()
            } catch (_: Exception) {
            }
        }
        return toClose.size
    }

    /**
     * Uygulama arka planda bekleme süresini doldurup uyku moduna geçtiğinde abonesi kalmamış
     * tüm sıcak kanalları ek gecikme olmadan anında kapatır.
     */
    fun closeIdleChannelsNow() {
        val toClose = mutableListOf<ListenerRegistration>()
        synchronized(lock) {
            if (isAppInForeground) return
            val keysToRemove = mutableListOf<String>()
            channels.forEach { (key, ch) ->
                if (ch.subscribers.isEmpty()) {
                    ch.pendingClose?.cancel(false)
                    ch.pendingClose = null
                    ch.upstream?.let { toClose.add(it) }
                    ch.upstream = null
                    keysToRemove.add(key)
                }
            }
            keysToRemove.forEach { channels.remove(it) }
        }
        toClose.forEach {
            try {
                it.remove()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Uygulama arka planda 3+ dakika kaldığında SADECE boş kanalları değil,
     * Android onStop'ta dispose edilmeyen Compose ekran dinleyicilerinin de Firestore
     * üst akışlarını (upstream) uyku moduna alır; kullanıcı uygulamaya geri döndüğünde
     * [onAppForegroundChanged](true) bu ekran kanallarını kesintisiz yeniden bağlar.
     */
    fun hibernateAllUpstreamsForBackground() {
        val toClose = mutableListOf<ListenerRegistration>()
        synchronized(lock) {
            if (isAppInForeground) return
            val keysToRemove = mutableListOf<String>()
            channels.forEach { (key, ch) ->
                ch.pendingClose?.cancel(false)
                ch.pendingClose = null
                if (ch.subscribers.isEmpty()) {
                    ch.upstream?.let { toClose.add(it) }
                    ch.upstream = null
                    ch.isHibernated = false
                    keysToRemove.add(key)
                } else {
                    ch.upstream?.let { toClose.add(it) }
                    ch.upstream = null
                    ch.isHibernated = true
                }
            }
            keysToRemove.forEach { channels.remove(it) }
        }
        toClose.forEach {
            try {
                it.remove()
            } catch (_: Exception) {
            }
        }
    }

    fun openUpstreamCount(): Int {
        synchronized(lock) {
            return channels.values.count { it.upstream != null }
        }
    }

    fun activeChannelCount(): Int {
        synchronized(lock) {
            return channels.size
        }
    }

    fun subscriberCount(key: String): Int {
        synchronized(lock) {
            return channels[key]?.subscribers?.size ?: 0
        }
    }

    fun hasWarmCachedValue(key: String): Boolean {
        synchronized(lock) {
            val ch = channels[key] ?: return false
            return ch.upstream != null && ch.hasLatest
        }
    }

    fun clearClass(classId: String) {
        if (classId.isBlank()) return
        val suffix = ":$classId"
        val toClose = mutableListOf<ListenerRegistration>()
        synchronized(lock) {
            val keys = channels.keys.filter { it.endsWith(suffix) || it.contains("$suffix:") }
            keys.forEach { k ->
                val ch = channels.remove(k)
                ch?.pendingClose?.cancel(false)
                ch?.pendingClose = null
                ch?.subscribers?.clear()
                ch?.upstream?.let { toClose.add(it) }
            }
        }
        toClose.forEach {
            try {
                it.remove()
            } catch (_: Exception) {
            }
        }
    }

    fun clearAll() {
        val toClose = mutableListOf<ListenerRegistration>()
        synchronized(lock) {
            channels.values.forEach { ch ->
                ch.pendingClose?.cancel(false)
                ch.pendingClose = null
                ch.subscribers.clear()
                ch.upstream?.let { toClose.add(it) }
            }
            channels.clear()
        }
        toClose.forEach {
            try {
                it.remove()
            } catch (_: Exception) {
            }
        }
    }
}


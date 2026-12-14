package com.oryvex.voxlink.shared.audio

import java.util.concurrent.locks.ReentrantLock

actual class PlatformLock actual constructor() {
    private val delegate = ReentrantLock()
    actual fun lock() = delegate.lock()
    actual fun unlock() = delegate.unlock()
}

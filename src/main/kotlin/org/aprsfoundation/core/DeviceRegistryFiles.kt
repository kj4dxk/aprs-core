package org.aprsfoundation.core

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.AtomicMoveNotSupportedException
import kotlinx.coroutines.*

/** Shared JVM adapter for Windows, Android and Linux. The caller owns network routing. */
object DeviceRegistryFiles {
    fun start(scope: CoroutineScope, directory: Path, fetch: () -> String): Job = scope.launch(Dispatchers.IO) {
        val path = directory.resolve(DeviceRegistry.fileName)
        var next = runCatching {
            require(Files.size(path) <= 2_000_000)
            DeviceRegistry.installFile(Files.readAllBytes(path).toString(Charsets.UTF_8))
        }.getOrElse {
            val seed = DeviceRegistry.initialFile(System.currentTimeMillis())
            runCatching { save(path, seed) }
            DeviceRegistry.installFile(seed)
        }
        while (isActive) {
            val now = System.currentTimeMillis()
            delay((DeviceRegistry.validNextCheck(next, now) - now).coerceAtMost(3600000))
            if (next - System.currentTimeMillis() in 1..DeviceRegistry.weekMillis) continue
            try {
                val file = DeviceRegistry.updatedFile(runInterruptible { fetch() }, System.currentTimeMillis())
                save(path, file)
                next = DeviceRegistry.installFile(file)
            } catch (cancelled: CancellationException) { throw cancelled }
              catch (_: Exception) { next = System.currentTimeMillis() + DeviceRegistry.retryMillis }
        }
    }
    private fun save(path: Path, text: String) {
        Files.createDirectories(path.parent)
        val temp = Files.createTempFile(path.parent, "device-ids-", ".tmp")
        try {
            Files.write(temp, text.toByteArray(Charsets.UTF_8))
            try { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
            catch (_: AtomicMoveNotSupportedException) { Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING) }
        } finally { Files.deleteIfExists(temp) }
    }
}

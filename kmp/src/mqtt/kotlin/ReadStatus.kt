package example.review.mqtt

import com.jdcr.jdcrmqtt.JdcrMqttManager
import com.jdcr.jdcrmqtt.MqttOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class StatusReadTimeout : Exception("读取设备状态超时")

// 每个活跃客户端使用不同的标识。
suspend fun readStatus(clientId: String, host: String): Result<String> = try {
    val client = JdcrMqttManager(
        clientId, host, 8883,
        MqttOptions(tls = true, cleanSession = true, autoReconnect = false),
    )
    try {
        val status = withTimeoutOrNull(15_000) {
            val messages = client.connect().getOrThrow()
            client.subscribe("device/status").getOrThrow()
            messages.first { it.topic == "device/status" }.payload
        }
        if (status == null) Result.failure(StatusReadTimeout()) else Result.success(status)
    } finally {
        client.close()
    }
} catch (cancel: CancellationException) {
    throw cancel
} catch (failure: Exception) {
    Result.failure(failure)
}

package alrawdhi.musahafmadina.sync

import android.bluetooth.BluetoothManager
import android.content.Context
import android.location.LocationManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredDevice(
    val endpointId: String,
    val name: String,
    val hostAddress: String? = null,
    val port: Int = 0
)

sealed interface NearbySyncStatus {
    data object Idle : NearbySyncStatus
    data object Advertising : NearbySyncStatus
    data object Discovering : NearbySyncStatus
    data class Connecting(val deviceName: String) : NearbySyncStatus
    data class Connected(val endpointId: String, val deviceName: String) : NearbySyncStatus
    data class Success(val message: String) : NearbySyncStatus
    data class Error(val message: String) : NearbySyncStatus
}

data class NearbySyncUiState(
    val status: NearbySyncStatus = NearbySyncStatus.Idle,
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val pendingIncomingJson: String? = null,
    val pendingIncomingAudioFile: File? = null,
    val transferProgressPercent: Int? = null,
    val activeTransferDescription: String? = null
)

class NearbySyncManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client: ConnectionsClient by lazy { Nearby.getConnectionsClient(context) }
    private val nsdManager: NsdManager? by lazy { context.getSystemService(Context.NSD_SERVICE) as? NsdManager }
    private val serviceId = "alrawdhi.musahafmadina.nearby"
    private val nsdServiceType = "_mushafsync._tcp."
    private val localDeviceName = "${Build.MANUFACTURER} ${Build.MODEL}".replace(":", " ").take(32)

    private val _uiState = MutableStateFlow(NearbySyncUiState())
    val uiState: StateFlow<NearbySyncUiState> = _uiState.asStateFlow()

    private var outgoingJsonPayload: String? = null
    private var outgoingAudioFile: File? = null
    private var outgoingAudioLabel: String? = null
    private var connectedEndpointId: String? = null
    private val incomingFilePayloads = ConcurrentHashMap<Long, Payload>()

    // NSD Wi-Fi fallback state
    private var nsdServerSocket: ServerSocket? = null
    private var nsdRegistrationListener: NsdManager.RegistrationListener? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var isNsdAdvertisingActive = false
    private var isNsdDiscoveringActive = false

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val bytes = payload.asBytes() ?: return
                    val json = String(bytes, StandardCharsets.UTF_8)
                    _uiState.update {
                        it.copy(
                            pendingIncomingJson = json,
                            transferProgressPercent = null,
                            status = NearbySyncStatus.Success("تم استلام بيانات المزامنة من الجهاز القريب")
                        )
                    }
                }
                Payload.Type.FILE -> {
                    incomingFilePayloads[payload.id] = payload
                    _uiState.update {
                        it.copy(
                            transferProgressPercent = 0,
                            activeTransferDescription = "استلام حزمة التلاوات الصوتية..."
                        )
                    }
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            val pct = if (update.totalBytes > 0) {
                ((update.bytesTransferred * 100L) / update.totalBytes).toInt().coerceIn(0, 100)
            } else {
                null
            }

            val incomingPayload = incomingFilePayloads[update.payloadId]
            if (incomingPayload != null) {
                when (update.status) {
                    PayloadTransferUpdate.Status.IN_PROGRESS -> {
                        _uiState.update { it.copy(transferProgressPercent = pct) }
                    }
                    PayloadTransferUpdate.Status.SUCCESS -> {
                        incomingFilePayloads.remove(update.payloadId)
                        scope.launch {
                            val copiedFile = saveReceivedNearbyFilePayload(incomingPayload)
                            if (copiedFile != null) {
                                _uiState.update {
                                    it.copy(
                                        pendingIncomingAudioFile = copiedFile,
                                        transferProgressPercent = null,
                                        activeTransferDescription = null,
                                        status = NearbySyncStatus.Success("تم استلام حزمة التلاوات من الجهاز القريب وجاري استيرادها...")
                                    )
                                }
                            } else {
                                _uiState.update {
                                    it.copy(
                                        transferProgressPercent = null,
                                        activeTransferDescription = null,
                                        status = NearbySyncStatus.Error("تعذر حفظ ملف التلاوات المستلم")
                                    )
                                }
                            }
                        }
                    }
                    PayloadTransferUpdate.Status.FAILURE,
                    PayloadTransferUpdate.Status.CANCELED -> {
                        incomingFilePayloads.remove(update.payloadId)
                        _uiState.update {
                            it.copy(
                                transferProgressPercent = null,
                                activeTransferDescription = null,
                                status = NearbySyncStatus.Error("انقطع نقل حزمة التلاوات قبل اكتماله")
                            )
                        }
                    }
                }
                return
            }

            // Outgoing transfer status updates
            when (update.status) {
                PayloadTransferUpdate.Status.IN_PROGRESS -> {
                    if (outgoingAudioFile != null && pct != null) {
                        _uiState.update { it.copy(transferProgressPercent = pct) }
                    }
                }
                PayloadTransferUpdate.Status.SUCCESS -> {
                    if (outgoingAudioFile != null) {
                        val label = outgoingAudioLabel ?: "حزمة التلاوات"
                        _uiState.update {
                            it.copy(
                                transferProgressPercent = null,
                                activeTransferDescription = null,
                                status = NearbySyncStatus.Success("تم إرسال ($label) بنجاح")
                            )
                        }
                        outgoingAudioFile = null
                        outgoingAudioLabel = null
                    } else if (outgoingJsonPayload != null) {
                        _uiState.update {
                            it.copy(
                                transferProgressPercent = null,
                                status = NearbySyncStatus.Success("تم إرسال العلامات والملاحظات وموضع القراءة بنجاح")
                            )
                        }
                        outgoingJsonPayload = null
                    }
                }
                PayloadTransferUpdate.Status.FAILURE,
                PayloadTransferUpdate.Status.CANCELED -> {
                    if (outgoingAudioFile != null || outgoingJsonPayload != null) {
                        _uiState.update {
                            it.copy(
                                transferProgressPercent = null,
                                status = NearbySyncStatus.Error("تعذر إكمال الإرسال إلى الجهاز القريب")
                            )
                        }
                    }
                }
            }
        }
    }

    private fun saveReceivedNearbyFilePayload(payload: Payload): File? {
        return runCatching {
            val destDir = File(context.cacheDir, "incoming_audio").apply { mkdirs() }
            val dest = File(destDir, "nearby_audio_${System.currentTimeMillis()}.zip")
            val pFile = payload.asFile() ?: return@runCatching null
            val uri = pFile.asUri()
            val openedStream = if (uri != null) {
                context.contentResolver.openInputStream(uri)
            } else {
                @Suppress("DEPRECATION")
                pFile.asJavaFile()?.let { FileInputStream(it) }
            }
            openedStream?.use { input ->
                BufferedOutputStream(FileOutputStream(dest)).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            } ?: return@runCatching null
            if (dest.exists() && dest.length() > 128) dest else null
        }.getOrNull()
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            _uiState.update { it.copy(status = NearbySyncStatus.Connecting(connectionInfo.endpointName)) }
            client.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                connectedEndpointId = endpointId
                _uiState.update {
                    it.copy(status = NearbySyncStatus.Connected(endpointId, "جهاز قريب متصل"))
                }
                outgoingAudioFile?.let { file ->
                    runCatching {
                        val payload = Payload.fromFile(file)
                        _uiState.update { it.copy(transferProgressPercent = 0) }
                        client.sendPayload(endpointId, payload)
                    }
                } ?: outgoingJsonPayload?.let { json ->
                    val payload = Payload.fromBytes(json.toByteArray(StandardCharsets.UTF_8))
                    client.sendPayload(endpointId, payload)
                }
            } else {
                _uiState.update {
                    it.copy(status = NearbySyncStatus.Error("تعذر إتمام الاتصال بالجهاز القريب"))
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            if (connectedEndpointId == endpointId) connectedEndpointId = null
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            _uiState.update { state ->
                val updated = (state.discoveredDevices.filterNot { it.endpointId == endpointId } +
                    DiscoveredDevice(endpointId, info.endpointName))
                state.copy(discoveredDevices = updated)
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _uiState.update { state ->
                state.copy(discoveredDevices = state.discoveredDevices.filterNot { it.endpointId == endpointId })
            }
        }
    }

    fun checkHardwareRadios(): String? {
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btAdapter = btMgr?.adapter

        val isWifiOn = wifiMgr?.isWifiEnabled ?: true
        val isBtOn = btAdapter?.isEnabled ?: true

        if (!isWifiOn && !isBtOn) {
            return "يرجى تشغيل الواي فاي أو البلوتوث لتتمكن من المزامنة مع الأجهزة القريبة."
        }

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            val locMgr = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val isLocOn = locMgr?.isLocationEnabled ?: true
            if (!isLocOn && !isWifiOn) {
                return "يتطلب أندرويد تفعيل «خدمات الموقع (GPS)» والواي فاي للمزامنة مع الأجهزة القريبة."
            }
        }
        return null
    }

    private fun parseNearbyError(err: Throwable, action: String): String {
        val msg = err.localizedMessage.orEmpty()
        return when {
            msg.contains("8007", ignoreCase = true) || msg.contains("STATUS_RADIO_ERROR", ignoreCase = true) ->
                "تم التحويل تلقائياً إلى المزامنة عبر الواي فاي المحلي (تأكد من اتصال الجهازين بنفس الشبكة أو نقطة الاتصال، أو فعّل البلوتوث والموقع للمزامنة المباشرة)."
            msg.contains("8008", ignoreCase = true) || msg.contains("STATUS_ALREADY_ADVERTISING", ignoreCase = true) ->
                "جاري البث بالفعل للجهاز الآخر..."
            msg.contains("8009", ignoreCase = true) || msg.contains("STATUS_ALREADY_DISCOVERING", ignoreCase = true) ->
                "جاري البحث بالفعل عن الأجهزة القريبة..."
            msg.contains("8003", ignoreCase = true) || msg.contains("STATUS_ALREADY_CONNECTED_TO_ENDPOINT", ignoreCase = true) ->
                "متصل بالفعل بالجهاز القريب."
            else ->
                "تعذر $action: ${err.localizedMessage ?: "تأكد من تشغيل الواي فاي والبلوتوث"}"
        }
    }

    fun startSending(exportJson: String) {
        stopAll()
        val radioIssue = checkHardwareRadios()
        if (radioIssue != null) {
            _uiState.update { it.copy(status = NearbySyncStatus.Error(radioIssue)) }
            return
        }
        outgoingJsonPayload = exportJson
        outgoingAudioFile = null
        outgoingAudioLabel = null
        _uiState.update { it.copy(activeTransferDescription = "بث العلامات والملاحظات") }
        beginAdvertisingBothChannels()
    }

    fun startSendingAudioFile(zipFile: File, description: String) {
        stopAll()
        val radioIssue = checkHardwareRadios()
        if (radioIssue != null) {
            _uiState.update { it.copy(status = NearbySyncStatus.Error(radioIssue)) }
            return
        }
        outgoingJsonPayload = null
        outgoingAudioFile = zipFile
        outgoingAudioLabel = description
        _uiState.update { it.copy(activeTransferDescription = "إرسال: $description") }
        beginAdvertisingBothChannels()
    }

    private fun beginAdvertisingBothChannels() {
        // Always start local Wi-Fi NSD server as seamless parallel channel
        startNsdAdvertising()

        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .setDisruptiveUpgrade(false)
            .build()
        client.startAdvertising(localDeviceName, serviceId, connectionLifecycleCallback, options)
            .addOnSuccessListener {
                _uiState.update { it.copy(status = NearbySyncStatus.Advertising) }
            }
            .addOnFailureListener { err ->
                if (isNsdAdvertisingActive) {
                    _uiState.update { it.copy(status = NearbySyncStatus.Advertising) }
                } else {
                    _uiState.update {
                        it.copy(status = NearbySyncStatus.Error(parseNearbyError(err, "بدء البث القريب")))
                    }
                }
            }
    }

    fun startReceiving() {
        stopAll()
        val radioIssue = checkHardwareRadios()
        if (radioIssue != null) {
            _uiState.update { it.copy(status = NearbySyncStatus.Error(radioIssue)) }
            return
        }
        outgoingJsonPayload = null
        outgoingAudioFile = null
        outgoingAudioLabel = null

        // Always start local Wi-Fi NSD discovery in parallel
        startNsdDiscovery()

        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()
        client.startDiscovery(serviceId, endpointDiscoveryCallback, options)
            .addOnSuccessListener {
                _uiState.update { it.copy(status = NearbySyncStatus.Discovering) }
            }
            .addOnFailureListener { err ->
                if (isNsdDiscoveringActive) {
                    _uiState.update { it.copy(status = NearbySyncStatus.Discovering) }
                } else {
                    _uiState.update {
                        it.copy(status = NearbySyncStatus.Error(parseNearbyError(err, "البحث عن أجهزة قريبة")))
                    }
                }
            }
    }

    fun connectToDevice(device: DiscoveredDevice) {
        if (device.endpointId.startsWith("nsd:") && !device.hostAddress.isNullOrBlank() && device.port > 0) {
            connectViaNsdSocket(device)
            return
        }
        _uiState.update { it.copy(status = NearbySyncStatus.Connecting(device.name)) }
        client.requestConnection(localDeviceName, device.endpointId, connectionLifecycleCallback)
            .addOnFailureListener { err ->
                _uiState.update { it.copy(status = NearbySyncStatus.Error(parseNearbyError(err, "طلب الاتصال بالجهاز ${device.name}"))) }
            }
    }

    private fun startNsdAdvertising() {
        val mgr = nsdManager ?: return
        runCatching {
            val server = ServerSocket(0)
            nsdServerSocket = server
            val port = server.localPort
            isNsdAdvertisingActive = true
            _uiState.update { it.copy(status = NearbySyncStatus.Advertising) }

            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "Mushaf-$localDeviceName"
                serviceType = nsdServiceType
                setPort(port)
            }

            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {}
                override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(info: NsdServiceInfo) {}
                override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            }
            nsdRegistrationListener = listener
            mgr.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)

            scope.launch {
                while (!server.isClosed) {
                    val socket = runCatching { server.accept() }.getOrNull() ?: break
                    runCatching {
                        socket.use { s ->
                            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                            val fileToSend = outgoingAudioFile
                            if (fileToSend != null && fileToSend.exists()) {
                                val fileLen = fileToSend.length()
                                out.writeInt(NSD_MAGIC_V2)
                                out.writeByte(NSD_TYPE_AUDIO_ZIP)
                                out.writeLong(fileLen)
                                val buf = ByteArray(64 * 1024)
                                var sent = 0L
                                BufferedInputStream(FileInputStream(fileToSend)).use { fis ->
                                    while (true) {
                                        val read = fis.read(buf)
                                        if (read <= 0) break
                                        out.write(buf, 0, read)
                                        sent += read
                                        if (fileLen > 0) {
                                            val pct = ((sent * 100L) / fileLen).toInt().coerceIn(0, 100)
                                            _uiState.update { it.copy(transferProgressPercent = pct) }
                                        }
                                    }
                                }
                                out.flush()
                                val label = outgoingAudioLabel ?: "حزمة التلاوات"
                                _uiState.update {
                                    it.copy(
                                        transferProgressPercent = null,
                                        activeTransferDescription = null,
                                        status = NearbySyncStatus.Success("تم إرسال ($label) عبر الواي فاي بنجاح")
                                    )
                                }
                            } else {
                                val bytes = (outgoingJsonPayload ?: "{}").toByteArray(StandardCharsets.UTF_8)
                                out.writeInt(NSD_MAGIC_V2)
                                out.writeByte(NSD_TYPE_JSON)
                                out.writeLong(bytes.size.toLong())
                                out.write(bytes)
                                out.flush()
                                _uiState.update {
                                    it.copy(
                                        transferProgressPercent = null,
                                        status = NearbySyncStatus.Success("تم إرسال العلامات والملاحظات وموضع القراءة بنجاح")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startNsdDiscovery() {
        val mgr = nsdManager ?: return
        runCatching {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    isNsdDiscoveringActive = true
                    _uiState.update { it.copy(status = NearbySyncStatus.Discovering) }
                }

                override fun onServiceFound(service: NsdServiceInfo) {
                    if (!service.serviceType.contains("mushafsync")) return
                    if (service.serviceName == "Mushaf-$localDeviceName") return
                    @Suppress("DEPRECATION")
                    mgr.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = resolved.host?.hostAddress ?: return
                            val port = resolved.port
                            val displayName = resolved.serviceName.removePrefix("Mushaf-") + " (Wi-Fi)"
                            val id = "nsd:$host:$port"
                            _uiState.update { state ->
                                val updated = state.discoveredDevices.filterNot { it.endpointId == id } +
                                    DiscoveredDevice(id, displayName, host, port)
                                state.copy(discoveredDevices = updated)
                            }
                        }
                    })
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    val prefixName = service.serviceName.removePrefix("Mushaf-")
                    _uiState.update { state ->
                        state.copy(discoveredDevices = state.discoveredDevices.filterNot { it.name.startsWith(prefixName) })
                    }
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    isNsdDiscoveringActive = false
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    isNsdDiscoveringActive = false
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    isNsdDiscoveringActive = false
                }
            }
            nsdDiscoveryListener = listener
            mgr.discoverServices(nsdServiceType, NsdManager.PROTOCOL_DNS_SD, listener)
            isNsdDiscoveringActive = true
        }
    }

    private fun connectViaNsdSocket(device: DiscoveredDevice) {
        _uiState.update { it.copy(status = NearbySyncStatus.Connecting(device.name)) }
        scope.launch {
            runCatching {
                Socket(InetAddress.getByName(device.hostAddress), device.port).use { socket ->
                    val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                    val headerOrLen = input.readInt()
                    if (headerOrLen == NSD_MAGIC_V2) {
                        val type = input.readByte().toInt()
                        val size = input.readLong()
                        when (type) {
                            NSD_TYPE_JSON -> {
                                if (size !in 1..10_000_000L) error("حجم بيانات غير صالح")
                                val bytes = ByteArray(size.toInt())
                                input.readFully(bytes)
                                val json = String(bytes, StandardCharsets.UTF_8)
                                _uiState.update {
                                    it.copy(
                                        pendingIncomingJson = json,
                                        transferProgressPercent = null,
                                        status = NearbySyncStatus.Success("تم استلام بيانات المزامنة من ${device.name}")
                                    )
                                }
                            }
                            NSD_TYPE_AUDIO_ZIP -> {
                                if (size <= 128L) error("حزمة صوتية غير صالحة")
                                _uiState.update {
                                    it.copy(
                                        transferProgressPercent = 0,
                                        activeTransferDescription = "استلام تلاوات من ${device.name}"
                                    )
                                }
                                val destDir = File(context.cacheDir, "incoming_audio").apply { mkdirs() }
                                val dest = File(destDir, "nsd_audio_${System.currentTimeMillis()}.zip")
                                val buf = ByteArray(64 * 1024)
                                var remaining = size
                                var received = 0L
                                BufferedOutputStream(FileOutputStream(dest)).use { fos ->
                                    while (remaining > 0L) {
                                        val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                        val read = input.read(buf, 0, toRead)
                                        if (read < 0) error("انقطع الاتصال أثناء نقل الملف")
                                        fos.write(buf, 0, read)
                                        remaining -= read
                                        received += read
                                        val pct = ((received * 100L) / size).toInt().coerceIn(0, 100)
                                        _uiState.update { it.copy(transferProgressPercent = pct) }
                                    }
                                    fos.flush()
                                }
                                _uiState.update {
                                    it.copy(
                                        pendingIncomingAudioFile = dest,
                                        transferProgressPercent = null,
                                        activeTransferDescription = null,
                                        status = NearbySyncStatus.Success("تم استلام التلاوات من ${device.name} وجاري الحفظ...")
                                    )
                                }
                            }
                            else -> error("نوع بيانات غير معروف")
                        }
                    } else if (headerOrLen in 1..2_000_000) {
                        val bytes = ByteArray(headerOrLen)
                        input.readFully(bytes)
                        val json = String(bytes, StandardCharsets.UTF_8)
                        _uiState.update {
                            it.copy(
                                pendingIncomingJson = json,
                                status = NearbySyncStatus.Success("تم استلام بيانات المزامنة من ${device.name}")
                            )
                        }
                    } else {
                        error("بيانات غير صالحة")
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        transferProgressPercent = null,
                        activeTransferDescription = null,
                        status = NearbySyncStatus.Error("تعذر استلام البيانات عبر الواي فاي: ${err.localizedMessage ?: ""}")
                    )
                }
            }
        }
    }

    fun consumePendingIncomingJson() {
        _uiState.update { it.copy(pendingIncomingJson = null) }
    }

    fun consumePendingIncomingAudioFile() {
        _uiState.update { it.copy(pendingIncomingAudioFile = null) }
    }

    fun stopAll() {
        runCatching {
            client.stopAdvertising()
            client.stopDiscovery()
            client.stopAllEndpoints()
        }
        runCatching { nsdRegistrationListener?.let { nsdManager?.unregisterService(it) } }
        runCatching { nsdDiscoveryListener?.let { nsdManager?.stopServiceDiscovery(it) } }
        runCatching { nsdServerSocket?.close() }
        nsdRegistrationListener = null
        nsdDiscoveryListener = null
        nsdServerSocket = null
        isNsdAdvertisingActive = false
        isNsdDiscoveringActive = false
        connectedEndpointId = null
        incomingFilePayloads.clear()
        _uiState.update {
            it.copy(
                status = NearbySyncStatus.Idle,
                discoveredDevices = emptyList(),
                transferProgressPercent = null,
                activeTransferDescription = null
            )
        }
    }

    companion object {
        private const val NSD_MAGIC_V2 = 0x4D534632 // "MSF2"
        private const val NSD_TYPE_JSON = 1
        private const val NSD_TYPE_AUDIO_ZIP = 2
    }
}

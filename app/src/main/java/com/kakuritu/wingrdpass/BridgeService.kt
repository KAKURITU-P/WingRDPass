package com.kakuritu.wingrdpass

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class BridgeService : Service() {

    @Volatile
    private var running = false

    private var worker: Thread? = null

    @Volatile
    private var activeTcpServer: ServerSocket? = null

    @Volatile
    private var activeTcpSocket: Socket? = null

    @Volatile
    private var activeBluetoothSocket: BluetoothSocket? = null

    @Volatile
    private var activeBluetoothServer: BluetoothServerSocket? = null

    private val preferences: SharedPreferences
        get() = getSharedPreferences(BridgePreferences.NAME, MODE_PRIVATE)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> stopBridge()
            ACTION_START -> {
                val mode = BridgeMode.fromStoredName(intent?.getStringExtra(EXTRA_MODE))
                startBridge(mode)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopBridge()
        super.onDestroy()
    }

    private fun startBridge(mode: BridgeMode) {
        if (running) {
            stopSockets()
            worker?.interrupt()
        }

        if (!hasBluetoothConnectPermission()) {
            BridgeStatus.error("BLUETOOTH_CONNECT permission is required")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        running = true
        publish(BridgeConnectionState.CONNECTING, "Starting ${mode.name}")
        startForeground(NOTIFICATION_ID, buildNotification("Starting bridge"))

        worker = thread(
            start = true,
            isDaemon = true,
            name = "WingRDPass-RFCOMM-bridge",
        ) {
            runBridge(mode)
        }
    }

    private fun runBridge(mode: BridgeMode) {
        try {
            when (mode) {
                BridgeMode.TcpToRfcomm -> runTcpToRfcomm()
                BridgeMode.RfcommToTcp -> runRfcommToTcp()
            }
        } catch (e: Exception) {
            if (running) {
                BridgeStatus.error("Bridge error: ${e.javaClass.simpleName}: ${e.message ?: "unknown"}")
            }
            running = false
        } finally {
            stopSockets()
            if (!running) {
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
            }
        }
    }

    /** TCP server on loopback + Bluetooth RFCOMM client + bidirectional raw stream relay. */
    private fun runTcpToRfcomm() {
        if (!checkBluetoothAvailable()) return

        val address = preferences.getString(BridgePreferences.KEY_DEVICE_ADDRESS, "").orEmpty()
        if (address.isBlank()) {
            fatal("No Bluetooth device address has been saved")
            return
        }

        val server = try {
            ServerSocket(
                BridgeConfig.TCP_PORT,
                1,
                InetAddress.getByName(BridgeConfig.TCP_HOST),
            ).also { activeTcpServer = it }
        } catch (e: Exception) {
            fatal("Cannot listen on ${BridgeConfig.TCP_HOST}:${BridgeConfig.TCP_PORT}: ${e.message}")
            return
        }

        val bluetoothManager = getSystemService(BluetoothManager::class.java)
        val adapter = bluetoothManager?.adapter
        if (adapter == null) {
            fatal("Bluetooth is not supported on this device")
            return
        }

        try {
            while (running) {
                // A new RFCOMM session is opened for each TCP client. The selected
                // address and fixed UUID are read/applied every time the service runs.
                val remoteDevice = try {
                    adapter.getRemoteDevice(address)
                } catch (e: IllegalArgumentException) {
                    fatal("Saved Bluetooth address is invalid: $address")
                    return
                }

                try {
                    val bluetoothSocket = remoteDevice.createRfcommSocketToServiceRecord(BridgeConfig.SPP_UUID)
                    activeBluetoothSocket = bluetoothSocket
                    publish(BridgeConnectionState.CONNECTING, "Connecting Bluetooth to ${deviceLabel(address)}")

                    bluetoothSocket.connect()
                    publish(BridgeConnectionState.CONNECTED, "Bluetooth connected; waiting for TCP")

                    val tcpSocket = server.accept()
                    activeTcpSocket = tcpSocket

                    if (!tcpSocket.inetAddress.isLoopbackAddress) {
                        closeQuietly(tcpSocket)
                        activeTcpSocket = null
                        continue
                    }

                    publish(BridgeConnectionState.CONNECTED, "TCP + Bluetooth connected")
                    relay(
                        leftIn = tcpSocket.getInputStream(),
                        leftOut = tcpSocket.getOutputStream(),
                        rightIn = bluetoothSocket.inputStream,
                        rightOut = bluetoothSocket.outputStream,
                        leftCloseable = tcpSocket,
                        rightCloseable = bluetoothSocket,
                    )
                    activeTcpSocket = null
                    activeBluetoothSocket = null

                    if (running) {
                        publish(BridgeConnectionState.CONNECTING, "Session closed; waiting to reconnect")
                    }
                } catch (e: Exception) {
                    if (!running) break

                    closeQuietly(activeTcpSocket)
                    activeTcpSocket = null
                    closeQuietly(activeBluetoothSocket)
                    activeBluetoothSocket = null

                    publish(
                        BridgeConnectionState.RECONNECTING,
                        "Connection lost; retrying in ${RECONNECT_DELAY_MS / 1000}s: ${e.message ?: e.javaClass.simpleName}",
                    )
                    sleepReconnectDelay()
                }
            }
        } finally {
            closeQuietly(server)
            if (activeTcpServer === server) activeTcpServer = null
        }
    }

    /** Bluetooth RFCOMM server + TCP client to WingRDP + bidirectional raw stream relay. */
    private fun runRfcommToTcp() {
        if (!checkBluetoothAvailable()) return

        val bluetoothManager = getSystemService(BluetoothManager::class.java)
        val adapter = bluetoothManager?.adapter
        if (adapter == null) {
            fatal("Bluetooth is not supported on this device")
            return
        }

        while (running) {
            var bluetoothServer: BluetoothServerSocket? = null
            try {
                bluetoothServer = adapter.listenUsingRfcommWithServiceRecord(
                    BridgeConfig.SERVICE_NAME,
                    BridgeConfig.SPP_UUID,
                )
                activeBluetoothServer = bluetoothServer
                publish(BridgeConnectionState.CONNECTING, "Bluetooth RFCOMM listening; waiting for peer")

                while (running) {
                    val bluetoothSocket = bluetoothServer.accept() ?: continue
                    activeBluetoothSocket = bluetoothSocket
                    publish(BridgeConnectionState.CONNECTING, "Bluetooth connected; connecting TCP")

                    val tcpSocket = connectTcpWithRetry() ?: break
                    activeTcpSocket = tcpSocket
                    publish(BridgeConnectionState.CONNECTED, "Bluetooth + TCP connected")

                    relay(
                        leftIn = bluetoothSocket.inputStream,
                        leftOut = bluetoothSocket.outputStream,
                        rightIn = tcpSocket.getInputStream(),
                        rightOut = tcpSocket.getOutputStream(),
                        leftCloseable = bluetoothSocket,
                        rightCloseable = tcpSocket,
                    )
                    activeBluetoothSocket = null
                    activeTcpSocket = null

                    if (running) {
                        publish(BridgeConnectionState.CONNECTING, "Session closed; waiting for Bluetooth peer")
                    }
                }
            } catch (e: Exception) {
                if (!running) break

                closeQuietly(activeBluetoothSocket)
                activeBluetoothSocket = null
                closeQuietly(activeTcpSocket)
                activeTcpSocket = null
                publish(
                    BridgeConnectionState.RECONNECTING,
                    "Bluetooth listener error; retrying: ${e.message ?: e.javaClass.simpleName}",
                )
                sleepReconnectDelay()
            } finally {
                closeQuietly(bluetoothServer)
                if (activeBluetoothServer === bluetoothServer) activeBluetoothServer = null
            }

            if (running && bluetoothServer != null) sleepReconnectDelay()
        }
    }

    private fun connectTcpWithRetry(): Socket? {
        while (running) {
            var socket: Socket? = null
            try {
                socket = Socket()
                socket.connect(
                    InetSocketAddress(BridgeConfig.TCP_HOST, BridgeConfig.TCP_PORT),
                    TCP_CONNECT_TIMEOUT_MS,
                )
                return socket
            } catch (e: Exception) {
                closeQuietly(socket)
                if (!running) return null
                publish(
                    BridgeConnectionState.RECONNECTING,
                    "Local TCP unavailable; retrying in ${RECONNECT_DELAY_MS / 1000}s",
                )
                sleepReconnectDelay()
            }
        }
        return null
    }

    /**
     * Full-duplex relay. Closing either side releases both; one terminated
     * direction terminates the session, and the outer loops reconnect.
     */
    private fun relay(
        leftIn: InputStream,
        leftOut: OutputStream,
        rightIn: InputStream,
        rightOut: OutputStream,
        leftCloseable: Closeable,
        rightCloseable: Closeable,
    ) {
        val closed = AtomicBoolean(false)

        fun closeAll() {
            if (!closed.compareAndSet(false, true)) return
            closeQuietly(leftCloseable)
            closeQuietly(rightCloseable)
        }

        fun reportPumpError(e: Exception) {
            if (running) {
                publish(
                    BridgeConnectionState.RECONNECTING,
                    "Stream closed: ${e.message ?: e.javaClass.simpleName}",
                )
            }
        }

        val leftToRight = thread(start = true, isDaemon = true, name = "relay-left-to-right") {
            try {
                StreamRelay.copy(leftIn, rightOut)
            } catch (e: Exception) {
                reportPumpError(e)
            } finally {
                closeAll()
            }
        }

        val rightToLeft = thread(start = true, isDaemon = true, name = "relay-right-to-left") {
            try {
                StreamRelay.copy(rightIn, leftOut)
            } catch (e: Exception) {
                reportPumpError(e)
            } finally {
                closeAll()
            }
        }

        leftToRight.join()
        rightToLeft.join()
    }

    private fun checkBluetoothAvailable(): Boolean {
        val bluetoothManager = getSystemService(BluetoothManager::class.java)
        val adapter = bluetoothManager?.adapter
        if (adapter == null) {
            fatal("Bluetooth is not supported on this device")
            return false
        }
        if (!adapter.isEnabled) {
            fatal("Bluetooth is disabled; enable Bluetooth and start again")
            return false
        }
        return true
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    }

    private fun deviceLabel(address: String): String {
        val savedName = preferences.getString(BridgePreferences.KEY_DEVICE_NAME, "").orEmpty()
        return if (savedName.isBlank()) address else "$savedName ($address)"
    }

    private fun fatal(message: String) {
        running = false
        BridgeStatus.error(message)
        publishNotification(message)
    }

    private fun publish(state: BridgeConnectionState, message: String) {
        BridgeStatus.update(state, message)
        publishNotification(message)
    }

    private fun publishNotification(message: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun buildNotification(message: String): Notification =
        Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_launcher)
            .setOngoing(true)
            .build()

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Bridge status",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "WingRDPass Bluetooth bridge connection status"
        }
        manager.createNotificationChannel(channel)
    }

    private fun sleepReconnectDelay() {
        try {
            Thread.sleep(RECONNECT_DELAY_MS)
        } catch (_: InterruptedException) {
            // Stopping the service interrupts reconnect sleeps.
        }
    }

    private fun stopBridge() {
        running = false
        stopSockets()
        worker?.interrupt()
        worker = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        BridgeStatus.idle()
        stopSelf()
    }

    private fun stopSockets() {
        closeQuietly(activeTcpSocket)
        activeTcpSocket = null
        closeQuietly(activeTcpServer)
        activeTcpServer = null
        closeQuietly(activeBluetoothSocket)
        activeBluetoothSocket = null
        closeQuietly(activeBluetoothServer)
        activeBluetoothServer = null
    }

    private fun closeQuietly(closeable: Closeable?) {
        try {
            closeable?.close()
        } catch (_: Exception) {
            // Best-effort socket shutdown.
        }
    }

    companion object {
        const val ACTION_START = "com.kakuritu.wingrdpass.action.START"
        const val ACTION_STOP = "com.kakuritu.wingrdpass.action.STOP"
        const val EXTRA_MODE = "mode"

        private const val NOTIFICATION_CHANNEL_ID = "bridge_status"
        private const val NOTIFICATION_ID = 1
        private const val RECONNECT_DELAY_MS = 2_000L
        private const val TCP_CONNECT_TIMEOUT_MS = 1_500
    }
}

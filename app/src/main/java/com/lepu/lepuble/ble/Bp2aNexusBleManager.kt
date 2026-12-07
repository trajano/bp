package com.lepu.lepuble.ble

import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.Context
import android.util.Log
import no.nordicsemi.android.ble.BleManager
import java.util.UUID

internal data class Bp2aNexusReading(
    val systolic: Int,
    val diastolic: Int,
    val mean: Int,
    val pulse: Int,
    val userSlot: Int,
    val secondsSince2010: Long
)

internal class Bp2aNexusBleManager(
    context: Context,
    private val onSerialNumber: (String) -> Unit,
    private val onProtocolReady: (Boolean) -> Unit,
    private val onReading: (Bp2aNexusReading) -> Unit
) : BleManager(context) {

    private var command: BluetoothGattCharacteristic? = null
    private var acknowledgement: BluetoothGattCharacteristic? = null
    private var userSlot: Byte = 0
    private var loginPending = false
    private var authenticated = false
    private var pendingRecord = ByteArray(0)
    private val pendingFrames = mutableMapOf<String, ByteArray>()
    private var receivingHistory = false
    private var historyProgress = false

    private fun uuid(id: String) = UUID.fromString("0000$id-0000-1000-8000-00805f9b34fb")

    fun readHistory() {
        if (!authenticated) return
        pendingRecord = ByteArray(0)
        receivingHistory = false
        historyProgress = false
        // Selector 1 followed by scope 1 requests all records for the active slot.
        sendCommand(0x4901, byteArrayOf(userSlot, 1, 1))
    }

    private fun sendCommand(opcode: Int, payload: ByteArray) {
        val header = byteArrayOf(0x10, (payload.size + 2).toByte(), (opcode shr 8).toByte(), opcode.toByte())
        writeCharacteristic(command, header + payload, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            .done { Log.d("Bp2aNexus", "TX opcode=$opcode") }
            .fail { _, status -> Log.w("Bp2aNexus", "TX opcode=$opcode failed: $status") }
            .enqueue()
    }

    private fun acknowledge() {
        writeCharacteristic(
            acknowledgement, byteArrayOf(0, 1, 1), BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        ).enqueue()
    }

    private fun receive(channel: String, payload: ByteArray) {
        val bytes = (pendingFrames.remove(channel) ?: ByteArray(0)) + payload
        var offset = 0
        while (offset + 2 <= bytes.size) {
            val type = bytes[offset].toInt() and 0xff
            val length = bytes[offset + 1].toInt() and 0xff
            if (type != 0x10 && type != 0x20 && type != 0x21 && !(type == 0 && length == 1)) {
                offset++
                continue
            }
            val end = offset + 2 + length
            if (end > bytes.size) break
            receiveFrame(channel, bytes.copyOfRange(offset, end))
            offset = end
        }
        if (offset < bytes.size) pendingFrames[channel] = bytes.copyOfRange(offset, bytes.size)
    }

    private fun receiveFrame(channel: String, frame: ByteArray) {
        val type = frame[0].toInt() and 0xff
        val opcode = if ((type == 0x10 || type == 0x20) && frame.size >= 4) uint16(frame, 2) else null
        if (type != 0x21 && opcode != 0x4902) {
            val acknowledgementStatus = if (type == 0) frame[2].toInt() and 0xff else null
            Log.d("Bp2aNexus", "RX $channel type=$type opcode=$opcode size=${frame.size} ack=$acknowledgementStatus")
        }
        when {
            type == 0 && loginPending && frame.size == 3 && frame[2].toInt() == 1 -> {
                loginPending = false
                authenticated = true
                onProtocolReady(true)
            }
            type == 0 && authenticated && frame[2].toInt() != 1 -> {
                Log.w("Bp2aNexus", "History request rejected: ${frame[2].toInt() and 0xff}")
            }
            type == 0x21 && receivingHistory -> {
                pendingRecord += frame.copyOfRange(2, frame.size)
                if (pendingRecord.size >= 21) {
                    receiveRecord(pendingRecord)
                    pendingRecord = ByteArray(0)
                    receivingHistory = false
                }
                acknowledge()
            }
            type != 0 && type != 0x21 && frame.size >= 4 -> {
                when (uint16(frame, 2)) {
                    7 -> {
                        if (frame.size < 12) return
                        userSlot = frame[10]
                        loginPending = true
                        authenticated = false
                        onProtocolReady(false)
                        acknowledge()
                        sendCommand(8, byteArrayOf(1) + frame.copyOfRange(4, 10) + byteArrayOf(0, 2))
                    }
                    0x4902 -> if (authenticated) {
                        receivingHistory = true
                        pendingRecord = frame.copyOfRange(4, frame.size)
                    }
                }
            }
        }
    }

    private fun receiveRecord(bytes: ByteArray) {
        val remaining = uint16(bytes, 0)
        val systolic = uint16(bytes, 6)
        val diastolic = uint16(bytes, 8)
        val mean = uint16(bytes, 10)
        val pulse = uint16(bytes, 14)
        val slot = bytes[16].toInt() and 0xff
        val seconds = (uint16(bytes, 17).toLong() shl 16) or uint16(bytes, 19).toLong()
        if (systolic == 0 && diastolic == 0 && pulse == 0) {
            Log.w("Bp2aNexus", "Empty history record, remaining=$remaining")
            return
        }
        onReading(Bp2aNexusReading(systolic, diastolic, mean, pulse, slot, seconds))
        if (!historyProgress || remaining == 0) {
            Log.i("Bp2aNexus", "Stored history record received, remaining=$remaining")
            historyProgress = true
        }
    }

    private fun uint16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xff) shl 8) or (bytes[offset + 1].toInt() and 0xff)

    override fun getGattCallback(): BleManagerGattCallback = object : BleManagerGattCallback() {
        private var serialNumber: BluetoothGattCharacteristic? = null
        private var notifications: BluetoothGattCharacteristic? = null
        private var acknowledgementNotifications: BluetoothGattCharacteristic? = null
        private var indications: BluetoothGattCharacteristic? = null

        override fun isRequiredServiceSupported(gatt: BluetoothGatt): Boolean {
            val nexus = gatt.getService(uuid("a610")) ?: return false
            notifications = nexus.getCharacteristic(uuid("a621"))
            acknowledgementNotifications = nexus.getCharacteristic(uuid("a625"))
            indications = nexus.getCharacteristic(uuid("a620"))
            command = nexus.getCharacteristic(uuid("a624"))
            acknowledgement = nexus.getCharacteristic(uuid("a622"))
            serialNumber = gatt.getService(uuid("180a"))?.getCharacteristic(uuid("2a25"))
            return (notifications?.properties ?: 0) and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0 &&
                (acknowledgementNotifications?.properties ?: 0) and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0 &&
                (indications?.properties ?: 0) and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0 &&
                (command?.properties ?: 0) and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0 &&
                (acknowledgement?.properties ?: 0) and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
        }

        override fun initialize() {
            setNotificationCallback(notifications).with { _, data -> data.value?.let { receive("A621", it) } }
            setNotificationCallback(acknowledgementNotifications).with { _, data ->
                data.value?.let { receive("A625", it) }
            }
            setIndicationCallback(indications).with { _, data -> data.value?.let { receive("A620", it) } }
            enableNotifications(acknowledgementNotifications)
                .done { Log.d("Bp2aNexus", "A625 acknowledgements enabled") }
                .fail { _, status -> Log.w("Bp2aNexus", "A625 subscription failed: $status") }
                .enqueue()
            enableNotifications(notifications)
                .done { Log.d("Bp2aNexus", "A621 notifications enabled") }
                .fail { _, status -> Log.w("Bp2aNexus", "A621 subscription failed: $status") }
                .enqueue()
            enableIndications(indications)
                .done { Log.d("Bp2aNexus", "A620 indications enabled") }
                .fail { _, status -> Log.w("Bp2aNexus", "A620 subscription failed: $status") }
                .enqueue()
            serialNumber?.let { characteristic ->
                readCharacteristic(characteristic).with { _, data ->
                    data.getStringValue(0)?.trim()?.takeIf { it.isNotEmpty() }?.let(onSerialNumber)
                }.enqueue()
            }
        }

        override fun onServicesInvalidated() {
            command = null
            acknowledgement = null
            authenticated = false
            loginPending = false
            receivingHistory = false
            pendingRecord = ByteArray(0)
            pendingFrames.clear()
            onProtocolReady(false)
            serialNumber = null
            notifications = null
            acknowledgementNotifications = null
            indications = null
        }
    }
}

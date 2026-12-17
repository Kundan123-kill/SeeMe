package com.example.media

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

data class CameraOption(
    val id: String,
    val label: String,
    val isFront: Boolean,
)

data class AudioDeviceOption(
    val id: Int,
    val label: String,
    val type: Int,
)

object DeviceEnumerator {
    fun listCameras(context: Context): List<CameraOption> = runCatching {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
        var frontCount = 0
        var backCount = 0
        var externalCount = 0
        manager.cameraIdList.mapNotNull { id ->
            val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: return@mapNotNull null
            when (chars.get(CameraCharacteristics.LENS_FACING)) {
                CameraCharacteristics.LENS_FACING_FRONT -> {
                    frontCount++
                    val suffix = if (frontCount > 1) " $frontCount" else ""
                    CameraOption(id, "Front camera$suffix", isFront = true)
                }
                CameraCharacteristics.LENS_FACING_BACK -> {
                    backCount++
                    val suffix = if (backCount > 1) " $backCount" else ""
                    CameraOption(id, "Back camera$suffix", isFront = false)
                }
                CameraCharacteristics.LENS_FACING_EXTERNAL -> {
                    externalCount++
                    val suffix = if (externalCount > 1) " $externalCount" else ""
                    CameraOption(id, "External camera$suffix", isFront = false)
                }
                else -> null
            }
        }.sortedByDescending { it.isFront }
    }.getOrDefault(emptyList())

    fun listMicrophones(context: Context): List<AudioDeviceOption> = runCatching {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
        val seen = mutableSetOf<String>()
        manager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .filter {
                it.type in setOf(
                    AudioDeviceInfo.TYPE_BUILTIN_MIC,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                )
            }
            .map { AudioDeviceOption(it.id, formatDeviceLabel(it, isInput = true), it.type) }
            .filter { seen.add(it.label) }
            .ifEmpty { listOf(AudioDeviceOption(-1, "Default microphone", AudioDeviceInfo.TYPE_BUILTIN_MIC)) }
    }.getOrDefault(listOf(AudioDeviceOption(-1, "Default microphone", AudioDeviceInfo.TYPE_BUILTIN_MIC)))

    fun listSpeakers(context: Context): List<AudioDeviceOption> = runCatching {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
        val devices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.availableCommunicationDevices
        } else {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
                it.type in setOf(
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                )
            }
        }
        val seen = mutableSetOf<String>()
        devices
            .map { AudioDeviceOption(it.id, formatDeviceLabel(it, isInput = false), it.type) }
            .filter { seen.add(it.label) }
            .ifEmpty { listOf(AudioDeviceOption(-1, "Speaker", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)) }
    }.getOrDefault(listOf(AudioDeviceOption(-1, "Speaker", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)))

    @Suppress("DEPRECATION")
    fun selectSpeaker(context: Context, option: AudioDeviceOption) {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val target = manager.availableCommunicationDevices.firstOrNull { it.id == option.id }
                if (target != null) {
                    manager.setCommunicationDevice(target)
                }
            } else {
                manager.isSpeakerphoneOn = option.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                if (option.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                    manager.startBluetoothSco()
                    manager.isBluetoothScoOn = true
                } else {
                    manager.isBluetoothScoOn = false
                    manager.stopBluetoothSco()
                }
            }
        }
    }

    private fun formatDeviceLabel(device: AudioDeviceInfo, isInput: Boolean): String =
        when (device.type) {
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in microphone"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET -> {
                val name = device.productName?.toString()?.trim().orEmpty()
                if (name.isNotEmpty() && !name.equals(Build.MODEL, ignoreCase = true)) {
                    "Bluetooth · $name"
                } else {
                    "Bluetooth audio"
                }
            }
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB audio"
            else -> if (isInput) "Microphone" else "Audio output"
        }
}

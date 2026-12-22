package com.example.util

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.data.model.DeviceCapabilities
import com.example.data.model.ResolutionOption
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object DeviceCapabilitiesUtil {

    fun getScreenMetrics(context: Context): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val densityDpi = context.resources.configuration.densityDpi
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            Triple(bounds.width(), bounds.height(), densityDpi)
        } else {
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            Triple(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
        }
    }

    fun computeRecordingSize(
        context: Context,
        option: ResolutionOption,
        isLandscape: Boolean
    ): Pair<Int, Int> {
        val (rawW, rawH, _) = getScreenMetrics(context)
        val screenShort = min(rawW, rawH).coerceAtLeast(480)
        val screenLong = max(rawW, rawH).coerceAtLeast(screenShort)
        val targetShort = if (option == ResolutionOption.NATIVE) {
            screenShort
        } else {
            min(option.shortEdge, screenShort)
        }
        val scale = targetShort.toFloat() / screenShort.toFloat()
        val targetLong = (screenLong * scale).roundToInt()

        val evenShort = FormatUtils.makeEven(targetShort.coerceAtLeast(240))
        val evenLong = FormatUtils.makeEven(targetLong.coerceAtLeast(240))
        return if (isLandscape) Pair(evenLong, evenShort) else Pair(evenShort, evenLong)
    }

    fun getFreeStorageBytes(): Long {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes
        } catch (_: Exception) {
            0L
        }
    }

    fun getTotalStorageBytes(): Long {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.totalBytes
        } catch (_: Exception) {
            0L
        }
    }

    fun queryCapabilities(context: Context): DeviceCapabilities {
        val (w, h, _) = getScreenMetrics(context)
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val refreshRate = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.refreshRate ?: 60f
            } else {
                @Suppress("DEPRECATION")
                wm.defaultDisplay.refreshRate
            }
        } catch (_: Exception) {
            60f
        }

        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val h264Encoders = mutableListOf<String>()
        val hevcEncoders = mutableListOf<String>()
        var h264Max = "1920 × 1080"
        var hevcMax = "unavailable"
        var maxH264Pixels = 0
        var maxHevcPixels = 0

        for (info in codecList.codecInfos) {
            if (!info.isEncoder) continue
            for (type in info.supportedTypes) {
                if (type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)) {
                    h264Encoders.add(info.name)
                    try {
                        val vc = info.getCapabilitiesForType(type).videoCapabilities
                        if (vc != null) {
                            val mw = vc.supportedWidths.upper
                            val mh = vc.supportedHeights.upper
                            if (mw * mh > maxH264Pixels) {
                                maxH264Pixels = mw * mh
                                h264Max = "$mw × $mh"
                            }
                        }
                    } catch (_: Exception) {}
                } else if (type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true)) {
                    hevcEncoders.add(info.name)
                    try {
                        val vc = info.getCapabilitiesForType(type).videoCapabilities
                        if (vc != null) {
                            val mw = vc.supportedWidths.upper
                            val mh = vc.supportedHeights.upper
                            if (mw * mh > maxHevcPixels) {
                                maxHevcPixels = mw * mh
                                hevcMax = "$mw × $mh"
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        }

        return DeviceCapabilities(
            nativeWidth = min(w, h),
            nativeHeight = max(w, h),
            maxRefreshRate = refreshRate,
            supportsH264 = h264Encoders.isNotEmpty(),
            supportsHevc = hevcEncoders.isNotEmpty(),
            supports60Fps = refreshRate >= 55f,
            h264MaxResolution = h264Max,
            hevcMaxResolution = hevcMax,
            h264Encoders = h264Encoders.distinct(),
            hevcEncoders = hevcEncoders.distinct(),
            supportsAudioPlaybackCapture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            freeStorageBytes = getFreeStorageBytes(),
            totalStorageBytes = getTotalStorageBytes()
        )
    }
}

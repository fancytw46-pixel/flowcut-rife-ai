package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BitratePreset
import com.example.model.InterpolationEngine
import com.example.model.MotionPrecision
import com.example.model.OutputResolution
import com.example.model.RenderSettings
import com.example.model.SpeedPreset
import com.example.model.TargetFps
import com.example.model.VideoCodecOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.enginePrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "flowcut_settings")

class EnginePreferences(private val context: Context) {

    private object Keys {
        val TARGET_FPS = stringPreferencesKey("target_fps")
        val SPEED_PRESET = stringPreferencesKey("speed_preset")
        val ENGINE = stringPreferencesKey("engine")
        val RESOLUTION = stringPreferencesKey("resolution")
        val CODEC = stringPreferencesKey("codec")
        val PRECISION = stringPreferencesKey("motion_precision")
        val BITRATE = stringPreferencesKey("bitrate_preset")
        val SCENE_CUT = booleanPreferencesKey("scene_cut_detection")
        val SCENE_CUT_THRESHOLD = floatPreferencesKey("scene_cut_threshold")
        val KEEP_AUDIO = booleanPreferencesKey("keep_audio")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_gallery")
    }

    val settingsFlow: Flow<RenderSettings> = context.enginePrefsDataStore.data.map { prefs ->
        RenderSettings(
            targetFps = prefs[Keys.TARGET_FPS]?.let { runCatching { TargetFps.valueOf(it) }.getOrNull() } ?: TargetFps.FPS_60,
            speedPreset = prefs[Keys.SPEED_PRESET]?.let { runCatching { SpeedPreset.valueOf(it) }.getOrNull() } ?: SpeedPreset.REAL_TIME,
            engine = prefs[Keys.ENGINE]?.let { runCatching { InterpolationEngine.valueOf(it) }.getOrNull() } ?: InterpolationEngine.OPTICAL_FLOW,
            resolution = prefs[Keys.RESOLUTION]?.let { runCatching { OutputResolution.valueOf(it) }.getOrNull() } ?: OutputResolution.P720,
            codec = prefs[Keys.CODEC]?.let { runCatching { VideoCodecOption.valueOf(it) }.getOrNull() } ?: VideoCodecOption.H264_AVC,
            motionPrecision = prefs[Keys.PRECISION]?.let { runCatching { MotionPrecision.valueOf(it) }.getOrNull() } ?: MotionPrecision.BALANCED,
            bitratePreset = prefs[Keys.BITRATE]?.let { runCatching { BitratePreset.valueOf(it) }.getOrNull() } ?: BitratePreset.HIGH,
            sceneCutDetection = prefs[Keys.SCENE_CUT] ?: true,
            sceneCutThreshold = prefs[Keys.SCENE_CUT_THRESHOLD] ?: 0.28f,
            keepAudio = prefs[Keys.KEEP_AUDIO] ?: true,
            autoSaveToGallery = prefs[Keys.AUTO_SAVE] ?: false
        )
    }

    suspend fun save(settings: RenderSettings) {
        context.enginePrefsDataStore.edit { prefs ->
            prefs[Keys.TARGET_FPS] = settings.targetFps.name
            prefs[Keys.SPEED_PRESET] = settings.speedPreset.name
            prefs[Keys.ENGINE] = settings.engine.name
            prefs[Keys.RESOLUTION] = settings.resolution.name
            prefs[Keys.CODEC] = settings.codec.name
            prefs[Keys.PRECISION] = settings.motionPrecision.name
            prefs[Keys.BITRATE] = settings.bitratePreset.name
            prefs[Keys.SCENE_CUT] = settings.sceneCutDetection
            prefs[Keys.SCENE_CUT_THRESHOLD] = settings.sceneCutThreshold
            prefs[Keys.KEEP_AUDIO] = settings.keepAudio
            prefs[Keys.AUTO_SAVE] = settings.autoSaveToGallery
        }
    }
}

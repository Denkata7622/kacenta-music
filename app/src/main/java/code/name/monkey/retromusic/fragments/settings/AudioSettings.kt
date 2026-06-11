/*
 * Copyright (c) 2020 Hemanth Savarla.
 *
 * Licensed under the GNU General Public License v3
 *
 * This is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 */
package code.name.monkey.retromusic.fragments.settings

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.media.audiofx.AudioEffect
import android.os.Bundle
import androidx.core.app.ActivityCompat
import androidx.preference.Preference
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import code.name.monkey.appthemehelper.util.VersionUtils
import code.name.monkey.retromusic.*
import code.name.monkey.retromusic.activities.base.AbsBaseActivity.Companion.BLUETOOTH_PERMISSION_REQUEST
import code.name.monkey.retromusic.audio.UsbAudioRouting
import code.name.monkey.retromusic.replaygain.ReplayGainScheduler
import code.name.monkey.retromusic.repository.Repository
import code.name.monkey.retromusic.util.NavigationUtil
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

/**
 * @author Hemanth S (h4h13).
 */

class AudioSettings : AbsSettingsFragment() {
    private val repository: Repository by inject()
    private val replayGainScheduler: ReplayGainScheduler by inject()

    override fun invalidateSettings() {
        val eqPreference: Preference? = findPreference(EQUALIZER)
        if (!hasEqualizer()) {
            eqPreference?.isEnabled = false
            eqPreference?.summary = resources.getString(R.string.no_equalizer)
        } else {
            eqPreference?.isEnabled = true
        }
        eqPreference?.setOnPreferenceClickListener {
            NavigationUtil.openEqualizer(requireActivity())
            true
        }
        val bluetoothPreference: Preference? = findPreference(BLUETOOTH_PLAYBACK)
        if (VersionUtils.hasS()) {
            bluetoothPreference?.setOnPreferenceChangeListener { _, newValue ->
                if (newValue as Boolean) {
                    if (ActivityCompat.checkSelfPermission(
                            requireContext(),
                            BLUETOOTH_CONNECT
                        ) != PERMISSION_GRANTED
                    ) {
                        ActivityCompat.requestPermissions(
                            requireActivity(), arrayOf(
                                BLUETOOTH_CONNECT
                            ), BLUETOOTH_PERMISSION_REQUEST
                        )
                    }
                }
                return@setOnPreferenceChangeListener true
            }
        }

        val bitPerfectPreference: Preference? = findPreference(BIT_PERFECT_USB)
        bitPerfectPreference?.setOnPreferenceChangeListener { _, value ->
            if (value as Boolean) {
                val usbRoutingDisabled = UsbAudioRouting.isAutomaticRoutingDisabled(requireContext())
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.pref_title_bit_perfect_usb)
                    .setMessage(
                        if (usbRoutingDisabled) {
                            "${getString(R.string.bit_perfect_information)}\n\n" +
                                getString(R.string.usb_audio_routing_disabled_message)
                        } else {
                            getString(R.string.bit_perfect_information)
                        }
                    )
                    .setPositiveButton(android.R.string.ok, null)
                    .apply {
                        if (usbRoutingDisabled) {
                            setNeutralButton(R.string.open_developer_options) { _, _ ->
                                startActivity(UsbAudioRouting.developerOptionsIntent())
                            }
                        }
                    }
                    .show()
            }
            setProcessingPreferencesEnabled(!value)
            true
        }
        setProcessingPreferencesEnabled(bitPerfectPreference?.sharedPreferences?.getBoolean(BIT_PERFECT_USB, false) != true)

        findPreference<Preference>(ANALYZE_LIBRARY_REPLAY_GAIN)?.setOnPreferenceClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val songs = withContext(Dispatchers.IO) { repository.allSongs() }
                replayGainScheduler.enqueueLibrary(songs)
            }
            true
        }
        findPreference<Preference>(CANCEL_REPLAY_GAIN_ANALYSIS)?.setOnPreferenceClickListener {
            replayGainScheduler.cancelAll()
            true
        }
    }

    private fun setProcessingPreferencesEnabled(enabled: Boolean) {
        listOf(
            REPLAY_GAIN,
            AUTO_ANALYZE_REPLAY_GAIN,
            ANALYZE_LIBRARY_REPLAY_GAIN,
            CANCEL_REPLAY_GAIN_ANALYSIS,
            CROSS_FADE_DURATION,
            AUDIO_FADE_DURATION,
            EQUALIZER,
        ).forEach { key -> findPreference<Preference>(key)?.isEnabled = enabled }
    }

    private fun hasEqualizer(): Boolean {
        val effects = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)

        val pm = requireActivity().packageManager
        val ri = pm.resolveActivity(effects, 0)
        return ri != null
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.pref_audio)
        WorkManager.getInstance(requireContext())
            .getWorkInfosByTagLiveData(ReplayGainScheduler.TAG_ANALYSIS)
            .observe(this) { infos ->
                val running = infos.count { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
                findPreference<Preference>(ANALYZE_LIBRARY_REPLAY_GAIN)?.summary =
                    if (running > 0) getString(R.string.replay_gain_analysis_progress, running)
                    else getString(R.string.pref_summary_analyze_library_replay_gain)
            }
    }
}

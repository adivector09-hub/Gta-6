package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural audio synthesizer for Vice Horizon.
 * Streams real-time engine RPM harmonics, tire screech, Doppler police siren,
 * optional synthwave cruise pulse, and instant one-shot arcade SFX.
 */
class ViceAudio {
    private val sampleRate = 22050
    private val bufferFrames = 1024
    private var audioTrack: AudioTrack? = null
    private var audioThread: Thread? = null
    @Volatile private var running = false

    @Volatile var muted: Boolean = false
    @Volatile var musicOn: Boolean = true
    @Volatile var inGame: Boolean = false
    @Volatile var inCar: Boolean = false
    @Volatile var speedNorm: Float = 0f
    @Volatile var drifting: Boolean = false
    @Volatile var nitroActive: Boolean = false
    @Volatile var sirenLevel: Float = 0f

    // One-shot SFX triggers
    @Volatile private var pendingCashChime = false
    @Volatile private var pendingCrash = 0f
    @Volatile private var pendingLaser = false
    @Volatile private var pendingJump = false
    @Volatile private var pendingDoor = false
    @Volatile private var pendingMissionPass = false
    @Volatile private var pendingBusted = false

    fun playCashChime() { pendingCashChime = true }
    fun playCrash(intensity: Float) { if (intensity > pendingCrash) pendingCrash = intensity.coerceIn(0f, 1f) }
    fun playBlaster() { pendingLaser = true }
    fun playJump() { pendingJump = true }
    fun playDoor() { pendingDoor = true }
    fun playMissionPass() { pendingMissionPass = true }
    fun playBusted() { pendingBusted = true }

    fun start() {
        if (running) return
        running = true
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferFrames * 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            track.play()

            audioThread = Thread {
                synthesizeLoop(track)
            }.apply {
                isDaemon = true
                priority = Thread.MAX_PRIORITY - 2
                name = "ViceAudioSynth"
                start()
            }
        } catch (_: Exception) {
            running = false
        }
    }

    fun stop() {
        running = false
        try {
            audioThread?.join(250)
        } catch (_: Exception) {}
        audioThread = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
    }

    private fun synthesizeLoop(track: AudioTrack) {
        val pcm = ShortArray(bufferFrames)
        val rng = Random(42)

        var enginePhase = 0.0
        var enginePhase2 = 0.0
        var sirenPhase = 0.0
        var sirenMod = 0.0
        var musicClock = 0.0
        var bassPhase = 0.0
        var padPhase = 0.0
        var lpNoise = 0f
        var smoothSpeed = 0f

        // Active SFX envelope state
        var chimeEnv = 0f
        var chimeTime = 0f
        var crashEnv = 0f
        var laserEnv = 0f
        var laserFreq = 900.0
        var jumpEnv = 0f
        var jumpFreq = 180.0
        var doorEnv = 0f
        var fanfareTime = -1f
        var bustTime = -1f

        val bassNotes = doubleArrayOf(65.41, 65.41, 77.78, 87.31, 58.27, 58.27, 73.42, 87.31)
        val padNotes = doubleArrayOf(261.63, 311.13, 392.0, 293.66)

        while (running) {
            // Pull one-shot triggers
            if (pendingCashChime) { pendingCashChime = false; chimeEnv = 1f; chimeTime = 0f }
            if (pendingCrash > 0f) { crashEnv = pendingCrash; pendingCrash = 0f }
            if (pendingLaser) { pendingLaser = false; laserEnv = 1f; laserFreq = 1050.0 }
            if (pendingJump) { pendingJump = false; jumpEnv = 1f; jumpFreq = 160.0 }
            if (pendingDoor) { pendingDoor = false; doorEnv = 1f }
            if (pendingMissionPass) { pendingMissionPass = false; fanfareTime = 0f }
            if (pendingBusted) { pendingBusted = false; bustTime = 0f }

            val dt = 1.0 / sampleRate
            val isMuted = muted || !inGame

            for (i in 0 until bufferFrames) {
                var sample = 0f

                if (!isMuted) {
                    smoothSpeed += (speedNorm - smoothSpeed) * 0.0025f

                    // 1. Dynamic Sports Car Engine Harmonics
                    if (inCar) {
                        val boost = if (nitroActive) 34.0 else 0.0
                        val baseFreq = 52.0 + smoothSpeed * 118.0 + boost
                        enginePhase += baseFreq * dt * 2.0 * PI
                        enginePhase2 += baseFreq * 1.98 * dt * 2.0 * PI
                        val eng = (sin(enginePhase) * 0.55 + sin(enginePhase2) * 0.30 + sin(enginePhase * 3.0) * 0.15).toFloat()
                        val engVol = 0.08f + smoothSpeed * 0.09f + if (nitroActive) 0.07f else 0f
                        sample += eng * engVol

                        if (nitroActive) {
                            val white = rng.nextFloat() * 2f - 1f
                            lpNoise += (white - lpNoise) * 0.25f
                            sample += lpNoise * 0.12f
                        }

                        // Tire screech
                        if (drifting && smoothSpeed > 0.22f) {
                            val screech = sin(enginePhase * 11.7) * 0.5 + (rng.nextFloat() * 2f - 1f) * 0.35
                            sample += screech.toFloat() * 0.09f
                        }
                    }

                    // 2. Distant-to-close Doppler Police Siren
                    if (sirenLevel > 0.02f) {
                        sirenMod += dt * 1.35
                        val wail = 640.0 + sin(sirenMod * 2.0 * PI) * 210.0
                        sirenPhase += wail * dt * 2.0 * PI
                        val sWave = sin(sirenPhase).toFloat()
                        sample += sWave * (sirenLevel * 0.085f)
                    }

                    // 3. Subtle Synthwave Vice Cruise Bassline
                    if (musicOn) {
                        musicClock += dt
                        val stepDur = 0.24 // ~125 BPM 8th notes
                        val stepIdx = ((musicClock / stepDur).toInt()) % bassNotes.size
                        val stepFrac = (musicClock % stepDur) / stepDur
                        val bassFreq = bassNotes[stepIdx]
                        bassPhase += bassFreq * dt * 2.0 * PI
                        val bassEnv = (1.0 - stepFrac * 0.72).toFloat()
                        val bass = (if (sin(bassPhase) >= 0) 0.5 else -0.5).toFloat() * bassEnv
                        sample += bass * 0.036f

                        val barIdx = ((musicClock / (stepDur * 8)).toInt()) % padNotes.size
                        padPhase += padNotes[barIdx] * dt * 2.0 * PI
                        sample += sin(padPhase).toFloat() * 0.018f
                    }

                    // 4. One-shot SFX
                    if (chimeEnv > 0.01f) {
                        chimeTime += dt.toFloat()
                        val f = if (chimeTime < 0.09f) 987.77 else 1318.51
                        sample += sin(chimeTime * f * 2.0 * PI).toFloat() * chimeEnv * 0.22f
                        chimeEnv *= 0.9994f
                    }

                    if (crashEnv > 0.01f) {
                        val white = rng.nextFloat() * 2f - 1f
                        lpNoise += (white - lpNoise) * 0.14f
                        sample += lpNoise * crashEnv * 0.42f
                        crashEnv *= 0.9987f
                    }

                    if (laserEnv > 0.01f) {
                        laserFreq *= 0.9992
                        sample += sin(laserEnv * laserFreq * 0.35).toFloat() * laserEnv * 0.22f
                        laserEnv *= 0.9985f
                    }

                    if (jumpEnv > 0.01f) {
                        jumpFreq += dt * 420.0
                        sample += sin(jumpEnv * jumpFreq * 0.15).toFloat() * jumpEnv * 0.16f
                        jumpEnv *= 0.9993f
                    }

                    if (doorEnv > 0.01f) {
                        val thump = sin(doorEnv * 190.0).toFloat()
                        sample += thump * doorEnv * 0.18f
                        doorEnv *= 0.9975f
                    }

                    if (fanfareTime >= 0f) {
                        fanfareTime += dt.toFloat()
                        val noteFreq = when {
                            fanfareTime < 0.14f -> 523.25
                            fanfareTime < 0.28f -> 659.25
                            fanfareTime < 0.42f -> 783.99
                            fanfareTime < 0.85f -> 1046.50
                            else -> { fanfareTime = -1f; 0.0 }
                        }
                        if (noteFreq > 0.0) {
                            sample += sin(fanfareTime * noteFreq * 2.0 * PI).toFloat() * 0.18f
                        }
                    }

                    if (bustTime >= 0f) {
                        bustTime += dt.toFloat()
                        val noteFreq = (220.0 - bustTime * 110.0).coerceAtLeast(65.0)
                        if (bustTime < 0.9f) {
                            sample += sin(bustTime * noteFreq * 2.0 * PI).toFloat() * (1f - bustTime) * 0.24f
                        } else {
                            bustTime = -1f
                        }
                    }
                }

                val clamped = sample.coerceIn(-0.92f, 0.92f)
                pcm[i] = (clamped * 32767).toInt().toShort()
            }

            try {
                track.write(pcm, 0, bufferFrames)
            } catch (_: Exception) {
                break
            }
        }
    }
}

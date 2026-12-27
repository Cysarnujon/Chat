package com.cysarnujon.chat.voice

import android.content.Context
import com.cysarnujon.chat.control.PhoneControl

/**
 * Guarda global de sessão de voz (v2.6 — correção das vozes
 * duplicadas/triplicadas relatadas em 2026-12-23).
 *
 * Causa do bug: o estado da chamada vivia só na composição
 * (remember). Quando a Activity recriava — por exemplo ao trocar a
 * navegação do Android de botão para gesto — a composição nova
 * nascia com callActive=false e liveCall=null, e a sessão antiga
 * (WebSocket, microfone, player) ficava órfã, falando sozinha.
 * Fechar e reabrir criava outra sessão por cima: duas, três vozes,
 * e o botão de desligar não alcançava as antigas.
 *
 * Regra nova: no processo inteiro só existe UMA sessão de cada tipo.
 * Registrar uma nova encerra a anterior antes; encerrar encerra
 * todas, mesmo as que a tela atual não conhece mais.
 */
object VoiceSessions {

    @Volatile
    private var liveCall: GeminiLiveCall? = null

    @Volatile
    private var pcmPlayer: PcmPlayer? = null

    @Volatile
    private var speaker: VoiceSpeaker? = null

    @Volatile
    private var recognizer: VoiceRecognizer? = null

    @Volatile
    private var recorder: WavRecorder? = null

    /** Registra a chamada ao vivo atual, matando qualquer anterior. */
    @Synchronized
    fun registerLive(call: GeminiLiveCall) {
        val old = liveCall
        liveCall = call
        if (old != null && old !== call) old.stop()
    }

    @Synchronized
    fun unregisterLive(call: GeminiLiveCall) {
        if (liveCall === call) liveCall = null
    }

    fun isCurrentLive(call: GeminiLiveCall): Boolean = liveCall === call

    /** Uma reprodução PCM por vez (chamada ao vivo ou ouvir mensagem). */
    @Synchronized
    fun registerPcm(player: PcmPlayer) {
        val old = pcmPlayer
        pcmPlayer = player
        if (old != null && old !== player) old.stop()
    }

    @Synchronized
    fun unregisterPcm(player: PcmPlayer) {
        if (pcmPlayer === player) pcmPlayer = null
    }

    /** Um TTS do aparelho por vez. */
    @Synchronized
    fun registerSpeaker(s: VoiceSpeaker) {
        val old = speaker
        speaker = s
        if (old != null && old !== s) old.stop()
    }

    @Synchronized
    fun unregisterSpeaker(s: VoiceSpeaker) {
        if (speaker === s) speaker = null
    }

    /** Um reconhecedor de voz por vez. */
    @Synchronized
    fun registerRecognizer(r: VoiceRecognizer) {
        val old = recognizer
        recognizer = r
        if (old != null && old !== r) old.stop()
    }

    @Synchronized
    fun unregisterRecognizer(r: VoiceRecognizer) {
        if (recognizer === r) recognizer = null
    }

    /** Uma gravação de mensagem de voz por vez. */
    @Synchronized
    fun registerRecorder(r: WavRecorder) {
        val old = recorder
        recorder = r
        if (old != null && old !== r) old.cancel()
    }

    @Synchronized
    fun unregisterRecorder(r: WavRecorder) {
        if (recorder === r) recorder = null
    }

    /**
     * Encerra TUDO que pode falar/ouvir: chamada ao vivo (WebSocket,
     * microfone, player), reprodução PCM, TTS, reconhecedor,
     * gravação, controle do celular e o serviço/notificação da
     * chamada. Chamado ao desligar, ao fechar o app, ao remover dos
     * recentes e quando a tela é recriada — nenhum órfão sobra.
     */
    fun stopAll(context: Context? = null) {
        val live: GeminiLiveCall?
        val pcm: PcmPlayer?
        val spk: VoiceSpeaker?
        val rec: VoiceRecognizer?
        val wav: WavRecorder?
        synchronized(this) {
            live = liveCall; liveCall = null
            pcm = pcmPlayer; pcmPlayer = null
            spk = speaker; speaker = null
            rec = recognizer; recognizer = null
            wav = recorder; recorder = null
        }
        // Fora do lock: stop() de cada um tenta se desregistrar.
        try { live?.stop() } catch (_: Exception) {}
        try { pcm?.stop() } catch (_: Exception) {}
        try { spk?.stop() } catch (_: Exception) {}
        try { rec?.stop() } catch (_: Exception) {}
        try { wav?.cancel() } catch (_: Exception) {}
        // v3.23.39: o fim da chamada encerra o controle do celular
        // sem deixar a trava de "para" armada — ela é do chat, e o
        // próximo pedido digitado tem que executar normalmente.
        try { PhoneControl.stop(armLock = false) } catch (_: Exception) {}
        if (context != null) {
            try { CallBubbleService.hide(context) } catch (_: Exception) {}
            try { CallForegroundService.stop(context) } catch (_: Exception) {}
        }
    }
}

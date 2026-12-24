package com.cysarnujon.chat.voice

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import com.cysarnujon.chat.MainActivity

/**
 * Assistente padrão do celular (v2.8, "Ei, Chat"): se o usuário
 * escolher o Chat como assistente do Android, segurar o botão ou
 * deslizar o canto da tela abre a chamada de voz dela — mesmo
 * fora do aplicativo. Passo a passo em Configurações →
 * Controlar o celular. Com a tela apagada chamando por voz, só o
 * Google consegue (limite do sistema, já explicado ao usuário).
 */
class ChatVoiceInteractionService : VoiceInteractionService()

class ChatVoiceInteractionSessionService :
    VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        ChatVoiceInteractionSession(this)
}

class ChatVoiceInteractionSession(
    service: VoiceInteractionSessionService
) : VoiceInteractionSession(service) {

    override fun onShow(
        args: Bundle?,
        showFlags: Int
    ) {
        super.onShow(args, showFlags)
        try {
            context.startActivity(
                Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_START_CALL
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
        } catch (_: Exception) {
        }
        finish()
    }
}

/**
 * Serviço de reconhecimento exigido pelo Android para um
 * assistente poder ser escolhido. A chamada usa o reconhecedor
 * do sistema/Gemini; este aqui só responde que não é o caminho,
 * sem travar nada.
 */
class ChatRecognitionService : RecognitionService() {
    override fun onStartListening(
        recognizerIntent: Intent?,
        listener: Callback?
    ) {
        try {
            listener?.error(
                android.speech.SpeechRecognizer.ERROR_CLIENT
            )
        } catch (_: Exception) {
        }
    }

    override fun onCancel(listener: Callback?) {}
    override fun onStopListening(listener: Callback?) {}
}

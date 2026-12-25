package com.cysarnujon.chat.control

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Serviço de acessibilidade do controle do celular por voz (v2.5).
 *
 * Só faz alguma coisa quando o usuário liga o serviço nas
 * Configurações de acessibilidade do Android E pede falando, na
 * chamada, para a IA controlar o celular. Fora isso fica parado:
 * nenhum evento é guardado nem enviado para lugar nenhum.
 *
 * A leitura da tela e os toques ficam em [PhoneControl], que usa a
 * instância viva deste serviço.
 */
class PhoneControlService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Nada é registrado: a tela só é lida na hora de uma ação
        // pedida pelo usuário na chamada (ver PhoneControl).
        // Exceção (v3.3): com balõezinhos numerados visíveis, a
        // mudança de tela ressincroniza/esconde os marcadores
        // para nunca apontarem para o item errado.
        if (instance == null) instance = this
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        // Ele tocou na tela: uso compartilhado (v3.14), NÃO
        // pausa — PhoneControl só registra para ela se
        // adaptar (no modo ensinar, avança o passo).
        // Reconhece o toque dela mesma pelo alvo registrado
        // (v3.5) e ignora toque no Chat.
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED ||
            event.eventType ==
                AccessibilityEvent.TYPE_TOUCH_INTERACTION_START
        ) {
            val bounds = android.graphics.Rect()
            val label = try {
                val source = event.source
                source?.getBoundsInScreen(bounds)
                val text = source?.text?.toString()
                    ?: source?.contentDescription?.toString()
                    ?: event.text.joinToString(" ")
                source?.recycle()
                text
            } catch (_: Exception) {
                ""
            }
            PhoneControl.noteUserTouch(
                pkg,
                if (bounds.isEmpty) null else bounds,
                label
            )
        }
        if (ScreenMarkers.isVisible) {
            PhoneControl.noteScreenEvent(pkg)
        }
    }

    override fun onInterrupt() {
        // Sem retorno falado próprio: quem fala é a IA da chamada.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        ScreenMarkers.hide()
        ScreenVision.hideIndicator()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        /** Instância viva, quando o usuário ligou o serviço. */
        @Volatile
        var instance: PhoneControlService? = null
            private set

        /** O usuário ligou o serviço nas configurações do Android? */
        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ).orEmpty()
                val mine = ComponentName(
                    context, PhoneControlService::class.java
                ).flattenToString()
                enabled.split(':').any { it.equals(mine, ignoreCase = true) }
            } catch (_: Exception) {
                false
            }
        }

        /** Abre a tela de acessibilidade do Android para ligar/desligar. */
        fun openSettings(context: Context): Boolean = try {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Exception) {
            false
        }
    }
}

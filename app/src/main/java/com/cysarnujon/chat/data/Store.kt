package com.cysarnujon.chat.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "chat_prefs")

/**
 * Preferências do app (DataStore) e chaves de API (EncryptedSharedPreferences).
 * As chaves ficam criptografadas só neste aparelho — nunca no código.
 */
class Store(private val context: Context) {

    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "chat_secure_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // ---- Chaves de API (criptografadas) ----
    fun getKey(providerId: String): String? =
        securePrefs.getString("key_$providerId", null)?.takeIf { it.isNotBlank() }

    fun setKey(providerId: String, key: String) {
        securePrefs.edit().putString("key_$providerId", key.trim()).apply()
    }

    fun removeKey(providerId: String) {
        securePrefs.edit().remove("key_$providerId").apply()
    }

    fun getExtra(providerId: String): String? =
        securePrefs.getString("extra_$providerId", null)?.takeIf { it.isNotBlank() }

    fun setExtra(providerId: String, value: String) {
        if (value.isBlank()) securePrefs.edit().remove("extra_$providerId").apply()
        else securePrefs.edit().putString("extra_$providerId", value.trim()).apply()
    }

    // ---- Preferências gerais (DataStore) ----
    private object Keys {
        val PROVIDER = stringPreferencesKey("provider_id")
        val AGENT = stringPreferencesKey("agent_id")
        val FONT = stringPreferencesKey("font_id")
        val THEME = stringPreferencesKey("theme")
        val CONVERSATIONS = stringPreferencesKey("conversations_json")
        val WEB_SEARCH = booleanPreferencesKey("web_search")
        val LIVE_MODEL = stringPreferencesKey("live_model")
        val SAVE_FOLDER_ENABLED = booleanPreferencesKey("save_folder_enabled")
        val SAVE_FOLDER_URI = stringPreferencesKey("save_folder_uri")
        val SAVE_FOLDER_NAME = stringPreferencesKey("save_folder_name")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val MEMORY_TEXT = stringPreferencesKey("memory_text")
        val PROMPTS = stringPreferencesKey("prompts_json")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val AUTO_FALLBACK = booleanPreferencesKey("auto_fallback")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val NOTIFY_DONE = booleanPreferencesKey("notify_done")
        val USAGE = stringPreferencesKey("usage_json")
        fun model(providerId: String) = stringPreferencesKey("model_$providerId")
        fun customModel(providerId: String) = stringPreferencesKey("custom_model_$providerId")
    }

    data class Prefs(
        val providerId: String = "gemini",
        val agentId: String = "", // vazio = nenhum agente selecionado
        val fontId: String = "bricolage",
        val theme: String = "preto",
        val models: Map<String, String> = emptyMap(),
        val customModels: Map<String, String> = emptyMap(),
        val conversationsJson: String? = null,
        val webSearch: Boolean = false,
        val liveModel: String = "gemini-live-1",
        val saveFolderEnabled: Boolean = false,
        val saveFolderUri: String = "",
        val saveFolderName: String = "",
        val fontScale: Float = 1f,
        val memoryText: String = "",
        val promptsJson: String = "",
        val temperature: Float = 0.7f,
        val autoFallback: Boolean = true,
        val biometricLock: Boolean = false,
        val notifyDone: Boolean = true,
        val usageJson: String = ""
    )

    val prefs: Flow<Prefs> = context.dataStore.data.map { p ->
        Prefs(
            providerId = p[Keys.PROVIDER] ?: "gemini",
            agentId = p[Keys.AGENT] ?: "",
            fontId = p[Keys.FONT] ?: "bricolage",
            theme = p[Keys.THEME] ?: "preto",
            // Só modelos já escolhidos pelo usuário; sem escolha salva, fica sem seleção.
            models = PROVIDERS.mapNotNull { prov ->
                p[Keys.model(prov.id)]?.takeIf { it.isNotBlank() }?.let { prov.id to it }
            }.toMap(),
            customModels = PROVIDERS.associate { it.id to (p[Keys.customModel(it.id)] ?: "") },
            conversationsJson = p[Keys.CONVERSATIONS],
            webSearch = p[Keys.WEB_SEARCH] ?: false,
            liveModel = p[Keys.LIVE_MODEL] ?: "gemini-live-1",
            saveFolderEnabled = p[Keys.SAVE_FOLDER_ENABLED] ?: false,
            saveFolderUri = p[Keys.SAVE_FOLDER_URI] ?: "",
            saveFolderName = p[Keys.SAVE_FOLDER_NAME] ?: "",
            fontScale = p[Keys.FONT_SCALE] ?: 1f,
            memoryText = p[Keys.MEMORY_TEXT] ?: "",
            promptsJson = p[Keys.PROMPTS] ?: "",
            temperature = p[Keys.TEMPERATURE] ?: 0.7f,
            autoFallback = p[Keys.AUTO_FALLBACK] ?: true,
            biometricLock = p[Keys.BIOMETRIC_LOCK] ?: false,
            notifyDone = p[Keys.NOTIFY_DONE] ?: true,
            usageJson = p[Keys.USAGE] ?: ""
        )
    }

    suspend fun setProvider(id: String) = context.dataStore.edit { it[Keys.PROVIDER] = id }
    suspend fun setAgent(id: String) = context.dataStore.edit { it[Keys.AGENT] = id }
    suspend fun setFont(id: String) = context.dataStore.edit { it[Keys.FONT] = id }
    suspend fun setTheme(theme: String) = context.dataStore.edit { it[Keys.THEME] = theme }
    suspend fun setModel(providerId: String, model: String) =
        context.dataStore.edit { it[Keys.model(providerId)] = model }
    suspend fun setCustomModel(providerId: String, model: String) =
        context.dataStore.edit { it[Keys.customModel(providerId)] = model }
    suspend fun setWebSearch(on: Boolean) = context.dataStore.edit { it[Keys.WEB_SEARCH] = on }
    suspend fun setLiveModel(model: String) = context.dataStore.edit { it[Keys.LIVE_MODEL] = model }
    suspend fun setSaveFolder(enabled: Boolean, uri: String, name: String) =
        context.dataStore.edit {
            it[Keys.SAVE_FOLDER_ENABLED] = enabled
            it[Keys.SAVE_FOLDER_URI] = uri
            it[Keys.SAVE_FOLDER_NAME] = name
        }
    suspend fun setConversations(json: String) =
        context.dataStore.edit { it[Keys.CONVERSATIONS] = json }
    suspend fun setFontScale(v: Float) = context.dataStore.edit { it[Keys.FONT_SCALE] = v }
    suspend fun setMemoryText(v: String) = context.dataStore.edit { it[Keys.MEMORY_TEXT] = v }
    suspend fun setPrompts(json: String) = context.dataStore.edit { it[Keys.PROMPTS] = json }
    suspend fun setTemperature(v: Float) = context.dataStore.edit { it[Keys.TEMPERATURE] = v }
    suspend fun setAutoFallback(on: Boolean) = context.dataStore.edit { it[Keys.AUTO_FALLBACK] = on }
    suspend fun setBiometricLock(on: Boolean) = context.dataStore.edit { it[Keys.BIOMETRIC_LOCK] = on }
    suspend fun setNotifyDone(on: Boolean) = context.dataStore.edit { it[Keys.NOTIFY_DONE] = on }
    suspend fun setUsage(json: String) = context.dataStore.edit { it[Keys.USAGE] = json }

    /** Todas as chaves/extras salvos (para o backup escolhido pelo usuário). */
    fun allKeys(): Map<String, String> = PROVIDERS.mapNotNull { p ->
        getKey(p.id)?.let { p.id to it }
    }.toMap()
    fun allExtras(): Map<String, String> = PROVIDERS.mapNotNull { p ->
        getExtra(p.id)?.let { p.id to it }
    }.toMap()
}

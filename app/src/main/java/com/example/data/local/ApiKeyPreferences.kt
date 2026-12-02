package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiProviderConfig
import com.example.model.AiProviderPreset
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.apiKeyDataStore by preferencesDataStore(name = "terminal_ide_api_settings")

class ApiKeyPreferences(private val context: Context) {

    private object Keys {
        val CUSTOM_GEMINI_API_KEY = stringPreferencesKey("custom_gemini_api_key")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val ACTIVE_AI_PROVIDER = stringPreferencesKey("active_ai_provider")
        val PROVIDER_PROFILES_JSON = stringPreferencesKey("provider_profiles_json")
    }

    val customApiKeyFlow: Flow<String> = context.apiKeyDataStore.data.map { prefs ->
        val profiles = parseProfiles(prefs)
        profiles[AiProviderPreset.GEMINI]?.apiKey.orEmpty()
    }

    val providerProfilesFlow: Flow<Map<AiProviderPreset, AiProviderConfig>> =
        context.apiKeyDataStore.data.map { prefs ->
            parseProfiles(prefs)
        }

    val activeProviderFlow: Flow<AiProviderPreset> =
        context.apiKeyDataStore.data.map { prefs ->
            AiProviderPreset.fromId(prefs[Keys.ACTIVE_AI_PROVIDER])
        }

    val activeConfigFlow: Flow<AiProviderConfig> =
        context.apiKeyDataStore.data.map { prefs ->
            val provider = AiProviderPreset.fromId(prefs[Keys.ACTIVE_AI_PROVIDER])
            val profiles = parseProfiles(prefs)
            profiles[provider] ?: AiProviderConfig(provider = provider)
        }

    val appLanguageFlow: Flow<AppLanguage> = context.apiKeyDataStore.data.map { prefs ->
        when (prefs[Keys.APP_LANGUAGE]) {
            AppLanguage.BANGLA.tag -> AppLanguage.BANGLA
            else -> AppLanguage.ENGLISH
        }
    }

    suspend fun getCustomApiKey(): String? {
        return customApiKeyFlow.first().takeIf { it.isNotBlank() }
    }

    suspend fun getActiveConfig(): AiProviderConfig {
        return activeConfigFlow.first()
    }

    suspend fun saveProviderConfig(
        config: AiProviderConfig,
        setAsActive: Boolean = true
    ) {
        context.apiKeyDataStore.edit { prefs ->
            val profiles = parseProfiles(prefs).toMutableMap()
            val cleaned = config.copy(
                apiKey = config.apiKey.trim(),
                modelName = config.modelName.trim().ifEmpty { config.provider.defaultModel },
                baseUrl = config.baseUrl.trim().ifEmpty { config.provider.defaultBaseUrl }
            )
            profiles[config.provider] = cleaned
            prefs[Keys.PROVIDER_PROFILES_JSON] = serializeProfiles(profiles)

            if (config.provider == AiProviderPreset.GEMINI) {
                if (cleaned.apiKey.isEmpty()) {
                    prefs.remove(Keys.CUSTOM_GEMINI_API_KEY)
                } else {
                    prefs[Keys.CUSTOM_GEMINI_API_KEY] = cleaned.apiKey
                }
            }
            if (setAsActive) {
                prefs[Keys.ACTIVE_AI_PROVIDER] = config.provider.id
            }
        }
    }

    suspend fun setActiveProvider(provider: AiProviderPreset) {
        context.apiKeyDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_AI_PROVIDER] = provider.id
        }
    }

    suspend fun clearProviderConfig(provider: AiProviderPreset) {
        context.apiKeyDataStore.edit { prefs ->
            val profiles = parseProfiles(prefs).toMutableMap()
            profiles[provider] = AiProviderConfig(provider = provider)
            prefs[Keys.PROVIDER_PROFILES_JSON] = serializeProfiles(profiles)
            if (provider == AiProviderPreset.GEMINI) {
                prefs.remove(Keys.CUSTOM_GEMINI_API_KEY)
            }
        }
    }

    suspend fun saveCustomApiKey(apiKey: String) {
        saveProviderConfig(
            config = AiProviderConfig(
                provider = AiProviderPreset.GEMINI,
                apiKey = apiKey.trim()
            ),
            setAsActive = true
        )
    }

    suspend fun clearCustomApiKey() {
        clearProviderConfig(AiProviderPreset.GEMINI)
    }

    suspend fun saveAppLanguage(language: AppLanguage) {
        context.apiKeyDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.tag
        }
    }

    private fun parseProfiles(prefs: Preferences): Map<AiProviderPreset, AiProviderConfig> {
        val map = linkedMapOf<AiProviderPreset, AiProviderConfig>()
        AiProviderPreset.entries.forEach { preset ->
            map[preset] = AiProviderConfig(provider = preset)
        }

        val legacyGeminiKey = prefs[Keys.CUSTOM_GEMINI_API_KEY].orEmpty().trim()
        if (legacyGeminiKey.isNotEmpty()) {
            map[AiProviderPreset.GEMINI] = AiProviderConfig(
                provider = AiProviderPreset.GEMINI,
                apiKey = legacyGeminiKey
            )
        }

        val rawJson = prefs[Keys.PROVIDER_PROFILES_JSON].orEmpty()
        if (rawJson.isNotBlank()) {
            runCatching {
                val root = JSONObject(rawJson)
                AiProviderPreset.entries.forEach { preset ->
                    val obj = root.optJSONObject(preset.id) ?: return@forEach
                    map[preset] = AiProviderConfig(
                        provider = preset,
                        apiKey = obj.optString("apiKey", "").trim(),
                        modelName = obj.optString("modelName", preset.defaultModel).trim().ifEmpty { preset.defaultModel },
                        baseUrl = obj.optString("baseUrl", preset.defaultBaseUrl).trim().ifEmpty { preset.defaultBaseUrl }
                    )
                }
            }
        }
        return map
    }

    private fun serializeProfiles(profiles: Map<AiProviderPreset, AiProviderConfig>): String {
        val root = JSONObject()
        profiles.forEach { (preset, cfg) ->
            val obj = JSONObject()
                .put("apiKey", cfg.apiKey)
                .put("modelName", cfg.modelName)
                .put("baseUrl", cfg.baseUrl)
            root.put(preset.id, obj)
        }
        return root.toString()
    }
}

package com.mselrod.awsconnect.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class AwsCredentials(
    val accessKeyId: String,
    val secretAccessKey: String,
    val region: String
)

class CredentialsManager(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "aws_credentials",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveCredentials(credentials: AwsCredentials) {
        sharedPreferences.edit()
            .putString(KEY_ACCESS_KEY_ID, credentials.accessKeyId)
            .putString(KEY_SECRET_ACCESS_KEY, credentials.secretAccessKey)
            .putString(KEY_REGION, credentials.region)
            .apply()
    }

    fun getCredentials(): AwsCredentials? {
        val accessKeyId = sharedPreferences.getString(KEY_ACCESS_KEY_ID, null)
        val secretAccessKey = sharedPreferences.getString(KEY_SECRET_ACCESS_KEY, null)
        val region = sharedPreferences.getString(KEY_REGION, null)

        return if (accessKeyId != null && secretAccessKey != null && region != null) {
            AwsCredentials(accessKeyId, secretAccessKey, region)
        } else {
            null
        }
    }

    fun hasCredentials(): Boolean {
        return sharedPreferences.contains(KEY_ACCESS_KEY_ID) &&
                sharedPreferences.contains(KEY_SECRET_ACCESS_KEY) &&
                sharedPreferences.contains(KEY_REGION)
    }

    fun clearCredentials() {
        sharedPreferences.edit().clear().apply()
    }

    companion object {
        private const val KEY_ACCESS_KEY_ID = "access_key_id"
        private const val KEY_SECRET_ACCESS_KEY = "secret_access_key"
        private const val KEY_REGION = "region"
    }
}

package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.SettingModel
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.example.mrs_tango.core.data.model.UpsertSettingRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OwnerSettingsRepository {

    companion object {
        private const val TAG = "OwnerSettingsRepo"
    }

    suspend fun getSettings(): Result<StoreSettingsForm> = withContext(Dispatchers.IO) {
        try {
            val map = SupabaseClient.client.from("settings")
                .select()
                .decodeList<SettingModel>()
                .associate { it.key to (it.value ?: "") }

            Result.Success(
                StoreSettingsForm(
                    storeName = map["store_name"].orEmpty(),
                    storeAddress = map["store_address"].orEmpty(),
                    storePhone = map["store_phone"].orEmpty(),
                    qrisMerchantName = map["qris_merchant_name"].orEmpty(),
                    qrisImageUrl = map["qris_image_url"].orEmpty(),
                    qrisPayload = map["qris_payload"].orEmpty()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal getSettings: ${e.message}", e)
            Result.Error(e.message ?: "Gagal memuat pengaturan toko")
        }
    }

    suspend fun saveSettings(form: StoreSettingsForm): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = listOf(
                UpsertSettingRequest(key = "store_name", value = form.storeName, label = "Nama Toko"),
                UpsertSettingRequest(key = "store_address", value = form.storeAddress, label = "Alamat Toko"),
                UpsertSettingRequest(key = "store_phone", value = form.storePhone, label = "Nomor Telepon"),
                UpsertSettingRequest(key = "qris_merchant_name", value = form.qrisMerchantName, label = "Nama Merchant QRIS"),
                UpsertSettingRequest(key = "qris_image_url", value = form.qrisImageUrl, label = "URL Gambar QRIS"),
                UpsertSettingRequest(key = "qris_payload", value = form.qrisPayload, label = "Payload QRIS")
            )

            SupabaseClient.client.from("settings").upsert(payload) {
                onConflict = "key"
            }
            Result.Success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal saveSettings: ${e.message}", e)
            Result.Error(e.message ?: "Gagal menyimpan pengaturan toko")
        }
    }
}
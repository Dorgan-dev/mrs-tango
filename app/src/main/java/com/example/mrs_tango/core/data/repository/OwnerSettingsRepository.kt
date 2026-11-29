package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.SettingModel
import com.example.mrs_tango.core.data.model.StoreSettingsForm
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

    // Mengambil data pengaturan dari Supabase lalu memetakannya ke objek StoreSettingsForm.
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

    // Menyimpan atau memperbarui seluruh field pengaturan toko ke tabel settings di Supabase berdasarkan key.
    suspend fun saveSettings(form: StoreSettingsForm): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = listOf(
                mapOf("key" to "store_name", "value" to form.storeName, "label" to "Nama Toko"),
                mapOf("key" to "store_address", "value" to form.storeAddress, "label" to "Alamat Toko"),
                mapOf("key" to "store_phone", "value" to form.storePhone, "label" to "Nomor Telepon"),
                mapOf("key" to "qris_merchant_name", "value" to form.qrisMerchantName, "label" to "Nama Merchant QRIS"),
                mapOf("key" to "qris_image_url", "value" to form.qrisImageUrl, "label" to "URL Gambar QRIS"),
                mapOf("key" to "qris_payload", "value" to form.qrisPayload, "label" to "Payload QRIS")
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
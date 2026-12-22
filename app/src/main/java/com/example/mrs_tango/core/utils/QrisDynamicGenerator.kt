package com.example.mrs_tango.core.utils

import android.graphics.Bitmap
import android.graphics.Color
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.text.Normalizer
import java.util.Locale

data class GeneratedQris(
    val payload: String,
    val appliedMerchantName: String,
    val appliedAmount: Int
)

object QrisDynamicGenerator {

    private const val TAG_INITIATION_METHOD = "01"
    private const val TAG_CURRENCY = "53"
    private const val TAG_AMOUNT = "54"
    private const val TAG_COUNTRY_CODE = "58"
    private const val TAG_MERCHANT_NAME = "59"
    private const val TAG_MERCHANT_CITY = "60"
    private const val TAG_CRC = "63"

    /**
     * Mengambil nama merchant prioritas dari Nama Toko (store_name) agar setiap perubahan
     * di Pengaturan Owner langsung ikut terpasang pada QRIS saat dipindai.
     */
    fun resolveMerchantName(settings: StoreSettingsForm): String {
        return settings.storeName.trim().ifEmpty {
            settings.qrisMerchantName.trim()
        }
    }

    /**
     * Membangun payload QRIS dinamis dari payload statis + nominal + override nama toko.
     */
    fun buildDynamicPayload(
        staticPayload: String,
        amount: Int,
        merchantNameOverride: String? = null
    ): Result<GeneratedQris> {
        val raw = staticPayload
            .trim()
            .replace("\n", "")
            .replace("\r", "")

        if (raw.isEmpty()) {
            return Result.Error("Payload QRIS statis belum diatur di Pengaturan Owner.")
        }
        if (!raw.startsWith("000201")) {
            return Result.Error("Format payload QRIS tidak valid (harus diawali 000201).")
        }
        if (amount < 0) {
            return Result.Error("Nominal QRIS tidak boleh negatif.")
        }

        val entries = try {
            parseTopLevelTlv(raw)
        } catch (e: IllegalArgumentException) {
            return Result.Error(e.message ?: "Struktur TLV QRIS rusak.")
        }

        // 1. Buang CRC lama (63) & nominal lama (54) agar tidak dobel
        entries.removeAll { it.first == TAG_CRC || it.first == TAG_AMOUNT }

        // 2. Ubah Tag 01 menjadi 12 (Dinamis) jika ada nominal, atau 11 (Statis) jika nominal 0
        val initValue = if (amount > 0) "12" else "11"
        val initIdx = entries.indexOfFirst { it.first == TAG_INITIATION_METHOD }
        if (initIdx >= 0) {
            entries[initIdx] = TAG_INITIATION_METHOD to initValue
        } else {
            val insertAt = if (entries.isNotEmpty()) 1 else 0
            entries.add(insertAt, TAG_INITIATION_METHOD to initValue)
        }

        // 3. Terapkan nama toko terbaru ke Tag 59 (maks. 25 karakter ASCII uppercase)
        val cleanName = merchantNameOverride?.let { sanitizeMerchantName(it) }.orEmpty()
        if (cleanName.isNotEmpty()) {
            val nameIdx = entries.indexOfFirst { it.first == TAG_MERCHANT_NAME }
            if (nameIdx >= 0) {
                entries[nameIdx] = TAG_MERCHANT_NAME to cleanName
            } else {
                val cityIdx = entries.indexOfFirst { it.first == TAG_MERCHANT_CITY }
                val targetIdx = if (cityIdx >= 0) cityIdx else entries.size
                entries.add(targetIdx, TAG_MERCHANT_NAME to cleanName)
            }
        }

        // 4. Sisipkan Tag 54 (Nominal) tepat setelah Tag 53 (Currency) atau sebelum Tag 58 (Country)
        if (amount > 0) {
            val amountStr = amount.toString()
            val currencyIdx = entries.indexOfFirst { it.first == TAG_CURRENCY }
            val countryIdx = entries.indexOfFirst { it.first == TAG_COUNTRY_CODE }
            val amountInsertIdx = when {
                currencyIdx >= 0 -> currencyIdx + 1
                countryIdx >= 0 -> countryIdx
                else -> entries.size
            }
            entries.add(amountInsertIdx, TAG_AMOUNT to amountStr)
        }

        // 5. Susun ulang string TLV + "6304", lalu hitung ulang CRC-16/CCITT-FALSE
        val bodyBuilder = StringBuilder()
        for ((tag, value) in entries) {
            if (value.length > 99) {
                return Result.Error("Panjang nilai pada tag $tag melebihi batas EMVCo (99 karakter).")
            }
            bodyBuilder.append(tag)
            bodyBuilder.append(String.format(Locale.US, "%02d", value.length))
            bodyBuilder.append(value)
        }
        bodyBuilder.append("6304")

        val bodyWithCrcTag = bodyBuilder.toString()
        val crc = calculateCrc16(bodyWithCrcTag)
        val finalPayload = bodyWithCrcTag + crc

        val finalMerchantName = entries.firstOrNull { it.first == TAG_MERCHANT_NAME }?.second.orEmpty()
        return Result.Success(
            GeneratedQris(
                payload = finalPayload,
                appliedMerchantName = finalMerchantName,
                appliedAmount = amount
            )
        )
    }

    /**
     * Sanitasi nama merchant sesuai standar EMVCo QRIS:
     * hanya ASCII aman, huruf besar, dan maksimal 25 karakter.
     */
    fun sanitizeMerchantName(rawName: String): String {
        val normalized = Normalizer.normalize(rawName, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
        return normalized
            .replace(Regex("[^A-Za-z0-9 .,'&/-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .uppercase(Locale.US)
            .take(25)
            .trim()
    }

    /**
     * Parsing TLV level teratas (Tag 2 digit + Length 2 digit + Value sepanjang Length).
     */
    private fun parseTopLevelTlv(payload: String): MutableList<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var index = 0
        while (index < payload.length) {
            if (index + 4 > payload.length) {
                throw IllegalArgumentException("Payload QRIS terpotong pada posisi $index.")
            }
            val tag = payload.substring(index, index + 2)
            val length = payload.substring(index + 2, index + 4).toIntOrNull()
                ?: throw IllegalArgumentException("Panjang tag '$tag' tidak berupa angka.")

            val valueStart = index + 4
            val valueEnd = valueStart + length
            if (valueEnd > payload.length) {
                throw IllegalArgumentException("Nilai pada tag '$tag' melebihi panjang payload.")
            }

            val value = payload.substring(valueStart, valueEnd)
            result.add(tag to value)
            index = valueEnd
        }
        return result
    }

    /**
     * CRC-16/CCITT-FALSE: Polynomial 0x1021, Init 0xFFFF, XorOut 0x0000.
     * Dihitung dari byte ASCII payload sampai "6304".
     */
    fun calculateCrc16(payloadEndingWith6304: String): String {
        var crc = 0xFFFF
        val bytes = payloadEndingWith6304.toByteArray(Charsets.US_ASCII)
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return String.format(Locale.US, "%04X", crc and 0xFFFF)
    }

    /**
     * Merender payload QRIS menjadi Bitmap memakai ZXing (dengan quiet zone putih agar mudah dipindai).
     */
    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val bitMatrix = MultiFormatWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }
}
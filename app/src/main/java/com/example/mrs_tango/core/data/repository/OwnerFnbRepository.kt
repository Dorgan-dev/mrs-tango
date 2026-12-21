package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CreateFnbCategoryRequest
import com.example.mrs_tango.core.data.model.CreateFnbItemRequest
import com.example.mrs_tango.core.data.model.FnbCategoryModel
import com.example.mrs_tango.core.data.model.FnbItemModel
import com.example.mrs_tango.core.data.model.FnbItemWithCategory
import com.example.mrs_tango.core.data.model.UpdateFnbCategoryRequest
import com.example.mrs_tango.core.data.model.UpdateFnbItemRequest
import com.example.mrs_tango.core.data.model.UpdateFnbStockRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OwnerFnbRepository {
    companion object {
        private const val TAG = "OwnerFnbRepo"
    }
    private val client get() = SupabaseClient.client
    private val categoriesTable = "fnb_categories"
    private val itemsTable = "fnb_items"
    private val itemWithCategoryColumns = Columns.raw("*, fnb_categories(name)")

    suspend fun getAllCategories(): Result<List<FnbCategoryModel>> =
        ioResult("Gagal memuat kategori FnB") {
            client.from(categoriesTable)
                .select { order(column = "name", order = Order.ASCENDING) }
                .decodeList()
        }

    suspend fun createCategory(name: String): Result<FnbCategoryModel> =
        ioResult("Gagal menambahkan kategori") {
            val req = CreateFnbCategoryRequest(name = name, isActive = true)
            client.from(categoriesTable)
                .insert(req) { select() }
                .decodeSingle()
        }

    suspend fun updateCategory(categoryId: String, name: String, isActive: Boolean): Result<Boolean> =
        ioResult("Gagal memperbarui kategori") {
            val req = UpdateFnbCategoryRequest(name = name, isActive = isActive)
            client.from(categoriesTable).update(req) {
                filter { eq("id", categoryId) }
            }
            true
        }

    suspend fun deleteCategory(categoryId: String): Result<Boolean> =
        ioResult(
            defaultError = "Gagal menghapus kategori",
            errorMapper = {
                mapForeignKeyError(
                    e = it,
                    foreignKeyMessage = "Kategori tidak bisa dihapus karena masih memiliki item menu. Nonaktifkan saja statusnya.",
                    fallbackMessage = "Gagal menghapus kategori"
                )
            }
        ) {
            deleteById(categoriesTable, categoryId)
            true
        }

    suspend fun getAllItems(): Result<List<FnbItemWithCategory>> =
        ioResult("Gagal memuat daftar menu FnB") {
            client.from(itemsTable)
                .select(columns = itemWithCategoryColumns) { order(column = "name", order = Order.ASCENDING) }
                .decodeList()
        }

    suspend fun createItem(item: FnbItemModel): Result<FnbItemModel> =
        ioResult("Gagal menambahkan menu") {
            val req = CreateFnbItemRequest(
                categoryId = item.categoryId,
                name = item.name,
                price = item.price,
                stock = item.stock,
                isAvailable = item.isAvailable
            )
            client.from(itemsTable)
                .insert(req) { select() }
                .decodeSingle()
        }

    suspend fun updateItem(itemId: String, item: FnbItemModel): Result<Boolean> =
        ioResult("Gagal memperbarui menu") {
            val req = UpdateFnbItemRequest(
                categoryId = item.categoryId,
                name = item.name,
                price = item.price,
                stock = item.stock,
                isAvailable = item.isAvailable
            )
            client.from(itemsTable).update(req) {
                filter { eq("id", itemId) }
            }
            true
        }

    suspend fun updateStockAndAvailability(
        itemId: String,
        newStock: Int,
        isAvailable: Boolean
    ): Result<Boolean> =
        ioResult("Gagal memperbarui stok menu") {
            val safeStock = newStock.coerceAtLeast(0)
            val req = UpdateFnbStockRequest(
                stock = safeStock,
                isAvailable = isAvailable && safeStock > 0
            )
            client.from(itemsTable).update(req) {
                filter { eq("id", itemId) }
            }
            true
        }

    suspend fun deleteItem(itemId: String): Result<Boolean> =
        ioResult(
            defaultError = "Gagal menghapus menu",
            errorMapper = {
                mapForeignKeyError(
                    e = it,
                    foreignKeyMessage = "Menu sudah pernah terjual di transaksi. Matikan tombol 'Tersedia' agar tidak tampil di kasir.",
                    fallbackMessage = "Gagal menghapus menu"
                )
            }
        ) {
            deleteById(itemsTable, itemId)
            true
        }

    private suspend fun deleteById(table: String, id: String) {
        client.from(table).delete { filter { eq("id", id) } }
    }

    private fun mapForeignKeyError(
        e: Exception,
        foreignKeyMessage: String,
        fallbackMessage: String
    ): String {
        val msg = e.message.orEmpty()
        return if (msg.contains("23503") || msg.contains("foreign key", ignoreCase = true)) {
            foreignKeyMessage
        } else {
            msg.ifBlank { fallbackMessage }
        }
    }

    private suspend fun <T> ioResult(
        defaultError: String,
        errorMapper: ((Exception) -> String)? = null,
        block: suspend () -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "$defaultError: ${e.message}", e)
            Result.Error(errorMapper?.invoke(e) ?: e.message ?: defaultError)
        }
    }
}
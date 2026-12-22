package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.DeviceGameLink
import com.example.mrs_tango.core.data.model.GameModel
import com.example.mrs_tango.core.data.model.LinkDeviceGameRequest
import com.example.mrs_tango.core.data.model.UpsertGameRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GameRepository(
    private val storageRepository: StorageRepository = StorageRepository()
) {

    companion object {
        private const val TAG = "GameRepo"
        private const val BUCKET_COVERS = "game-covers"
    }

    suspend fun getAllGames(): Result<List<GameModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val list = SupabaseClient.client.from("games")
                    .select {
                        order(column = "name", order = Order.ASCENDING)
                    }
                    .decodeList<GameModel>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAllGames: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar master game")
            }
        }
    }

    suspend fun createGame(
        name: String,
        genre: String,
        description: String?,
        coverBytes: ByteArray?
    ): Result<GameModel> {
        return withContext(Dispatchers.IO) {
            try {
                var coverUrl: String? = null
                var storagePath: String? = null

                if (coverBytes != null) {
                    val upload = storageRepository.uploadImage(
                        bucketName = BUCKET_COVERS,
                        folderPrefix = "game_${System.currentTimeMillis()}",
                        bytes = coverBytes
                    )
                    if (upload is Result.Error) return@withContext Result.Error(upload.message)
                    val uploaded = (upload as Result.Success).data
                    coverUrl = uploaded.publicUrl
                    storagePath = uploaded.storagePath
                }

                val payload = UpsertGameRequest(
                    name = name.trim(),
                    genre = genre.trim(),
                    description = description?.trim()?.ifEmpty { null },
                    coverUrl = coverUrl,
                    storagePath = storagePath
                )

                val saved = SupabaseClient.client.from("games")
                    .insert(payload) { select() }
                    .decodeSingle<GameModel>()

                Result.Success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal createGame: ${e.message}", e)
                Result.Error(e.message ?: "Gagal menambahkan game baru")
            }
        }
    }

    suspend fun updateGame(
        gameId: String,
        name: String,
        genre: String,
        description: String?,
        newCoverBytes: ByteArray?,
        oldCoverUrl: String?,
        oldStoragePath: String?
    ): Result<GameModel> {
        return withContext(Dispatchers.IO) {
            try {
                var finalCoverUrl = oldCoverUrl
                var finalStoragePath = oldStoragePath
                var uploadedNewPath: String? = null

                if (newCoverBytes != null) {
                    val upload = storageRepository.uploadImage(
                        bucketName = BUCKET_COVERS,
                        folderPrefix = "game_$gameId",
                        bytes = newCoverBytes
                    )
                    if (upload is Result.Error) return@withContext Result.Error(upload.message)
                    val uploaded = (upload as Result.Success).data
                    finalCoverUrl = uploaded.publicUrl
                    finalStoragePath = uploaded.storagePath
                    uploadedNewPath = uploaded.storagePath
                }

                val payload = UpsertGameRequest(
                    name = name.trim(),
                    genre = genre.trim(),
                    description = description?.trim()?.ifEmpty { null },
                    coverUrl = finalCoverUrl,
                    storagePath = finalStoragePath
                )

                val updated = SupabaseClient.client.from("games")
                    .update(payload) {
                        filter { eq("id", gameId) }
                        select()
                    }
                    .decodeSingle<GameModel>()

                // Hapus cover lama hanya setelah update DB berhasil
                if (uploadedNewPath != null && !oldStoragePath.isNullOrBlank() && oldStoragePath != uploadedNewPath) {
                    storageRepository.deleteImage(BUCKET_COVERS, oldStoragePath)
                }

                Result.Success(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal updateGame ($gameId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memperbarui data game")
            }
        }
    }

    suspend fun deleteGame(gameId: String, storagePath: String?): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.from("games").delete {
                    filter { eq("id", gameId) }
                }
                if (!storagePath.isNullOrBlank()) {
                    storageRepository.deleteImage(BUCKET_COVERS, storagePath)
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal deleteGame ($gameId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus game")
            }
        }
    }

    suspend fun getInstalledGameIds(deviceId: String): Result<Set<String>> {
        return withContext(Dispatchers.IO) {
            try {
                val rows = SupabaseClient.client.from("device_games")
                    .select(columns = Columns.raw("id, device_id, game_id")) {
                        filter { eq("device_id", deviceId) }
                    }
                    .decodeList<DeviceGameLink>()
                Result.Success(rows.map { it.gameId }.toSet())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getInstalledGameIds ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat game terinstal")
            }
        }
    }

    suspend fun syncDeviceGames(deviceId: String, selectedGameIds: Set<String>): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val currentRes = getInstalledGameIds(deviceId)
                if (currentRes is Result.Error) return@withContext Result.Error(currentRes.message)
                val currentIds = (currentRes as Result.Success).data

                val toInsert = selectedGameIds - currentIds
                val toDelete = currentIds - selectedGameIds

                if (toInsert.isNotEmpty()) {
                    val payloads = toInsert.map { gid ->
                        LinkDeviceGameRequest(deviceId = deviceId, gameId = gid)
                    }
                    SupabaseClient.client.from("device_games").insert(payloads)
                }

                // Hapus satu per satu agar aman di semua versi supabase-kt
                for (gid in toDelete) {
                    SupabaseClient.client.from("device_games").delete {
                        filter {
                            eq("device_id", deviceId)
                            eq("game_id", gid)
                        }
                    }
                }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal syncDeviceGames ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menyimpan daftar game perangkat")
            }
        }
    }
}
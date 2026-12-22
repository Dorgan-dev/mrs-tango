package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UpsertGameRequest(
    val name: String,
    val genre: String,
    val description: String? = null,
    @SerialName("cover_url")
    val coverUrl: String? = null,
    @SerialName("storage_path")
    val storagePath: String? = null
)

@Serializable
data class LinkDeviceGameRequest(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("game_id")
    val gameId: String
)
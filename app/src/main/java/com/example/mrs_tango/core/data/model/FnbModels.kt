package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FnbCategoryModel(
    val id: String? = null,
    val name: String,
    @SerialName("is_active")
    val isActive: Boolean = true
)

@Serializable
data class FnbItemModel(
    val id: String = "",
    @SerialName("category_id")
    val categoryId: String = "",
    val name: String = "",
    val price: Int = 0,
    val stock: Int = 0,
    @SerialName("is_available")
    val isAvailable: Boolean = true
)

typealias CashierFnbMenuItem = FnbItemModel

@Serializable
data class FnbCategorySummary(
    val name: String = "Tanpa Kategori"
)

@Serializable
data class FnbItemWithCategory(
    val id: String,
    @SerialName("category_id")
    val categoryId: String,
    val name: String,
    val price: Int,
    val stock: Int = 0,
    @SerialName("is_available")
    val isAvailable: Boolean = true,
    @SerialName("fnb_categories")
    val category: FnbCategorySummary? = null
)

@Serializable
data class CreateFnbCategoryRequest(
    val name: String,
    @SerialName("is_active")
    val isActive: Boolean = true
)

@Serializable
data class CreateFnbItemRequest(
    @SerialName("category_id")
    val categoryId: String,
    val name: String,
    val price: Int,
    val stock: Int,
    @SerialName("is_available")
    val isAvailable: Boolean = true
)

@Serializable
data class UpdateFnbCategoryRequest(
    val name: String,
    @SerialName("is_active")
    val isActive: Boolean
)

@Serializable
data class UpdateFnbItemRequest(
    @SerialName("category_id")
    val categoryId: String,
    val name: String,
    val price: Int,
    val stock: Int,
    @SerialName("is_available")
    val isAvailable: Boolean
)
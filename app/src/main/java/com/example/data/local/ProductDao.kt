package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM scanned_products ORDER BY scannedAt DESC")
    fun getAllScannedProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM scanned_products WHERE isBookmarked = 1 ORDER BY scannedAt DESC")
    fun getBookmarkedProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM scanned_products WHERE barcode = :barcode LIMIT 1")
    suspend fun getProductByBarcode(barcode: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE scanned_products SET isBookmarked = :isBookmarked WHERE barcode = :barcode")
    suspend fun updateBookmark(barcode: String, isBookmarked: Boolean)

    @Query("DELETE FROM scanned_products WHERE barcode = :barcode")
    suspend fun deleteProduct(barcode: String)

    @Query("DELETE FROM scanned_products")
    suspend fun clearHistory()
}

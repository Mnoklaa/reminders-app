package com.mohamed.reminders.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    @Query("SELECT * FROM items WHERE archived = 0 ORDER BY createdAt DESC")
    fun activeItems(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE archived = 1 ORDER BY createdAt DESC")
    fun archivedItems(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE archived = 0 ORDER BY createdAt DESC")
    suspend fun activeItemsNow(): List<Item>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun byId(id: Long): Item?

    @Insert
    suspend fun insert(item: Item): Long

    @Update
    suspend fun update(item: Item)

    @Query("UPDATE items SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE items SET archived = 0 WHERE id = :id")
    suspend fun unarchive(id: Long)
}

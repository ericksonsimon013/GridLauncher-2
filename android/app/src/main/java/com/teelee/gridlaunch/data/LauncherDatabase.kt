package com.teelee.gridlaunch.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "home_items")
data class HomeItemEntity(
    @PrimaryKey val packageName: String,
    val container: String, // "home" | "dock" | "folder"
    val folderId: String? = null,
    val pageIndex: Int = 0,
    val row: Int = 0,
    val col: Int = 0,
    val isHidden: Boolean = false,
    val customLabel: String? = null
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val pageIndex: Int = 0,
    val row: Int = 0,
    val col: Int = 0
)

@Dao
interface LauncherLayoutDao {
    @Query("SELECT * FROM home_items ORDER BY pageIndex ASC, row ASC, col ASC")
    fun observeItems(): Flow<List<HomeItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: HomeItemEntity)

    @Query("DELETE FROM home_items WHERE packageName = :packageName")
    suspend fun removeShortcut(packageName: String)

    @Query("SELECT * FROM folders ORDER BY pageIndex ASC, row ASC, col ASC")
    fun observeFolders(): Flow<List<FolderEntity>>
}

@Database(entities = [HomeItemEntity::class, FolderEntity::class], version = 2, exportSchema = false)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun layoutDao(): LauncherLayoutDao
}

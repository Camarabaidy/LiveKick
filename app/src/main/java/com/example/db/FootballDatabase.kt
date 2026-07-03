package com.example.db

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_matches")
data class FavoriteMatchEntity(
    @PrimaryKey val matchId: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Dao
interface FavoriteMatchDao {
    @Query("SELECT matchId FROM favorite_matches")
    fun getFavoriteMatchIdsFlow(): Flow<List<Int>>

    @Query("SELECT matchId FROM favorite_matches")
    suspend fun getFavoriteMatchIds(): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteMatch(favorite: FavoriteMatchEntity)

    @Query("DELETE FROM favorite_matches WHERE matchId = :matchId")
    suspend fun removeFavoriteMatch(matchId: Int)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_matches WHERE matchId = :matchId)")
    suspend fun isFavoriteMatch(matchId: Int): Boolean
}

@Database(entities = [FavoriteMatchEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteMatchDao(): FavoriteMatchDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "football_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

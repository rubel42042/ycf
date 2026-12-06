package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CloneDao {
    @Query("SELECT * FROM clone_instances ORDER BY lastLaunchedAt DESC, createdAt DESC, cloneNumber ASC")
    fun observeAllClones(): Flow<List<CloneInstanceEntity>>

    @Query("SELECT * FROM clone_instances WHERE sourcePackageName = :packageName ORDER BY cloneNumber ASC")
    fun observeClonesForPackage(packageName: String): Flow<List<CloneInstanceEntity>>

    @Query("SELECT * FROM clone_instances WHERE id = :id LIMIT 1")
    suspend fun getCloneById(id: Long): CloneInstanceEntity?

    @Query("SELECT * FROM clone_instances WHERE id = :id LIMIT 1")
    fun observeCloneById(id: Long): Flow<CloneInstanceEntity?>

    @Query("SELECT MAX(cloneNumber) FROM clone_instances WHERE sourcePackageName = :packageName")
    suspend fun getMaxCloneNumberForPackage(packageName: String): Int?

    @Query("SELECT COUNT(*) FROM clone_instances WHERE sourcePackageName = :packageName")
    suspend fun getCountForPackage(packageName: String): Int

    @Query("SELECT * FROM clone_instances WHERE sourcePackageName = :packageName")
    suspend fun getClonesForPackageOnce(packageName: String): List<CloneInstanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClones(clones: List<CloneInstanceEntity>): List<Long>

    @Update
    suspend fun updateClone(clone: CloneInstanceEntity)

    @Query("DELETE FROM clone_instances WHERE id = :id")
    suspend fun deleteCloneById(id: Long)

    @Query("DELETE FROM clone_instances WHERE id IN (:ids)")
    suspend fun deleteClonesByIds(ids: List<Long>)

    @Query("DELETE FROM clone_instances WHERE sourcePackageName = :packageName")
    suspend fun deleteAllForPackage(packageName: String)

    @Query("DELETE FROM clone_instances")
    suspend fun deleteAllClones()
}

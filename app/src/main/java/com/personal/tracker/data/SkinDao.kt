package com.personal.tracker.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SkinStepRow(@Embedded val item: SkinStep, val name: String, val kind: ProductKind, val active: Active)

@Dao
interface SkinDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addProducts(items: List<SkinProduct>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addSteps(items: List<SkinStep>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addLogs(items: List<SkinLog>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addUses(items: List<SkinUse>)
    @Insert suspend fun add(item: SkinCheck)
    @Insert suspend fun add(item: HairLog)

    @Update suspend fun update(item: SkinProduct)
    @Update suspend fun update(item: SkinStep)
    @Update suspend fun update(item: SkinLog)
    @Update suspend fun update(item: SkinCheck)
    @Update suspend fun update(item: HairLog)

    @Query("SELECT COUNT(*) FROM skin_product") suspend fun productCount(): Int
    @Query("SELECT * FROM skin_product WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE") fun products(): Flow<List<SkinProduct>>
    @Query("SELECT * FROM skin_product WHERE id = :id") suspend fun product(id: String): SkinProduct?

    @Query(
        "SELECT s.*, p.name, p.kind, p.active FROM skin_step s JOIN skin_product p ON p.id = s.productId " +
            "WHERE s.deletedAt IS NULL AND p.deletedAt IS NULL ORDER BY s.slot, s.position",
    )
    fun steps(): Flow<List<SkinStepRow>>
    @Query("SELECT * FROM skin_step WHERE id = :id") suspend fun step(id: String): SkinStep?

    @Query("SELECT * FROM skin_log WHERE deletedAt IS NULL ORDER BY loggedAt DESC") fun logs(): Flow<List<SkinLog>>
    @Query("SELECT * FROM skin_log WHERE id = :id") suspend fun log(id: String): SkinLog?
    @Query("SELECT u.* FROM skin_use u JOIN skin_log l ON l.id = u.logId WHERE l.deletedAt IS NULL ORDER BY u.rowid") fun uses(): Flow<List<SkinUse>>

    @Query("SELECT * FROM skin_check WHERE deletedAt IS NULL ORDER BY createdAt DESC") fun checks(): Flow<List<SkinCheck>>
    @Query("SELECT * FROM skin_check WHERE date = :date AND deletedAt IS NULL") suspend fun checkOn(date: String): SkinCheck?
    @Query("SELECT * FROM hair_log WHERE deletedAt IS NULL ORDER BY loggedAt DESC") fun hair(): Flow<List<HairLog>>
    @Query("SELECT * FROM hair_log WHERE id = :id") suspend fun hair(id: String): HairLog?
}

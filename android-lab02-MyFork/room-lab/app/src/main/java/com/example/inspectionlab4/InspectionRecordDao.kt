package com.example.inspectionlab4

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InspectionRecordDao {
    @Insert
    suspend fun insert(record: InspectionRecord): Long

    @Query("SELECT * FROM inspection_records ORDER BY recordedAt DESC, id DESC")
    fun observeAll(): Flow<List<InspectionRecord>>

    @Query("SELECT * FROM inspection_records WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): InspectionRecord?

    @Query("SELECT COUNT(*) FROM inspection_records")
    fun observeCount(): Flow<Int>
}

@Dao
interface RouteRecordDao {
    @Insert
    suspend fun insert(record: RouteRecord): Long

    @Query("SELECT * FROM route_records ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<RouteRecord>>

    @Query("SELECT * FROM route_records WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): RouteRecord?
}

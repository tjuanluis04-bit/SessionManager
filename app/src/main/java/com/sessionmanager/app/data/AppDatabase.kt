package com.sessionmanager.app.data

import android.content.Context
import androidx.room.*
import com.sessionmanager.app.notifications.ResetAlarms
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Transaction
    @Query("SELECT * FROM sessions ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<SessionWithProjects>>

    @Query("SELECT * FROM sessions")
    suspend fun all(): List<Session>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun find(id: Long): Session?

    // Upsert y no REPLACE: reemplazar la fila borraría en cascada sus proyectos.
    @Upsert
    suspend fun save(session: Session)

    @Delete
    suspend fun delete(session: Session)

    @Upsert
    suspend fun saveProject(project: Project)

    @Delete
    suspend fun deleteProject(project: Project)
}

@Database(entities = [Session::class, Project::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        fun build(context: Context) =
            Room.databaseBuilder(context, AppDatabase::class.java, "sessions.db").build()
    }
}

class SessionRepository(private val dao: SessionDao, private val alarms: ResetAlarms) {
    val sessions = dao.observeAll()
    suspend fun find(id: Long) = dao.find(id)
    suspend fun save(session: Session) {
        dao.save(session)
        if (session.id != 0L) alarms.schedule(session)
    }
    suspend fun delete(session: Session) {
        dao.delete(session)
        alarms.cancel(session.id)
    }
    suspend fun restoreAlarms(notifyMissed: Boolean) =
        dao.all().forEach { alarms.schedule(it, notifyMissed) }
    suspend fun saveProject(project: Project) {
        val now = System.currentTimeMillis()
        val created = if (project.id == 0L) now else project.createdAt
        dao.saveProject(project.copy(createdAt = created, updatedAt = now))
    }
    suspend fun deleteProject(project: Project) = dao.deleteProject(project)
}

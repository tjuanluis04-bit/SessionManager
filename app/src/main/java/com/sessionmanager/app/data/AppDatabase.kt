package com.sessionmanager.app.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sessionmanager.app.notifications.ResetAlarms
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface SessionDao {
    @Transaction
    @Query("SELECT * FROM sessions")
    fun observeAll(): Flow<List<SessionWithProjects>>

    @Query("SELECT * FROM sessions")
    suspend fun all(): List<Session>

    @Query("SELECT * FROM sessions WHERE resetAt IS NOT NULL AND resetAt <= :now")
    suspend fun due(now: Long): List<Session>

    @Query("UPDATE sessions SET available = 1, resetAt = NULL WHERE id = :id AND resetAt = :resetAt")
    suspend fun release(id: Long, resetAt: Long): Int

    // Upsert y no REPLACE: reemplazar la fila borraría en cascada sus proyectos.
    @Upsert
    suspend fun save(session: Session)

    @Delete
    suspend fun delete(session: Session)

    @Upsert
    suspend fun saveProject(project: Project)

    @Delete
    suspend fun deleteProject(project: Project)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()

    @Insert
    suspend fun insertSession(session: Session): Long

    @Insert
    suspend fun insertProject(project: Project)

    /** Todo o nada: si algo falla se conservan los datos anteriores. */
    @Transaction
    suspend fun replaceAll(data: List<SessionWithProjects>) {
        deleteAll()
        data.forEach { item ->
            val id = insertSession(item.session.copy(id = 0))
            item.projects.forEach { insertProject(it.copy(id = 0, sessionId = id)) }
        }
    }
}

@Database(entities = [Session::class, Project::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        private val addWorkSessions = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) =
                db.execSQL("ALTER TABLE projects ADD COLUMN workSessions INTEGER NOT NULL DEFAULT 0")
        }

        private val addNewAndReady = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN isNew INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE projects ADD COLUMN readyWith TEXT")
            }
        }

        fun build(context: Context) =
            Room.databaseBuilder(context, AppDatabase::class.java, "sessions.db")
                .addMigrations(addWorkSessions, addNewAndReady).build()
    }
}

class SessionRepository(private val dao: SessionDao, private val alarms: ResetAlarms) {
    val sessions = dao.observeAll().map { all ->
        all.sortedWith(compareBy<SessionWithProjects> { naturalKey(it.session.name) }.thenBy { it.session.id })
    }
    suspend fun save(session: Session) {
        dao.save(session)
        if (session.id != 0L) alarms.schedule(session)
    }
    suspend fun delete(session: Session) {
        dao.delete(session)
        alarms.cancel(session.id)
    }
    suspend fun replaceAll(data: List<SessionWithProjects>) {
        val old = dao.all()
        dao.replaceAll(data)
        old.forEach { alarms.cancel(it.id) }
        restoreAlarms()
    }
    suspend fun restoreAlarms() {
        applyDueResets()
        dao.all().forEach(alarms::schedule)
    }
    /** Pone en verde las sesiones cuya hora llegó; release() evita avisar dos veces. */
    suspend fun applyDueResets() {
        dao.due(System.currentTimeMillis()).forEach {
            if (dao.release(it.id, it.resetAt!!) == 1 && it.notificationsEnabled) alarms.show(it)
        }
    }
    suspend fun saveProject(project: Project) {
        val now = System.currentTimeMillis()
        val created = if (project.id == 0L) now else project.createdAt
        // La estrella de "nuevo" se quita al pasar a trabajando.
        dao.saveProject(project.copy(createdAt = created, updatedAt = now,
            isNew = project.isNew && project.status != ProjectStatus.WORKING))
    }
    suspend fun deleteProject(project: Project) = dao.deleteProject(project)
}

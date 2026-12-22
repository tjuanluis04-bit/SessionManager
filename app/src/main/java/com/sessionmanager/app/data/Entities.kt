package com.sessionmanager.app.data

import androidx.room.*

enum class ProjectStatus { UPDATE_WRITTEN, WORKING, NO_IDEAS }
enum class Priority { LOW, MEDIUM, HIGH }

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val email: String,
    val available: Boolean = true,      // se confirma a mano
    val resetAt: Long? = null,          // independiente de available
    val notificationsEnabled: Boolean = false,
)

@Entity(
    tableName = "projects",
    foreignKeys = [ForeignKey(Session::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")],
)
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val name: String,
    val description: String = "",
    val status: ProjectStatus = ProjectStatus.NO_IDEAS,
    val priority: Priority = Priority.MEDIUM,
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val workSessions: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

data class SessionWithProjects(
    @Embedded val session: Session,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val projects: List<Project>,
)

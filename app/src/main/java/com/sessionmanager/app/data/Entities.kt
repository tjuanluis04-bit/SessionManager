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
    @ColumnInfo(defaultValue = "0") val isNew: Boolean = false,
    val readyWith: ReadyWith? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

private val digits = Regex("\\d+")

/** Clave de orden natural: "2" va antes que "10". */
fun naturalKey(text: String) = digits.replace(text.lowercase()) { it.value.padStart(12, '0') }

enum class ReadyWith(val label: String) { BOTH("Imagen y texto"), TEXT("Solo texto"), IMAGE("Solo imagen") }
enum class Provider { GOOGLE, PROTON }

fun providerOf(email: String): Provider? = when (email.substringAfterLast('@').lowercase()) {
    "gmail.com", "googlemail.com" -> Provider.GOOGLE
    "proton.me", "protonmail.com", "protonmail.ch", "pm.me" -> Provider.PROTON
    else -> null
}

data class SessionWithProjects(
    @Embedded val session: Session,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val projects: List<Project>,
)

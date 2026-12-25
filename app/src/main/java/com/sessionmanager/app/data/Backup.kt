package com.sessionmanager.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Copia en JSON. Los id no se guardan: al importar se crean nuevos. */
object Backup {
    private const val APP = "claude-session-manager"

    fun encode(data: List<SessionWithProjects>): String = JSONObject()
        .put("app", APP)
        .put("version", 1)
        .put("sessions", JSONArray(data.map { item ->
            val s = item.session
            JSONObject()
                .put("name", s.name).put("email", s.email).put("available", s.available)
                .put("resetAt", s.resetAt ?: JSONObject.NULL)
                .put("notificationsEnabled", s.notificationsEnabled)
                .put("projects", JSONArray(item.projects.map { p ->
                    JSONObject()
                        .put("name", p.name).put("description", p.description).put("notes", p.notes)
                        .put("status", p.status.name).put("priority", p.priority.name)
                        .put("workSessions", p.workSessions).put("isNew", p.isNew)
                        .put("readyWith", p.readyWith?.name ?: JSONObject.NULL)
                        .put("createdAt", p.createdAt).put("updatedAt", p.updatedAt)
                }))
        }))
        .toString(2)

    /** Lanza una excepción si el archivo no es válido, antes de tocar la base de datos. */
    fun decode(text: String): List<SessionWithProjects> {
        val root = JSONObject(text)
        require(root.getString("app") == APP && root.getInt("version") == 1)
        return root.getJSONArray("sessions").objects().map { s ->
            val session = Session(
                name = s.getString("name"), email = s.getString("email"),
                available = s.getBoolean("available"),
                resetAt = if (s.isNull("resetAt")) null else s.getLong("resetAt"),
                notificationsEnabled = s.getBoolean("notificationsEnabled"),
            )
            SessionWithProjects(session, s.getJSONArray("projects").objects().map { p ->
                Project(
                    sessionId = 0, name = p.getString("name"),
                    description = p.getString("description"), notes = p.getString("notes"),
                    status = ProjectStatus.valueOf(p.getString("status")),
                    priority = Priority.valueOf(p.getString("priority")),
                    workSessions = p.getInt("workSessions"), isNew = p.optBoolean("isNew"),
                    readyWith = if (p.isNull("readyWith")) null else ReadyWith.valueOf(p.getString("readyWith")),
                    createdAt = p.getLong("createdAt"), updatedAt = p.getLong("updatedAt"),
                )
            })
        }
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}

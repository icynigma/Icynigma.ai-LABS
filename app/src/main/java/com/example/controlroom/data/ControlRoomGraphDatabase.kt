package com.example.controlroom.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        GraphNodeEntity::class,
        GraphEdgeEntity::class,
        AutomationTaskEntity::class,
        ScreenSnapshotEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ControlRoomGraphDatabase : RoomDatabase() {

    abstract fun graphifyDao(): GraphifyDao

    companion object {
        private const val DATABASE_NAME = "controlroom_graphify.db"

        @Volatile
        private var INSTANCE: ControlRoomGraphDatabase? = null

        fun getInstance(context: Context): ControlRoomGraphDatabase {
            val appContext = context.applicationContext
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    appContext,
                    ControlRoomGraphDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(true)
                    .addCallback(SeedCallback(appContext))
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): ControlRoomGraphDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                ControlRoomGraphDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }

    private class SeedCallback(private val appContext: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val dao = getInstance(appContext).graphifyDao()
                val coreId = dao.insertNode(
                    GraphNodeEntity(
                        label = "ControlRoom Core (open-jarvis)",
                        category = "SYSTEM",
                        propertiesJson = """{"version":"2.1","engine":"open-jarvis","bridge":"icynigma.ai"}""",
                        checkpointTag = "controlroom"
                    )
                )
                val accessId = dao.insertNode(
                    GraphNodeEntity(
                        label = "Accessibility & Gesture Driver",
                        category = "PERMISSION",
                        propertiesJson = """{"fallbackSimulator":true,"gestures":true}""",
                        checkpointTag = "controlroom"
                    )
                )
                val bridgeId = dao.insertNode(
                    GraphNodeEntity(
                        label = "Icynigma.ai /control Device Bridge",
                        category = "INTENT",
                        propertiesJson = """{"command":"/control","hybrid":"ollama+gemini+loci"}""",
                        checkpointTag = "controlroom"
                    )
                )
                dao.insertEdge(
                    GraphEdgeEntity(
                        fromNodeId = coreId,
                        toNodeId = accessId,
                        relation = "DEPENDS_ON",
                        weight = 1.0f
                    )
                )
                dao.insertEdge(
                    GraphEdgeEntity(
                        fromNodeId = bridgeId,
                        toNodeId = coreId,
                        relation = "TRIGGERS",
                        weight = 1.0f
                    )
                )
            }
        }
    }
}

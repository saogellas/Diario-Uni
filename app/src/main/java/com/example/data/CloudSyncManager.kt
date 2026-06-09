package com.example.data

import android.util.Log
import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class CloudSyncManager private constructor(
    private val db: AppDatabase,
    private val repository: UniRepository,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        @Volatile
        private var INSTANCE: CloudSyncManager? = null

        fun getInstance(db: AppDatabase, repository: UniRepository): CloudSyncManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CloudSyncManager(db, repository).also { INSTANCE = it }
            }
        }
    }

    private val syncMutex = Mutex()

    suspend fun syncNow(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!syncMutex.tryLock()) {
            return@withContext Result.failure(IllegalStateException("Sync_In_Progress"))
        }
        try {
            val user = auth.currentUser ?: return@withContext Result.failure(Exception("Nessun utente loggato"))
            val userId = user.uid

            val userRef = firestore.collection("users").document(userId)

            db.withTransaction {
                // --- PROFILO ---
                val profileRef = userRef.collection("profile").document("main")
                val localProfile = db.universityProfileDao().getProfileSync().first()
                val remoteProfileSnapshot = profileRef.get().await()
                val remoteProfile = remoteProfileSnapshot.toObject(UniversityProfile::class.java)

                if (localProfile == null && remoteProfile != null) {
                    if (!remoteProfile.deleted) {
                        db.universityProfileDao().saveProfile(remoteProfile.copy(id = 1))
                    }
                } else if (localProfile != null && remoteProfile == null) {
                    if (!localProfile.deleted) {
                        profileRef.set(localProfile).await()
                    }
                } else if (localProfile != null && remoteProfile != null) {
                    if (localProfile.updatedAt > remoteProfile.updatedAt) {
                        profileRef.set(localProfile).await()
                    } else if (remoteProfile.updatedAt > localProfile.updatedAt) {
                        db.universityProfileDao().saveProfile(remoteProfile.copy(id = 1)) // Keep local SQLite PK
                    }
                }

                // --- CORSI ---
                syncCollection(
                    collectionRef = userRef.collection("courses"),
                    localList = db.courseDao().getAllCoursesSync().first(),
                    remoteClass = Course::class.java,
                    getSyncId = { it.syncId },
                    getUpdatedAt = { it.updatedAt },
                    getDeleted = { it.deleted },
                    getRestoredAt = { it.restoredAt },
                    insertLocal = { db.courseDao().insertCourse(it.copy(id = 0)) },
                    updateLocal = { remote, local -> db.courseDao().insertCourse(remote.copy(id = local.id)) },
                    physicallyDeleteLocal = { db.courseDao().physicallyDeleteCourse(it.syncId) }
                )

                // --- ESAMI ---
                syncCollection(
                    collectionRef = userRef.collection("exams"),
                    localList = db.examDao().getAllExamsSync().first(),
                    remoteClass = Exam::class.java,
                    getSyncId = { it.syncId },
                    getUpdatedAt = { it.updatedAt },
                    getDeleted = { it.deleted },
                    getRestoredAt = { it.restoredAt },
                    insertLocal = { db.examDao().insertExam(it.copy(id = 0)) },
                    updateLocal = { remote, local -> db.examDao().insertExam(remote.copy(id = local.id)) },
                    physicallyDeleteLocal = { db.examDao().physicallyDeleteExam(it.syncId) }
                )

                // --- CALENDARIO ---
                syncCollection(
                    collectionRef = userRef.collection("calendar_events"),
                    localList = db.calendarEventDao().getAllEventsSync().first(),
                    remoteClass = CalendarEvent::class.java,
                    getSyncId = { it.syncId },
                    getUpdatedAt = { it.updatedAt },
                    getDeleted = { it.deleted },
                    getRestoredAt = { it.restoredAt },
                    insertLocal = { db.calendarEventDao().insertEvent(it.copy(id = 0)) },
                    updateLocal = { remote, local -> db.calendarEventDao().insertEvent(remote.copy(id = local.id)) },
                    physicallyDeleteLocal = { db.calendarEventDao().physicallyDeleteEvent(it.syncId) }
                )

                // --- PIANO DI STUDI ---
                syncCollection(
                    collectionRef = userRef.collection("study_plan"),
                    localList = db.studyPlanItemDao().getAllItemsSync().first(),
                    remoteClass = StudyPlanItem::class.java,
                    getSyncId = { it.syncId },
                    getUpdatedAt = { it.updatedAt },
                    getDeleted = { it.deleted },
                    getRestoredAt = { it.restoredAt },
                    insertLocal = { db.studyPlanItemDao().insertItem(it.copy(id = 0)) },
                    updateLocal = { remote, local -> db.studyPlanItemDao().insertItem(remote.copy(id = local.id)) },
                    physicallyDeleteLocal = { db.studyPlanItemDao().physicallyDeleteItem(it.syncId) }
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun <T : Any> syncCollection(
        collectionRef: com.google.firebase.firestore.CollectionReference,
        localList: List<T>,
        remoteClass: Class<T>,
        getSyncId: (T) -> String,
        getUpdatedAt: (T) -> Long,
        getDeleted: (T) -> Boolean,
        getRestoredAt: (T) -> Long,
        insertLocal: suspend (T) -> Unit,
        updateLocal: suspend (T, T) -> Unit,
        physicallyDeleteLocal: suspend (T) -> Unit
    ) {
        val remoteSnapshot = collectionRef.get().await()
        val remoteList = remoteSnapshot.documents.mapNotNull { it.toObject(remoteClass) }

        val remoteMap = remoteList.associateBy { getSyncId(it) }
        val localMap = localList.associateBy { getSyncId(it) }

        val allIds = remoteMap.keys + localMap.keys
        val thirtyDaysAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)

        for (id in allIds) {
            val local = localMap[id]
            val remote = remoteMap[id]

            if (local == null && remote != null) {
                // Item exists on remote but not locally.
                if (!getDeleted(remote)) {
                    insertLocal(remote)
                } else if (getUpdatedAt(remote) < thirtyDaysAgo) {
                    // Tombstone on remote is very old, clean it up
                    collectionRef.document(id).delete().await()
                }
            } else if (local != null && remote == null) {
                // Item exists locally but not remotely.
                if (!getDeleted(local)) {
                    // It was created locally and not synced yet. Push it.
                    collectionRef.document(id).set(local).await()
                } else {
                    // It's a local tombstone that was never pushed, so it doesn't exist remotely anyway.
                    // We can safely clean it up locally.
                    physicallyDeleteLocal(local)
                }
            } else if (local != null && remote != null) {
                // Item exists on both. Resolve conflict with Deletion-Wins policy, unless explicitly restored.
                val isLocalDeleted = getDeleted(local)
                val isRemoteDeleted = getDeleted(remote)

                val localTime = getUpdatedAt(local)
                val remoteTime = getUpdatedAt(remote)

                if (isLocalDeleted && !isRemoteDeleted) {
                    if (getRestoredAt(remote) > localTime) {
                        // Remote was explicitly restored AFTER local deleted it.
                        updateLocal(remote, local)
                    } else {
                        // Remote is just an old/new edit, but local is deleted. Deletion prevails!
                        collectionRef.document(id).set(local).await()
                        if (localTime < thirtyDaysAgo) {
                            physicallyDeleteLocal(local)
                            collectionRef.document(id).delete().await()
                        }
                    }
                } else if (!isLocalDeleted && isRemoteDeleted) {
                    if (getRestoredAt(local) > remoteTime) {
                        // Local was explicitly restored AFTER remote deleted it.
                        collectionRef.document(id).set(local).await()
                    } else {
                        // Local is just an edit, but remote is deleted. Deletion prevails!
                        updateLocal(remote, local)
                    }
                } else {
                    // Both deleted, or Both not-deleted -> use standard LWW on updatedAt
                    if (localTime > remoteTime) {
                        collectionRef.document(id).set(local).await()
                        if (isLocalDeleted && localTime < thirtyDaysAgo) {
                            physicallyDeleteLocal(local)
                            collectionRef.document(id).delete().await()
                        }
                    } else if (remoteTime > localTime) {
                        updateLocal(remote, local)
                    } else {
                        if (isLocalDeleted && localTime < thirtyDaysAgo) {
                            physicallyDeleteLocal(local)
                            collectionRef.document(id).delete().await()
                        }
                    }
                }
            }
        }
    }
}

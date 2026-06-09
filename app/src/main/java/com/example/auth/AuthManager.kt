package com.example.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Eccezione personalizzata lanciata se l'utente tenta di accedere con email
 * non ancora verificata tramite il link di conferma inviato per posta.
 */
class EmailNotVerifiedException(message: String) : Exception(message)

/**
 * Eccezione personalizzata lanciata quando l'account Google che si desidera collegare
 * è già registrato come utente a sé stante su Firebase (User Collision).
 */
class AccountCollisionException(message: String, cause: Throwable) : Exception(message, cause)

/**
 * Gestore dell'autenticazione Firebase con supporto per Email/Password (con verifica obbligatoria)
 * e Google Sign-In con collegamento (Linking) avanzato degli account.
 */
object AuthManager {

    private val firebaseAuth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    /**
     * Registra un nuovo utente tramite Email e Password.
     * Dopo la registrazione, invia l'email di conferma e disconnette l'utente.
     */
    suspend fun registerWithEmail(email: String, password: String): AuthResult {
        return try {
            val authResult = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            val user = authResult.user
            
            if (user != null) {
                try {
                    user.sendEmailVerification().await()
                } catch (e: Exception) {
                    throw Exception("Registrazione completata, ma non è stato possibile inviare l'email di verifica: ${e.localizedMessage}")
                } finally {
                    firebaseAuth.signOut()
                }
            } else {
                throw Exception("Impossibile creare il profilo utente.")
            }
            authResult
        } catch (e: FirebaseAuthUserCollisionException) {
            throw AccountCollisionException(
                "Questa email è già associata ad un account (probabilmente hai usato Google Sign-In in precedenza).\n" +
                "Per favore, accedi usando Google. Potrai aggiungere la tua password nelle Impostazioni più tardi.",
                e
            )
        }
    }

    /**
     * Esegue l'accesso tramite Email e Password.
     * Verifica obbligatoriamente che l'indirizzo email sia stato verificato.
     * Se non è verificato, disconnette l'utente e lancia EmailNotVerifiedException.
     */
    suspend fun loginWithEmail(email: String, password: String): AuthResult {
        val authResult = firebaseAuth.signInWithEmailAndPassword(email, password).await()
        val user = authResult.user
        
        if (user != null) {
            // Ricarichiamo il profilo per assicurarci di avere lo stato del flag 'isEmailVerified' aggiornato
            user.reload().await()
            if (!user.isEmailVerified) {
                firebaseAuth.signOut()
                throw EmailNotVerifiedException(
                    "La tua email non è stata ancora verificata!\n\n" +
                    "Ti abbiamo inviato un link di conferma alla casella di posta ($email). " +
                    "Per favore clicca sul link e riprova ad accedere."
                )
            }
        } else {
            throw Exception("Impossibile accedere al profilo utente.")
        }
        
        return authResult
    }

    /**
     * Esegue l'accesso nativo diretto tramite Google Sign-In utilizzando l'IdToken.
     */
    suspend fun loginWithGoogle(idToken: String): AuthResult {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return try {
            firebaseAuth.signInWithCredential(credential).await()
        } catch (e: FirebaseAuthUserCollisionException) {
            throw AccountCollisionException(
                "Esiste già un account con questa email creato tramite Email/Password.\n" +
                "Per favore, accedi prima con Email e Password, e poi collega Google dalle Impostazioni.",
                e
            )
        }
    }

    /**
     * Accede con Email/Password e poi collega immediatamente la credenziale Google fornita.
     */
    suspend fun loginAndLinkGoogle(email: String, password: String, idToken: String): AuthResult {
        val authResult = loginWithEmail(email, password)
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        try {
            firebaseAuth.currentUser?.linkWithCredential(credential)?.await()
        } catch (e: Exception) {
            // Ignoriamo l'errore se per qualche motivo il linking è fallito (ad es. era già linkato)
            // Lavorerà comunque come login riuscito.
        }
        return authResult
    }

    /**
     * Collega (Link) l'account Google corrente all'account loggato mediante Email/Password.
     * Se l'account Google è già registrato come utente separato nel sistema, Firebase
     * lancerà FirebaseAuthUserCollisionException, che gestiamo nel blocco catch.
     *
     * GESTIONE COLLISIONE ACCOUNT (FirebaseAuthUserCollisionException):
     * Questa eccezione si verifica se le credenziali Google sono già associate ad un altro ID utente
     * Firebase esistente. Per gestire questo scenario il developer ha diverse scelte architetturali:
     * 1. Informare chiaramente l'utente ed esortarlo a fare il login diretto con Google (Sign-In standard)
     *    se voleva usare quel profilo.
     * 2. Offrire una procedura di Merge: loggarsi momentaneamente all'account Google a sé stante,
     *    salvare i dati di quel profilo cloud o eliminarlo (se l'utente acconsente), disconnettersi,
     *    ri-accedere con l'Email e riprovare il collegamento.
     * 3. Agganciare i dati di business dell'utente (come i corsi o le valutazioni)
     *    all'UUID dell'account principale, implementando una logica lato server o Firestore per migrare
     *    i record da un utente all'altro se viene avviato un merge esplicito consentito.
     */
    suspend fun linkEmailAccount(email: String, password: String): AuthResult {
        val currentUser = firebaseAuth.currentUser 
            ?: throw Exception("Devi essere autenticato per poter collegare un indirizzo email.")
        
        val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, password)
        
        return try {
            val result = currentUser.linkWithCredential(credential).await()
            val user = result.user
            if (user != null && !user.isEmailVerified) {
                user.sendEmailVerification().await()
            }
            result
        } catch (e: FirebaseAuthUserCollisionException) {
            throw AccountCollisionException(
                "Funzionalità di Linking Fallita: Questa email è già associata ad un altro profilo Firebase.\n\n" +
                "Ogni profilo cloud può avere una sola email/password. Se vuoi usare quella email, devi disconnetterti e accedere usando le credenziali ad essa associate.",
                e
            )
        }
    }

    suspend fun linkGoogleAccount(idToken: String): AuthResult {
        val currentUser = firebaseAuth.currentUser 
            ?: throw Exception("Devi essere autenticato con Email/Password per poter collegare un account Google.")
        
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        
        return try {
            currentUser.linkWithCredential(credential).await()
        } catch (e: FirebaseAuthUserCollisionException) {
            throw AccountCollisionException(
                "Funzionalità di Linking Fallita: Questo account Google è già registrato come utente a sé stante nell'app.\n\n" +
                "Per usarlo come account principale, effettua direttamente il logout e accedi con 'Google'. " +
                "In alternativa, devi prima eliminare il profilo associato a quell'account Google per poterlo collegare a questo.",
                e
            )
        }
    }

    /**
     * Risolve un nome utente nella sua email corrispondente per l'accesso.
     */
    suspend fun resolveUsernameToEmail(username: String): String? {
        val db = FirebaseFirestore.getInstance()
        val doc = db.collection("usernames").document(username.lowercase()).get().await()
        return if (doc.exists()) doc.getString("email") else null
    }

    /**
     * Recupera lo username corrente per il profilo cloud.
     */
    suspend fun getUsername(uid: String): String? {
        val db = FirebaseFirestore.getInstance()
        val doc = db.collection("users").document(uid).collection("profile").document("data").get().await()
        return if (doc.exists()) doc.getString("username") else null
    }

    /**
     * Imposta uno username univoco per il profilo attualmente connesso.
     * Genera un'eccezione se lo username è già occupato da qualcun altro.
     */
    suspend fun setUsername(username: String) {
        if (username.contains(" ")) throw Exception("Il nome utente non può contenere spazi.")
        val formattedUsername = username.lowercase().trim()
        if (formattedUsername.isEmpty()) throw Exception("Il nome utente non può essere vuoto.")
        
        val currentUser = firebaseAuth.currentUser 
            ?: throw Exception("Devi essere autenticato per impostare un nome utente.")
        val uid = currentUser.uid
        val email = currentUser.email ?: ""
        
        val db = FirebaseFirestore.getInstance()
        
        db.runTransaction { transaction ->
            val userProfileRef = db.collection("users").document(uid).collection("profile").document("data")
            val userProfileSnap = transaction.get(userProfileRef)
            val currentUsername = userProfileSnap.getString("username")
            
            if (currentUsername == formattedUsername) return@runTransaction null
            
            val newUsernameRef = db.collection("usernames").document(formattedUsername)
            val newUsernameSnap = transaction.get(newUsernameRef)
            
            if (newUsernameSnap.exists()) {
                val existingUid = newUsernameSnap.getString("uid")
                if (existingUid != uid) {
                    throw Exception("Nome utente già occupato")
                }
            }
            
            if (currentUsername != null && currentUsername.isNotEmpty() && currentUsername != formattedUsername) {
                val oldUsernameRef = db.collection("usernames").document(currentUsername)
                transaction.delete(oldUsernameRef)
            }
            
            transaction.set(newUsernameRef, mapOf("email" to email, "uid" to uid))
            transaction.set(userProfileRef, mapOf("username" to formattedUsername), SetOptions.merge())
            
            null
        }.await()
    }
}

/**
 * Custom zero-dependency extension function to await the completion of a Google Play Services/Firebase Task.
 * This completely replaces the external 'kotlinx-coroutines-play-services' library, bypassing build issues in Gradle 8+.
 */
suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            continuation.resume(task.result)
        } else {
            continuation.resumeWithException(task.exception ?: RuntimeException("Firebase task failed with empty exception"))
        }
    }
}

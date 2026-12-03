package de.solvex.store.di

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.solvex.store.privacy.PrivacyAcknowledgementRepository
import javax.inject.Singleton

/**
 * Stellt die Ablage für die Kenntnisnahme der Datenschutzerklärung bereit.
 *
 * Firestore wird hereingereicht und **nicht** über `getInstance()` selbst
 * geholt. Der frühere Weg wirkte unabhängiger, war aber ein Wettlauf: Beide
 * Wege liefern dieselbe Instanz, und wer sie zuerst benutzt, startet sie.
 * Kam dieses Modul zuerst an die Reihe, lief Firestore bereits, wenn
 * [FirebaseModule.provideFirebaseFirestore] den Offline-Cache einstellen
 * wollte -- `setFirestoreSettings()` verweigert das nach dem Start und die App
 * stürzte beim Öffnen ab.
 *
 * Der Parameter erzwingt die Reihenfolge: Dagger stellt die eingerichtete
 * Instanz her, bevor dieses Repository entsteht.
 */
@Module
@InstallIn(SingletonComponent::class)
object PrivacyModule {

    @Provides
    @Singleton
    fun providePrivacyAcknowledgementRepository(
        @ApplicationContext context: Context,
        firestore: FirebaseFirestore,
    ): PrivacyAcknowledgementRepository =
        PrivacyAcknowledgementRepository(context, firestore)
}

package de.solvex.store.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import de.solvex.store.data.AndroidDownloadRepository
import de.solvex.store.data.AndroidPackageRepository
import de.solvex.store.data.FirebaseAppRepository
import de.solvex.store.data.FirebaseAuthRepository
import de.solvex.store.data.GoogleWearableRepository
import de.solvex.store.domain.repository.*
import de.solvex.store.service.UpdateNotificationSubscriptions
import de.solvex.store.service.UpdateSubscriptionSync
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAppRepository(
        firebaseAppRepository: FirebaseAppRepository
    ): AppRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        firebaseAuthRepository: FirebaseAuthRepository
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindDownloadRepository(
        androidDownloadRepository: AndroidDownloadRepository
    ): DownloadRepository

    @Binds
    @Singleton
    abstract fun bindPackageRepository(
        androidPackageRepository: AndroidPackageRepository
    ): PackageRepository

    @Binds
    @Singleton
    abstract fun bindWearableRepository(
        googleWearableRepository: GoogleWearableRepository
    ): WearableRepository

    @Binds
    @Singleton
    abstract fun bindUpdateSubscriptionSync(
        updateNotificationSubscriptions: UpdateNotificationSubscriptions
    ): UpdateSubscriptionSync
}

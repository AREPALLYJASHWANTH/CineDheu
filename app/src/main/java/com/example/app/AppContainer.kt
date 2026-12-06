package com.example.app

import android.content.Context
import com.example.R
import com.example.core.database.CineDheuDatabase
import com.example.data.local.PlaybackPreferencesStore
import com.example.data.remote.NetworkModule
import com.example.data.repository.BackupManager
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.UserCloudRepository
import com.example.feature.ai.DheuAiRepository
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val moshi by lazy { NetworkModule.createMoshi() }
    val okHttpClient by lazy { NetworkModule.createOkHttpClient(appContext) }
    val movieLinkBdApi by lazy { NetworkModule.createMovieLinkBdApi(okHttpClient, moshi) }

    val database by lazy { CineDheuDatabase.getInstance(appContext) }
    val preferencesStore by lazy { PlaybackPreferencesStore(appContext) }

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    val userCloudRepository by lazy {
        UserCloudRepository(db = firestore)
    }

    val catalogueRepository by lazy {
        CatalogueRepository(
            api = movieLinkBdApi,
            homeCacheDao = database.homeCacheDao(),
            moshi = moshi
        )
    }

    val downloadRepository by lazy {
        DownloadRepository(
            context = appContext,
            dao = database.downloadRecordDao()
        )
    }

    val backupManager by lazy {
        BackupManager(
            context = appContext,
            userCloudRepository = userCloudRepository,
            preferencesStore = preferencesStore
        )
    }

    val dheuAiRepository by lazy {
        DheuAiRepository(catalogueRepository = catalogueRepository)
    }
}

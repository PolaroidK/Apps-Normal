package de.solvex.store.domain.model

fun List<AppModel>.withoutStoreApp(storePackage: String): List<AppModel> =
    filterNot { it.packageName == storePackage }

fun List<AppModel>.latestStoreApp(storePackage: String): AppModel? =
    filter { it.packageName == storePackage && it.apkUrl.isNotBlank() }
        .maxByOrNull { it.versionCode }

# R8-Regeln für den Release-Build.
#
# Compose, Hilt, Coil und das Firebase SDK liefern ihre eigenen Consumer-Regeln
# mit. Hier steht nur, was R8 aus dem Projektcode allein nicht ableiten kann.

# --- Firestore-Datenmodelle ---
# FirebaseAppRepository ruft toObject(AppModel::class.java) auf. Firestore ordnet
# Dokumentfelder über Reflexion den Feldnamen der Klasse zu. Würde R8 diese Namen
# kürzen, käme jedes Feld leer zurück – ohne Fehlermeldung, der Store wäre
# einfach leer. Die Modellklassen bleiben deshalb vollständig erhalten.
-keep class de.solvex.store.domain.model.** { *; }
-keepclassmembers class de.solvex.store.domain.model.** {
    <init>();
    <fields>;
}

# --- kotlinx.serialization ---
# Die mit @Serializable annotierten Navigationsziele brauchen ihre erzeugten
# Serializer-Klassen.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class de.solvex.store.**$$serializer { *; }
-keepclassmembers class de.solvex.store.** {
    *** Companion;
}
-keepclasseswithmembers class de.solvex.store.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Diagnose ---
# Zeilennummern in Absturzberichten erhalten, Originaldateinamen verbergen.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WorkManager/Room erzeugt diese Datenbank per Reflexion. Der Klassenname wird
# bereits durch Room geschützt, der leere Konstruktor muss zusätzlich bleiben.
-keepclassmembers class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

# PlanSync Proguard-/R8-Regeln für die Smartphone-App
#
# Die Reflexionsregeln für die Firestore-Modelle stehen in
# core/model/consumer-rules.pro und gelten dadurch für :app und :wear
# gemeinsam. Firebase, Play Services, AndroidX und Compose bringen ihre eigenen
# Regeln mit; ein pauschales -keep über ganze Bibliotheken würde den Shrinker
# aushebeln und die APK unnötig aufblähen.

# ViewModels werden von androidx.lifecycle über den parameterlosen Konstruktor
# erzeugt.
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>();
}

# Aufzählungen werden aus gespeicherten Namen wiederhergestellt.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Für generische Typen und Annotationen, auf die Firestore und Compose bauen.
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

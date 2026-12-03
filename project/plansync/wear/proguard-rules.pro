# PlanSync Proguard-/R8-Regeln für die Wear-OS-App
#
# Die Reflexionsregeln für die Firestore-Modelle stehen in
# core/model/consumer-rules.pro. Tile-, Complication- und Datendienste sind im
# Manifest deklariert und bleiben dadurch ohnehin erhalten.

# ViewModels werden von androidx.lifecycle über den parameterlosen Konstruktor
# erzeugt.
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>();
}

# Schichtarten werden aus dem gespeicherten Namen über valueOf() erzeugt.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepattributes Signature
-keepattributes *Annotation*

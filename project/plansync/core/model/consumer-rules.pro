# Regeln, die jede App erbt, die :core-model einbindet.
#
# Firestore erzeugt die Modelle über Reflexion: Es liest die Felder, ruft den
# parameterlosen Konstruktor und wertet die Property-Annotationen aus. Ohne
# diese Regeln kommen aus einem Release-Build leere oder falsch benannte Felder
# zurück, ohne dass etwas abstürzt.
-keep class de.solvex.plansync.data.** { *; }
-keepclassmembers class de.solvex.plansync.data.** {
    <fields>;
    <methods>;
    <init>(...);
}

# ShiftType wird über valueOf() aus dem gespeicherten Namen erzeugt.
-keepclassmembers enum de.solvex.plansync.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Firestore erkennt Feldnamen und Ausnahmen an diesen Annotationen.
-keepattributes Signature
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.Exclude <methods>;
}

# Diagnoseinformationen für lesbare Release-Absturzberichte erhalten.

-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Diese beiden Modelle werden von Firestore über Reflection gelesen. Ihre
# Konstruktoren und Feld-/Getter-Namen sind Teil des gespeicherten Datenformats.
-keep class de.solvex.bellacucina.data.PersonalSyncState { *; }
-keep class de.solvex.bellacucina.data.FavoritSyncItem { *; }

# Firebase liefert seine weiteren Consumer-Regeln selbst. Frühere Keep-Regeln
# für entfernte Klassen wie EinkaufsItem und DatabaseHelper entfallen.

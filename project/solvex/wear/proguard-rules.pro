# R8-Regeln für den Release-Build der Wear-App.
#
# Die Wear-App greift auf keine eigene Klasse über Reflexion zu: Der
# Nachrichtenvertrag besteht aus Konstanten, die Paketliste wird als JSON
# aufgebaut, und die Android-Komponenten stehen im Manifest und bleiben dadurch
# automatisch erhalten. Play Services und Compose liefern ihre eigenen
# Consumer-Regeln mit.

# --- Diagnose ---
# Zeilennummern in Absturzberichten erhalten, Originaldateinamen verbergen.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

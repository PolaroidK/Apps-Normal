# ML Kit (Google-Codescanner) erzeugt seine Komponentenregistrierungen aus den Manifest-Metadaten
# per Reflection über den parameterlosen Konstruktor. Ohne diese Regel entfernt R8 ihn, ML Kit
# fehlen dann Dienste wie SharedPrefManager und „Mit PC koppeln“ stürzt ab.
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}

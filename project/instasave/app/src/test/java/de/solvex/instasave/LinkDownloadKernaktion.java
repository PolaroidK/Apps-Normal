package de.solvex.instasave;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.webkit.WebView;
import android.widget.EditText;
import java.util.Set;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowWebView;
import de.solvex.androidtest.Kernaktion;

/**
 * Kernaktion von InstaSave: Ein Facebook-Reel-Link wird eingefügt und heruntergeladen.
 *
 * Link-Prüfung, Parser-Start, Download-Auftrag und Verlauf laufen über die echten
 * App-Bausteine. Nur die unsichtbare Parser-WebView, die unter Robolectric kein
 * JavaScript ausführt, erhält das Ergebnis, das facebook_public.js für eine
 * künstliche Seite liefert. Es gibt keine Netzwerkanfrage. Die Galerie wird nicht
 * geprüft, weil der Robolectric-DownloadManager nicht alle abgefragten Spalten kennt.
 */
public final class LinkDownloadKernaktion implements Kernaktion {
  private static final String LINK = "https://www.facebook.com/reel/700000000000001/";
  private static final String MEDIA = "https://video.example.fbcdn.net/offline-test.mp4";

  @Override
  public void ausfuehren(Activity app) throws Exception {
    ((EditText) app.findViewById(R.id.instagram_link)).setText(LINK);
    assertTrue("Der Download-Knopf reagiert nicht.",
        app.findViewById(R.id.download_button).performClick());

    warten(() -> parserView(app) != null, "Der Parser startet nicht.");
    WebView parser = parserView(app);
    ShadowWebView web = Shadows.shadowOf(parser);
    web.getWebViewClient().onPageFinished(parser, "https://instasave.invalid/");
    assertTrue("Der Facebook-Parser wurde nicht ausgeführt.",
        web.getLastEvaluatedJavascript().contains("facebook-public"));
    String ergebnis = new JSONObject()
        .put("parseClient", "facebook-public")
        .put("nodes", new org.json.JSONArray().put(new JSONObject()
            .put("itemId", "700000000000001").put("isVideo", true).put("mediaUrl", MEDIA)))
        .toString();
    web.getLastEvaluatedJavascriptCallback().onReceiveValue(JSONObject.quote(ergebnis));

    warten(() -> app.findViewById(R.id.downloads_tab).isSelected(),
        "Nach dem Download-Auftrag erscheint die Downloads-Seite nicht.");
  }

  @Override
  public void pruefen(Activity app) throws Exception {
    assertTrue("Die Downloads-Seite ist nicht ausgewählt.",
        app.findViewById(R.id.downloads_tab).isSelected());
    SharedPreferences verlauf =
        app.getSharedPreferences("instasave-download-history", Context.MODE_PRIVATE);
    Set<String> ids = verlauf.getStringSet("ids", Set.of());
    assertEquals("Der Verlauf muss genau einen eigenen Download-Auftrag enthalten.", 1, ids.size());
    long id = Long.parseLong(ids.iterator().next());
    assertEquals("Die Plattform des Auftrags fehlt im Verlauf.",
        "FACEBOOK", verlauf.getString("platform." + id, ""));
    DownloadManager manager = app.getSystemService(DownloadManager.class);
    assertEquals("Der Auftrag lädt nicht die vom Parser gelieferte Medienadresse.",
        MEDIA, Shadows.shadowOf(Shadows.shadowOf(manager).getRequest(id)).getUri().toString());
  }

  /** Lässt Hintergrundarbeit der App und die Hauptschleife laufen, bis die Bedingung gilt. */
  private static void warten(BooleanSupplier bedingung, String fehler) throws Exception {
    for (int versuch = 0; versuch < 500; versuch++) {
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      if (bedingung.getAsBoolean()) return;
      Thread.sleep(10);
    }
    throw new AssertionError(fehler);
  }

  /** Die Parser-WebView ist nicht Teil der Oberfläche; sie wird nur für den Test ausgelesen. */
  private static WebView parserView(Activity app) {
    try {
      var parserFeld = MainActivity.class.getDeclaredField("parser");
      parserFeld.setAccessible(true);
      Object engine = parserFeld.get(app);
      var viewFeld = engine.getClass().getDeclaredField("view");
      viewFeld.setAccessible(true);
      return (WebView) viewFeld.get(engine);
    } catch (ReflectiveOperationException fehler) {
      throw new AssertionError("Die Parser-WebView ist nicht erreichbar.", fehler);
    }
  }
}

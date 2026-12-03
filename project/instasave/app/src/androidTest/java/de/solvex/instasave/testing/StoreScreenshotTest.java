package de.solvex.instasave.testing;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

/** Native Instrumentierung der wirklichen App; Testmedien und Aufnahmen bleiben im Emulator. */
public final class StoreScreenshotTest extends Instrumentation {
  private Bundle arguments;
  private Activity activity;
  private File output;
  private final List<Long> created = new ArrayList<>();

  @Override
  public void onCreate(Bundle values) {
    super.onCreate(values);
    arguments = values == null ? new Bundle() : values;
    Locale.setDefault(Locale.GERMANY);
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"));
    if (Build.VERSION.SDK_INT >= 33)
      getTargetContext()
          .getSystemService(android.app.LocaleManager.class)
          .setApplicationLocales(LocaleList.forLanguageTags("de-DE"));
    start();
  }

  @Override
  public void onStart() {
    Bundle result = new Bundle();
    try {
      if (Build.VERSION.SDK_INT < 35)
        throw new Exception("Die Instrumentierung benötigt API 35 oder neuer.");
      String qemu;
      try (var descriptor = getUiAutomation().executeShellCommand("getprop ro.kernel.qemu");
          var stream = new FileInputStream(descriptor.getFileDescriptor())) {
        qemu = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
      }
      if (!qemu.equals("1"))
        throw new Exception("Ausschließlich ein isolierter Emulator ist erlaubt.");
      boolean capture = !"release-smoke".equals(arguments.getString("mode"));
      if (!capture) ParserBridgeFixture.install();
      String expected = capture ? "de.solvex.instasave.screenshots" : "de.solvex.instasave";
      if (!getTargetContext().getPackageName().equals(expected))
        throw new Exception("Unerwartete Ziel-App");
      output = new File(getTargetContext().getExternalFilesDir(null), "store-capture");
      if (!output.exists() && !output.mkdirs()) throw new Exception("Aufnahmeordner fehlt");
      seed();
      Intent intent =
          new Intent(Intent.ACTION_MAIN)
              .setClassName(expected, "de.solvex.instasave.MainActivity")
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
      activity = startActivitySync(intent);
      waitForIdleSync();
      SystemClock.sleep(1800);
      if (capture) capture("01_start.webp");
      click("downloads_tab");
      await(
          () -> {
            GridView grid = (GridView) find("download_grid");
            return grid != null && grid.getCount() == 4 && grid.getChildCount() > 1;
          },
          "Die vier Testdownloads fehlen.");
      SystemClock.sleep(1800);
      if (capture) capture("02_downloads.webp");
      main(() -> ((GridView) find("download_grid")).getChildAt(1).performClick());
      await(
          () -> {
            VideoView video = video(activity.getWindow().getDecorView());
            return video != null && video.isPlaying() && video.getCurrentPosition() >= 1000;
          },
          "Das echte Video wird nicht wiedergegeben.");
      click("player_toggle");
      if (capture) capture("03_player.webp");
      SeekBar seek = (SeekBar) read(() -> find("player_seek"));
      int[] coordinates = new int[2];
      main(() -> seek.getLocationOnScreen(coordinates));
      float x = coordinates[0] + seek.getWidth() * .55f;
      float y = coordinates[1] + seek.getHeight() * .5f;
      long now = SystemClock.uptimeMillis();
      sendPointerSync(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0));
      sendPointerSync(MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x, y, 0));
      click("player_toggle");
      await(
          () -> {
            VideoView video = video(activity.getWindow().getDecorView());
            return video != null && video.isPlaying() && video.getCurrentPosition() > 2500;
          },
          "Fortsetzen nach dem Suchen ist fehlgeschlagen.");
      click("media_viewer_close");
      main(() -> ((GridView) find("download_grid")).getChildAt(3).performClick());
      await(
          () -> {
            VideoView video = video(activity.getWindow().getDecorView());
            return video != null
                && video.isPlaying()
                && video.getCurrentPosition() >= 500
                && video.getWidth() > video.getHeight();
          },
          "Das Querformat-Video wird nicht korrekt wiedergegeben.");
      click("media_viewer_close");
      main(() -> ((GridView) find("download_grid")).getChildAt(0).performClick());
      SystemClock.sleep(1200);
      if (capture) capture("04_foto.webp");
      click("media_viewer_close");
      click("home_tab");
      if (!read(() -> find("instagram_link").isShown()))
        throw new Exception("Navigation zur Startseite fehlgeschlagen");
      if (!capture) {
        main(() -> ((EditText) find("instagram_link")).setText(ParserBridgeFixture.LINK));
        click("download_button");
        await(
            () -> {
              int resource =
                  getTargetContext()
                      .getResources()
                      .getIdentifier("no_media", "string", getTargetContext().getPackageName());
              return ParserBridgeFixture.requests.get() > 0
                  && containsText(
                      activity.getWindow().getDecorView(), getTargetContext().getString(resource))
                  && find("download_button").isEnabled();
            },
            "Die optimierte WebView-Brücke beantwortet die Offline-Anfrage nicht.");
      }
      result.putString("store_status", "passed");
      result.putString(
          "store_checks",
          "Start, Galerie, lokales H.264, Pause, Suchen, Fortsetzen, Foto, Navigation");
      result.putString("store_output", output.getAbsolutePath());
      if (activity != null) main(() -> activity.finish());
      finish(Activity.RESULT_OK, result);
    } catch (Throwable failure) {
      result.putString("store_status", "failed");
      result.putString("store_error", failure.toString());
      android.util.Log.e("InstaSaveStoreTest", "Prüfung fehlgeschlagen", failure);
      if (activity != null) main(() -> activity.finish());
      finish(Activity.RESULT_CANCELED, result);
    }
  }

  @SuppressWarnings("deprecation")
  private void seed() throws Exception {
    Context context = getTargetContext();
    DownloadManager manager = context.getSystemService(DownloadManager.class);
    var prefs = context.getSharedPreferences("instasave-download-history", Context.MODE_PRIVATE);
    for (String old : prefs.getStringSet("ids", Set.of())) manager.remove(Long.parseLong(old));
    File directory = new File(context.getExternalFilesDir(null), "synthetic-media");
    if (!directory.exists() && !directory.mkdirs()) throw new Exception("Medienordner fehlt");
    File video = new File(directory, "abendlicht.mp4");
    File photo = new File(directory, "see.png");
    File botanical = new File(directory, "garten.png");
    SyntheticMedia.video(video, true);
    SyntheticMedia.photo(photo, false);
    SyntheticMedia.photo(botanical, true);
    File facebook = new File(directory, "abendlicht_fb.mp4");
    SyntheticMedia.video(facebook, false);
    File[] files = {video, photo, facebook, botanical};
    String[] platforms = {"INSTAGRAM", "INSTAGRAM", "FACEBOOK", "INSTAGRAM"};
    var edit = prefs.edit().clear();
    Set<String> ids = new HashSet<>();
    for (int i = 0; i < files.length; i++) {
      boolean movie = files[i].getName().endsWith(".mp4");
      long id =
          manager.addCompletedDownload(
              movie ? "Video" : "Foto",
              "InstaSave",
              false,
              movie ? "video/mp4" : "image/png",
              files[i].getAbsolutePath(),
              files[i].length(),
              true);
      created.add(id);
      ids.add(Long.toString(id));
      edit.putString("platform." + id, platforms[i]);
    }
    if (!edit.putStringSet("ids", ids).commit())
      throw new Exception("Testverlauf nicht gespeichert");
  }

  private View find(String name) {
    int id =
        getTargetContext()
            .getResources()
            .getIdentifier(name, "id", getTargetContext().getPackageName());
    return activity.findViewById(id);
  }

  private void click(String name) {
    main(() -> {
      View view = find(name);
      if (view == null || !view.isShown() || !view.performClick())
        throw new IllegalStateException("Bedienelement fehlt: " + name);
    });
    waitForIdleSync();
  }

  private VideoView video(View root) {
    if (root instanceof VideoView v) return v;
    if (root instanceof ViewGroup group)
      for (int i = 0; i < group.getChildCount(); i++) {
        VideoView found = video(group.getChildAt(i));
        if (found != null) return found;
      }
    return null;
  }

  private boolean containsText(View root, String text) {
    if (root instanceof TextView label && label.getText().toString().equals(text)) return true;
    if (root instanceof ViewGroup group)
      for (int i = 0; i < group.getChildCount(); i++)
        if (containsText(group.getChildAt(i), text)) return true;
    return false;
  }

  private void main(Runnable work) {
    runOnMainSync(work);
  }

  private <T> T read(java.util.function.Supplier<T> value) {
    AtomicReference<T> result = new AtomicReference<>();
    main(() -> result.set(value.get()));
    return result.get();
  }

  private void await(BooleanSupplier condition, String message) throws Exception {
    long deadline = SystemClock.elapsedRealtime() + 20000;
    while (!read(condition::getAsBoolean)) {
      if (SystemClock.elapsedRealtime() >= deadline) throw new Exception(message);
      SystemClock.sleep(100);
    }
  }

  private void capture(String name) throws Exception {
    SystemClock.sleep(400);
    Bitmap image = getUiAutomation().takeScreenshot();
    if (image == null || image.getWidth() < 720)
      throw new Exception("Screenshot fehlt oder ist zu klein");
    try (var stream = new FileOutputStream(new File(output, name))) {
      if (!image.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, stream))
        throw new Exception("WEBP fehlgeschlagen");
    } finally {
      image.recycle();
    }
  }
}

package de.solvex.instasave;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import de.solvex.instasave.download.DownloadRepository;
import de.solvex.instasave.parse.MediaItem;
import de.solvex.instasave.parse.ParserEngine;
import de.solvex.instasave.parse.UrlPolicy;
import de.solvex.instasave.ui.AppShell;
import de.solvex.instasave.ui.DownloadsScreen;
import de.solvex.instasave.ui.HomeScreen;
import java.util.List;

/** Navigation und Koordination; Darstellung, Parser und Speicherung bleiben getrennt. */
public final class MainActivity extends Activity implements DownloadsScreen.Actions {
  private final Handler handler = new Handler(Looper.getMainLooper());
  private DownloadRepository downloads;
  private ParserEngine parser;
  private HomeScreen home;
  private DownloadsScreen history;
  private AppShell shell;
  private int selected;
  private boolean alive;
  private android.window.OnBackInvokedCallback backCallback;
  private final Runnable refresh =
      new Runnable() {
        public void run() {
          if (!alive) return;
          if (selected == 1)
            downloads.list(
                entries -> {
                  if (alive) history.render(entries);
                },
                () -> {});
          handler.postDelayed(this, 1500);
        }
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    alive = true;
    downloads = new DownloadRepository(this);
    parser = new ParserEngine(this);
    home =
        new HomeScreen(
            this,
            this::startDownload,
            () -> {
              parser.cancel();
              home.busy(false, getString(R.string.cancelled));
            });
    history = new DownloadsScreen(this, this);
    shell = new AppShell(this, home.view, history.view, this::select);
    setContentView(shell.view);
    shell.view.requestApplyInsets();
    if (state != null) home.setLink(state.getString("link", ""));
    select(state == null ? 0 : state.getInt("tab", 0));
    accept(getIntent());
    if (android.os.Build.VERSION.SDK_INT >= 33) {
      backCallback =
          () -> {
            if (selected != 1 || !history.back()) finish();
          };
      getOnBackInvokedDispatcher()
          .registerOnBackInvokedCallback(
              android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
    }
  }

  private void select(int page) {
    if (page != 1) history.pause();
    selected = page;
    shell.select(page);
    if (page == 1)
      downloads.list(
          entries -> {
            if (alive) history.render(entries);
          },
          () -> toast(R.string.history_error));
  }

  private void accept(Intent intent) {
    if (Intent.ACTION_SEND.equals(intent.getAction())) {
      String text = intent.getStringExtra(Intent.EXTRA_TEXT);
      if (text != null) {
        home.setLink(text);
        select(0);
      }
    }
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    accept(intent);
  }

  private void startDownload(String input) {
    final String link;
    try {
      link = UrlPolicy.mediaLink(input);
    } catch (RuntimeException error) {
      home.message(getString(R.string.invalid_link));
      return;
    }
    getSystemService(InputMethodManager.class)
        .hideSoftInputFromWindow(home.view.getWindowToken(), 0);
    home.busy(true, getString(R.string.working));
    parser.start(
        link,
        new ParserEngine.Callback() {
          public void failed() {
            if (alive) home.busy(false, getString(R.string.no_media));
          }

          public void complete(List<MediaItem> media) {
            downloads.enqueue(
                media,
                count -> {
                  if (!alive) return;
                  home.busy(
                      false,
                      count > 0
                          ? getResources().getQuantityString(R.plurals.queued, count, count)
                          : getString(R.string.download_error));
                  if (count > 0) select(1);
                });
          }
        });
  }

  @Override
  public void open(long id) {
    downloads.access(
        id,
        file -> {
          if (!alive) return;
          if (file == null) {
            toast(R.string.file_missing);
            select(1);
            return;
          }
          try {
            Intent intent =
                new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(file.uri(), file.mime())
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setClipData(android.content.ClipData.newRawUri("InstaSave", file.uri()));
            startActivity(intent);
          } catch (android.content.ActivityNotFoundException | SecurityException error) {
            toast(R.string.no_viewer);
          }
        });
  }

  @Override
  public void share(long id) {
    downloads.access(
        id,
        file -> {
          if (!alive) return;
          if (file == null) {
            toast(R.string.file_missing);
            select(1);
            return;
          }
          Intent intent =
              new Intent(Intent.ACTION_SEND)
                  .setType(file.mime())
                  .putExtra(Intent.EXTRA_STREAM, file.uri())
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
          intent.setClipData(android.content.ClipData.newRawUri("InstaSave", file.uri()));
          try {
            startActivity(Intent.createChooser(intent, getString(R.string.share)));
          } catch (android.content.ActivityNotFoundException | SecurityException error) {
            toast(R.string.no_viewer);
          }
        });
  }

  @Override
  public void remove(long id) {
    history.pause();
    new AlertDialog.Builder(this)
        .setTitle(R.string.remove_title)
        .setMessage(R.string.remove_message)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(
            R.string.remove,
            (dialog, which) ->
                downloads.remove(
                    id,
                    () -> {
                      if (alive) select(1);
                    }))
        .show();
  }

  private void toast(int message) {
    if (alive) Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
  }

  @Override
  public boolean onKeyUp(int keyCode, android.view.KeyEvent event) {
    // Ausschließlich Android 12L: Ab Android 13 übernimmt der OnBackInvokedCallback.
    if (android.os.Build.VERSION.SDK_INT < 33
        && keyCode == android.view.KeyEvent.KEYCODE_BACK
        && event.isTracking()
        && !event.isCanceled()
        && selected == 1
        && history.back()) return true;
    return super.onKeyUp(keyCode, event);
  }

  @Override
  protected void onResume() {
    super.onResume();
    handler.post(refresh);
  }

  @Override
  protected void onPause() {
    super.onPause();
    handler.removeCallbacks(refresh);
    history.pause();
  }

  @Override
  protected void onSaveInstanceState(Bundle state) {
    state.putString("link", home.getLink());
    state.putInt("tab", selected);
    super.onSaveInstanceState(state);
  }

  @Override
  protected void onDestroy() {
    alive = false;
    if (android.os.Build.VERSION.SDK_INT >= 33 && backCallback != null)
      getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
    handler.removeCallbacks(refresh);
    parser.close();
    history.close();
    downloads.close();
    super.onDestroy();
  }
}

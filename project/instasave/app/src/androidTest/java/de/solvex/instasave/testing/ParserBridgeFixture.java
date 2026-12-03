package de.solvex.instasave.testing;

import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ersetzt HTTP ausschließlich im Instrumentierungsprozess; keine Änderung am Release-Netzwerkcode.
 */
final class ParserBridgeFixture {
  static final AtomicInteger requests = new AtomicInteger();
  static final String LINK = "https://www.facebook.com/reel/700000000000001/";

  static void install() {
    URL.setURLStreamHandlerFactory(protocol -> {
      if (!protocol.equals("https")) return null;
      return new URLStreamHandler() {
        @Override
        protected URLConnection openConnection(URL url) throws java.io.IOException {
          if (!url.getHost().equals("www.facebook.com"))
            throw new java.io.IOException("Unerwarteter Host im Offline-Test");
          requests.incrementAndGet();
          return new HttpURLConnection(url) {
            @Override
            public void connect() {}

            @Override
            public void disconnect() {}

            @Override
            public boolean usingProxy() {
              return false;
            }

            @Override
            public int getResponseCode() {
              return 200;
            }

            @Override
            public Map<String, List<String>> getHeaderFields() {
              return Map.of("Content-Type", List.of("text/html; charset=UTF-8"));
            }

            @Override
            public java.io.InputStream getInputStream() {
              return new ByteArrayInputStream(
                  "<!doctype html><html><head><title>Offline-Fixture</title></head><body></body></html>"
                      .getBytes(StandardCharsets.UTF_8));
            }
          };
        }
      };
    });
  }
}

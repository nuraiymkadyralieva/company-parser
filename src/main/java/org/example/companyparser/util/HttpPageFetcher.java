package org.example.companyparser.util;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class HttpPageFetcher {

    private static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36";
    private static final int MAX_ATTEMPTS = 5;
    private static final long RETRY_DELAY_MS = 2500;

    private final HttpClient httpClient;
    private final Duration timeout;

    public HttpPageFetcher(Duration timeout) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        this.timeout = timeout;
    }

    public String fetch(String url) throws IOException, InterruptedException {
        IOException lastIoException = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(timeout)
                        .header("User-Agent", DEFAULT_USER_AGENT)
                        .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                int statusCode = response.statusCode();
                if (statusCode >= 400) {
                    throw new IOException("HTTP " + statusCode + " for " + url);
                }

                return response.body();
            } catch (IOException exception) {
                lastIoException = exception;
                if (attempt == MAX_ATTEMPTS) {
                    break;
                }
                Thread.sleep(RETRY_DELAY_MS);
            }
        }

        throw lastIoException == null
                ? new IOException("Failed to load " + url)
                : lastIoException;
    }
}

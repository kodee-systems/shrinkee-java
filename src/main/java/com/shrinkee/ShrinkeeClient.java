package com.shrinkee;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Client for {@code https://api.shrinkee.com}. One image per request; {@link #processMany} runs many that way.
 *
 * <p>The client is immutable and safe to share between threads. Every call has a blocking form and a
 * {@code ...Async} form that returns a {@link CompletableFuture}; cancelling the future cancels the request, and
 * so does interrupting a thread that waits in a blocking call.
 *
 * <p>{@code maxRetries} is the number of extra attempts after the first. When it is not set, a single call
 * retries twice and {@code processMany} retries five times. Retries cover HTTP 429, HTTP 503 and network errors,
 * and reuse the same {@code Idempotency-Key}. A {@code Retry-After} value on 429 or 503 is the delay.
 */
public final class ShrinkeeClient {
    /** The version of this SDK. */
    public static final String VERSION = "1.0.1";
    /** The address of the API. */
    public static final String DEFAULT_BASE_URL = "https://api.shrinkee.com";

    private final Transport transport;
    private final int maxRetries;
    private final int manyRetries;

    private ShrinkeeClient(Builder b) {
        if (b.maxRetries == null) {
            this.maxRetries = 2;
            this.manyRetries = 5;
        } else {
            if (b.maxRetries < 0) {
                throw new IllegalArgumentException("maxRetries must be an integer >= 0");
            }
            this.maxRetries = b.maxRetries;
            this.manyRetries = b.maxRetries;
        }
        String key = b.apiKey == null ? "" : b.apiKey.trim();
        String baseUrl = b.baseUrl == null || b.baseUrl.isEmpty() ? DEFAULT_BASE_URL : b.baseUrl;
        HttpClient http = b.httpClient != null
                ? b.httpClient
                : HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
        this.transport = new Transport(key, baseUrl.replaceAll("/+$", ""), b.timeout, http);
    }

    /**
     * A new builder.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * A client for the default API address.
     *
     * @param apiKey your API key
     * @return the client
     */
    public static ShrinkeeClient create(String apiKey) {
        return builder().apiKey(apiKey).build();
    }

    /** The key is never part of the text form. */
    @Override
    public String toString() {
        return "ShrinkeeClient{baseUrl=" + transport.baseUrl + ", maxRetries=" + maxRetries + "}";
    }

    /** Builds a {@link ShrinkeeClient}. */
    public static final class Builder {
        private Builder() {
        }

        private String apiKey;
        private String baseUrl = DEFAULT_BASE_URL;
        private Integer maxRetries;
        private Duration timeout = Duration.ofSeconds(60);
        private HttpClient httpClient;

        /**
         * The API key. It is sent as {@code Authorization: Bearer} and is never part of any text form.
         *
         * @param apiKey your API key
         * @return this builder
         */
        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        /**
         * The address of the API, with or without a trailing slash.
         *
         * @param baseUrl the address
         * @return this builder
         */
        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /**
         * Extra attempts after the first. Default: 2 for one call, 5 inside {@code processMany}.
         *
         * @param maxRetries zero or more
         * @return this builder
         */
        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        /**
         * Time for one request, upload and download included. Default 60 seconds.
         *
         * @param timeout the time
         * @return this builder
         */
        public Builder timeout(Duration timeout) {
            this.timeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        /**
         * Your own {@link HttpClient}, for a proxy, a certificate store or a shared connection pool.
         *
         * @param httpClient the client
         * @return this builder
         */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        /**
         * Builds the client.
         *
         * @return the client
         */
        public ShrinkeeClient build() {
            return new ShrinkeeClient(this);
        }
    }

    /**
     * Optimize a file with no options. {@code POST /v1/process}.
     *
     * @param file the file
     * @return the image
     */
    public ImageResult process(Path file) {
        return process(Input.path(file), ProcessOptions.none());
    }

    /**
     * Optimize or convert one image. {@code POST /v1/process}.
     *
     * @param file the image
     * @param options the options
     * @return the image
     */
    public ImageResult process(Input file, ProcessOptions options) {
        return await(processAsync(file, options));
    }

    /**
     * Optimize or convert one image without blocking. {@code POST /v1/process}.
     *
     * @param file the image
     * @param options the options
     * @return a future of the image; cancel it to cancel the request
     */
    public CompletableFuture<ImageResult> processAsync(Input file, ProcessOptions options) {
        return optimizeCall("/v1/process", file, options);
    }

    /**
     * Optimize a file with no options. {@code POST /v1/optimize}.
     *
     * @param file the file
     * @return the image
     */
    public ImageResult optimize(Path file) {
        return optimize(Input.path(file), ProcessOptions.none());
    }

    /**
     * Optimize or convert one image. {@code POST /v1/optimize}.
     *
     * @param file the image
     * @param options the options
     * @return the image
     */
    public ImageResult optimize(Input file, ProcessOptions options) {
        return await(optimizeAsync(file, options));
    }

    /**
     * Same as {@link #processAsync} on {@code POST /v1/optimize}.
     *
     * @param file the image
     * @param options the options
     * @return a future of the image; cancel it to cancel the request
     */
    public CompletableFuture<ImageResult> optimizeAsync(Input file, ProcessOptions options) {
        return optimizeCall("/v1/optimize", file, options);
    }

    /**
     * Resize one image. {@code POST /v1/resize}. The image is never enlarged.
     *
     * @param file the image
     * @param options the size and the other options
     * @return the image
     */
    public ImageResult resize(Input file, ResizeOptions options) {
        return await(resizeAsync(file, options));
    }

    /**
     * Resize one image without blocking. {@code POST /v1/resize}.
     *
     * @param file the image
     * @param options the size and the other options
     * @return a future of the image; cancel it to cancel the request
     */
    public CompletableFuture<ImageResult> resizeAsync(Input file, ResizeOptions options) {
        try {
            return send("/v1/resize", file, Fields.resize(options), options.idempotencyKey, maxRetries, false);
        } catch (ShrinkeeApiException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private CompletableFuture<ImageResult> optimizeCall(String path, Input file, ProcessOptions options) {
        try {
            return send(path, file, Fields.optimize(options), options.idempotencyKey, maxRetries, false);
        } catch (ShrinkeeApiException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * {@code GET /v1/whoami}. It is not retried.
     *
     * @return the identity of the key
     */
    public Whoami whoami() {
        return await(whoamiAsync());
    }

    /**
     * {@code GET /v1/whoami} without blocking. It is not retried.
     *
     * @return a future of the identity of the key
     */
    public CompletableFuture<Whoami> whoamiAsync() {
        try {
            transport.requireKey();
        } catch (ShrinkeeApiException e) {
            return CompletableFuture.failedFuture(e);
        }
        CompletableFuture<HttpResponse<byte[]>> sent = transport.send(transport.get("/v1/whoami"));
        CompletableFuture<Whoami> who = sent.handle((response, failure) -> {
            if (failure != null) {
                throw Failures.network(failure);
            }
            if (response.statusCode() != 200) {
                throw Answers.error(response);
            }
            return Answers.whoami(response);
        });
        who.whenComplete((value, failure) -> {
            if (who.isCancelled()) {
                sent.cancel(true);
            }
        });
        return who;
    }

    /**
     * Optimize or resize many images, one request per image, up to {@code concurrency} at a time.
     *
     * <p>Inputs are pulled only when a slot is free, and a slot frees when you take a result, so a slow reader
     * slows the run instead of filling memory. Results arrive in completion order. A file larger than 50 MiB
     * fails before any request. 401, 402, 403 and DAILY_CAP_REACHED stop scheduling; inputs that were not started
     * come back as ABORTED_AFTER_FATAL. Close the stream to stop early.
     *
     * @param inputs the images, read one at a time
     * @param options what to do with each image and how many run at once
     * @return the results
     */
    public ManyStream processMany(Iterator<ManyInput> inputs, ManyOptions options) {
        Map<String, String> fields;
        String path;
        if (options.resize) {
            path = "/v1/resize";
            fields = Fields.resize(options.resizeOptions);
        } else {
            path = "/v1/optimize";
            fields = Fields.optimize(options.process);
        }
        transport.requireKey();
        return new ManyStream(this, inputs, path, fields, options.concurrency);
    }

    /**
     * Files, with the path as the id.
     *
     * @param paths the files
     * @param options what to do with each file and how many run at once
     * @return the results
     */
    public ManyStream processMany(Iterable<Path> paths, ManyOptions options) {
        Iterator<Path> source = paths.iterator();
        return processMany(new Iterator<ManyInput>() {
            @Override
            public boolean hasNext() {
                return source.hasNext();
            }

            @Override
            public ManyInput next() {
                return ManyInput.of(source.next());
            }
        }, options);
    }

    CompletableFuture<ImageResult> postForMany(String path, Input file, Map<String, String> fields) {
        return send(path, file, fields, null, manyRetries, true);
    }

    private CompletableFuture<ImageResult> send(
            String path, Input file, Map<String, String> fields, String explicitKey, int retries, boolean limited) {
        transport.requireKey();
        String key = Transport.idempotencyKey(explicitKey);
        Upload upload = Upload.read(file, limited);
        Multipart body = Multipart.of(fields, upload.filename, upload.data);
        return Call.start(transport, transport.post(path, body, key), retries);
    }

    /** Interrupting the waiting thread cancels the request. */
    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            CancellationException cancelled = new CancellationException("The waiting thread was interrupted");
            cancelled.initCause(e);
            throw cancelled;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof ShrinkeeApiException) {
                throw (ShrinkeeApiException) e.getCause();
            }
            throw new CompletionException(e.getCause());
        }
    }
}

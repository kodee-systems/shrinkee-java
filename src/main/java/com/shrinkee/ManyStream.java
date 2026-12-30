package com.shrinkee;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The results of {@link ShrinkeeClient#processMany}, one per input, in completion order.
 *
 * <p>It is an {@link Iterator} and an {@link Iterable} that can be read once. {@link #hasNext()} and
 * {@link #next()} wait for the next result. Use it in a try-with-resources block: closing it stops scheduling
 * and cancels the requests that are running. It is safe to read from one thread at a time.
 */
public final class ManyStream implements Iterator<ManyResult>, Iterable<ManyResult>, AutoCloseable {
    private static final ManyResult DONE = new ManyResult("", null, null);

    private final Thread scheduler;
    private final ShrinkeeClient client;
    private final Iterator<ManyInput> source;
    private final String path;
    private final Map<String, String> fields;
    private final Semaphore slots;
    private final LinkedBlockingQueue<ManyResult> queue = new LinkedBlockingQueue<>();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicInteger outstanding = new AtomicInteger();
    private final AtomicBoolean scheduled = new AtomicBoolean();
    private final Set<CompletableFuture<?>> inflight = ConcurrentHashMap.newKeySet();
    private volatile ShrinkeeApiException fatal;
    private ManyResult buffered;
    private boolean finished;
    private boolean iterated;

    ManyStream(
            ShrinkeeClient client,
            Iterator<ManyInput> source,
            String path,
            Map<String, String> fields,
            int concurrency) {
        this.client = client;
        this.source = source;
        this.path = path;
        this.fields = fields;
        this.slots = new Semaphore(concurrency);
        this.scheduler = new Thread(this::schedule, "shrinkee-many");
        scheduler.setDaemon(true);
        scheduler.start();
    }

    @Override
    public Iterator<ManyResult> iterator() {
        if (iterated) {
            throw new IllegalStateException("A ManyStream can be read once");
        }
        iterated = true;
        return this;
    }

    @Override
    public boolean hasNext() {
        if (buffered != null) {
            return true;
        }
        if (finished) {
            return false;
        }
        try {
            ManyResult next = queue.take();
            if (next == DONE) {
                finished = true;
                return false;
            }
            buffered = next;
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            close();
            finished = true;
            return false;
        }
    }

    @Override
    public ManyResult next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        ManyResult out = buffered;
        buffered = null;
        slots.release();
        return out;
    }

    /** Stops scheduling and cancels the requests that are running. */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        for (CompletableFuture<?> future : inflight) {
            future.cancel(true);
        }
        slots.release(Limits.MAX_CONCURRENCY * 2);
        if (Thread.currentThread() != scheduler) {
            try {
                scheduler.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        for (CompletableFuture<?> future : inflight) {
            future.cancel(true);
        }
        if (source instanceof AutoCloseable) {
            try {
                ((AutoCloseable) source).close();
            } catch (Exception ignored) {
                // Closing the source is a courtesy.
            }
        }
        queue.offer(DONE);
    }

    private void schedule() {
        int index = 0;
        try {
            while (!closed.get() && source.hasNext() && fatal == null) {
                slots.acquire();
                if (closed.get()) {
                    return;
                }
                if (fatal != null) {
                    slots.release();
                    break;
                }
                ManyInput item = source.next();
                index++;
                start(item);
            }
            while (!closed.get() && source.hasNext()) {
                slots.acquire();
                if (closed.get()) {
                    return;
                }
                ManyInput item = source.next();
                queue.offer(new ManyResult(item.id(), null, aborted(fatal)));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            ShrinkeeApiException error = new ShrinkeeApiException(
                    String.valueOf(e.getMessage()), "PROCESSING_FAILED", 0, null, null, null, e);
            queue.offer(new ManyResult("#" + index, null, error));
        } finally {
            scheduled.set(true);
            finishIfIdle();
        }
    }

    private void start(ManyInput item) {
        if (closed.get()) {
            return;
        }
        outstanding.incrementAndGet();
        CompletableFuture<ImageResult> started;
        try {
            started = client.postForMany(path, item.input(), fields);
        } catch (RuntimeException e) {
            started = CompletableFuture.failedFuture(e);
        }
        final CompletableFuture<ImageResult> call = started;
        inflight.add(call);
        call.whenComplete((result, failure) -> {
            inflight.remove(call);
            if (!closed.get()) {
                if (failure == null) {
                    queue.offer(new ManyResult(item.id(), result, null));
                } else {
                    ShrinkeeApiException error = toError(failure);
                    if (isFatal(error) && fatal == null) {
                        fatal = error;
                    }
                    queue.offer(new ManyResult(item.id(), null, error));
                }
            }
            outstanding.decrementAndGet();
            finishIfIdle();
        });
    }

    private void finishIfIdle() {
        if (scheduled.get() && outstanding.get() == 0 && !closed.get()) {
            queue.offer(DONE);
        }
    }

    private static ShrinkeeApiException toError(Throwable failure) {
        Throwable cause = Failures.unwrap(failure);
        if (cause instanceof ShrinkeeApiException) {
            return (ShrinkeeApiException) cause;
        }
        String message = cause.getMessage() == null || cause.getMessage().isEmpty()
                ? "Image processing failed"
                : cause.getMessage();
        return new ShrinkeeApiException(message, "PROCESSING_FAILED", 0, null, null, null, cause);
    }

    static boolean isFatal(ShrinkeeApiException error) {
        if ("ABORTED_AFTER_FATAL".equals(error.getCode())) {
            return false;
        }
        int status = error.getStatus();
        return status == 401 || status == 402 || status == 403 || "DAILY_CAP_REACHED".equals(error.getCode());
    }

    private static ShrinkeeApiException aborted(ShrinkeeApiException fatal) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("code", fatal.getCode());
        details.put("message", fatal.getMessage());
        details.put("status", (long) fatal.getStatus());
        details.put("details", fatal.getDetails());
        details.put("requestId", fatal.getRequestId().orElse(null));
        return new ShrinkeeApiException(
                "Stopped after a fatal error", "ABORTED_AFTER_FATAL", fatal.getStatus(), details, null, null, null);
    }
}

package com.shrinkee;

import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/**
 * Reads an answer into bytes and can stop in the middle of it. {@code HttpRequest.timeout} ends with the headers,
 * and on Java 11 cancelling the future does not stop the body either.
 */
final class AbortableBody implements HttpResponse.BodyHandler<byte[]> {
    private Flow.Subscription subscription;
    private boolean aborted;

    synchronized void abort() {
        aborted = true;
        if (subscription != null) {
            subscription.cancel();
        }
    }

    private synchronized boolean keep(Flow.Subscription opened) {
        subscription = opened;
        return !aborted;
    }

    @Override
    public HttpResponse.BodySubscriber<byte[]> apply(HttpResponse.ResponseInfo info) {
        HttpResponse.BodySubscriber<byte[]> bytes = HttpResponse.BodySubscribers.ofByteArray();
        return new HttpResponse.BodySubscriber<byte[]>() {
            @Override
            public CompletionStage<byte[]> getBody() {
                return bytes.getBody();
            }

            @Override
            public void onSubscribe(Flow.Subscription opened) {
                if (keep(opened)) {
                    bytes.onSubscribe(opened);
                } else {
                    opened.cancel();
                }
            }

            @Override
            public void onNext(List<ByteBuffer> item) {
                bytes.onNext(item);
            }

            @Override
            public void onError(Throwable failure) {
                bytes.onError(failure);
            }

            @Override
            public void onComplete() {
                bytes.onComplete();
            }
        };
    }
}

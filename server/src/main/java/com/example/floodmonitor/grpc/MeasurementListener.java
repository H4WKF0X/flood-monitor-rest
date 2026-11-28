package com.example.floodmonitor.grpc;

import com.example.floodmonitor.grpc.mapper.MeasurementMapper;
import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.WarningLevel;
import com.example.floodmonitor.service.MeasurementPublisher;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public class MeasurementListener implements Consumer<Measurement> {
    private final ServerCallStreamObserver<com.example.floodmonitor.grpc.v1.Measurement> responseObserver;
    private final WarningLevel warningLevelFilter;
    private final MeasurementPublisher measurementPublisher;
    private final String stationId;

    private final Queue<Measurement> queue;
    private final AtomicBoolean closed;

    public MeasurementListener(StreamObserver<com.example.floodmonitor.grpc.v1.Measurement> responseObserver, WarningLevel warningLevelFilter,
                               MeasurementPublisher measurementPublisher, String stationId) {
        this.responseObserver = (ServerCallStreamObserver<com.example.floodmonitor.grpc.v1.Measurement>) responseObserver;
        this.warningLevelFilter = warningLevelFilter;
        this.measurementPublisher = measurementPublisher;
        this.stationId = stationId;

        queue = new ArrayBlockingQueue<>(100);
        closed = new AtomicBoolean(false);
    }

    @Override
    public void accept(Measurement measurement) {
        if (closed.get()) { return; }

        boolean added = queue.offer(measurement);
        if (!added) {
            close();
        }

        drain();
    }

    private synchronized void drain() {
        while (responseObserver.isReady() && !queue.isEmpty()) {
            Measurement measurement = queue.poll();
            if (measurement.warningLevel() == warningLevelFilter || warningLevelFilter == null) {
                responseObserver.onNext(MeasurementMapper.toProto(measurement));
            }
        }
    }

    public void start() {
        this.responseObserver.setOnReadyHandler(this::drain);
        this.responseObserver.setOnCancelHandler(this::markClosed);
        measurementPublisher.subscribe(stationId, this);
    }

    private synchronized void close() {
        boolean closed = markClosed();
        if (closed) responseObserver.onError(Status.RESOURCE_EXHAUSTED.asRuntimeException());
    }

    private boolean markClosed() {
        boolean toClose = closed.compareAndSet(false, true);
        if (toClose) {
            measurementPublisher.unsubscribe(stationId, this);
        }

        return toClose;
    }
}

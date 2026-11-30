package com.example.floodmonitor.grpc;

import com.example.floodmonitor.grpc.mapper.MeasurementMapper;
import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.WarningLevel;
import com.example.floodmonitor.service.MeasurementPublisher;
import com.example.floodmonitor.service.MeasurementListener;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public class GrpcMeasurementListener implements MeasurementListener {
    private final ServerCallStreamObserver<com.example.floodmonitor.grpc.v1.Measurement> responseObserver;
    private final WarningLevel warningLevelFilter;
    private final MeasurementPublisher measurementPublisher;
    private final String stationId;
    private final String stationName;

    private final Queue<Measurement> queue;
    private final AtomicBoolean closed;

    private static final int MAX_QUEUED_MEASUREMENTS = 100;

    public GrpcMeasurementListener(StreamObserver<com.example.floodmonitor.grpc.v1.Measurement> responseObserver, WarningLevel warningLevelFilter,
                               MeasurementPublisher measurementPublisher, String stationId, String stationName) {
        this.responseObserver = (ServerCallStreamObserver<com.example.floodmonitor.grpc.v1.Measurement>) responseObserver;
        this.warningLevelFilter = warningLevelFilter;
        this.measurementPublisher = measurementPublisher;
        this.stationId = stationId;
        this.stationName = stationName;

        queue = new ArrayBlockingQueue<>(MAX_QUEUED_MEASUREMENTS);
        closed = new AtomicBoolean(false);
    }

    @Override
    public void onMeasurement(Measurement measurement) {
        if (closed.get() || (warningLevelFilter != null && measurement.warningLevel() != warningLevelFilter)) {
            return;
        }

        boolean added = queue.offer(measurement);
        if (!added) {
            closeTooSlow();
            return;
        }

        drain();
    }

    @Override
    public synchronized void onShutdown() {
        boolean wasOpen = markClosed();
        if (wasOpen) responseObserver.onError(Status.UNAVAILABLE.withDescription("server is shutting down").asRuntimeException());
    }

    private synchronized void drain() {
        while (responseObserver.isReady() && !closed.get() && !queue.isEmpty()) {
            Measurement measurement = queue.poll();

            responseObserver.onNext(MeasurementMapper.toProto(measurement, stationName));
        }
    }

    public void start() {
        this.responseObserver.setOnReadyHandler(this::drain);
        this.responseObserver.setOnCancelHandler(this::markClosed);
        measurementPublisher.subscribe(stationId, this);
    }

    private synchronized void closeTooSlow() {
        boolean wasOpen = markClosed();
        if (wasOpen) responseObserver.onError(Status.RESOURCE_EXHAUSTED.withDescription("client too slow, buffer of " + MAX_QUEUED_MEASUREMENTS + " measurements full").asRuntimeException());
    }

    private boolean markClosed() {
        boolean toClose = closed.compareAndSet(false, true);
        if (toClose) {
            measurementPublisher.unsubscribe(stationId, this);
        }

        return toClose;
    }
}

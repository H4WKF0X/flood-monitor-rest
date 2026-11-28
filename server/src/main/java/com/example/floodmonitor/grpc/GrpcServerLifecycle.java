package com.example.floodmonitor.grpc;

import com.example.floodmonitor.service.MeasurementPublisher;
import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class GrpcServerLifecycle implements SmartLifecycle {
    private static final Logger logger = LoggerFactory.getLogger(GrpcServerLifecycle.class);
    private final MeasurementPublisher measurementPublisher;

    private boolean running = false;

    private final int port;
    private final ServerBuilder<?> serverBuilder;
    private final List<BindableService> serviceList;
    private final GlobalGrpcExceptionInterceptor exceptionInterceptor;

    private Server server;

    public GrpcServerLifecycle(@Value("${grpc.server.port}") int port, ServerBuilder<?> serverBuilder,
                               List<BindableService> serviceList, GlobalGrpcExceptionInterceptor exceptionInterceptor, MeasurementPublisher measurementPublisher) {
        this.port = port;
        this.serverBuilder = serverBuilder;
        this.serviceList = serviceList;
        this.exceptionInterceptor = exceptionInterceptor;
        this.measurementPublisher = measurementPublisher;
    }
    @Override
    public void start() {
        server = serverBuilder.addServices(serviceList.stream().map(BindableService::bindService).toList())
                .intercept(exceptionInterceptor).build();
        try {
            server.start();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not start gRPC server on port " + port, e);
        }
        logger.info("gRPC server started on port {}", server.getPort());
        running = true;
    }

    @Override
    public void stop() {
        measurementPublisher.closeAll();
        try {
            server.shutdown().awaitTermination(5L, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        server.shutdownNow();
        logger.info("gRPC server stopped");
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}

package com.example.floodmonitor.grpc;

import com.example.floodmonitor.exception.InvalidRequestException;
import com.example.floodmonitor.exception.NoMeasurementForStationException;
import com.example.floodmonitor.exception.StationNotFoundException;
import io.grpc.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class GlobalGrpcExceptionInterceptor implements ServerInterceptor {
    private static final Logger logger = LoggerFactory.getLogger(GlobalGrpcExceptionInterceptor.class);

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        ServerCall.Listener<ReqT> listener = next.startCall(call, headers);

        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<>(listener) {
            @Override
            public void onMessage(ReqT message) {
                try {
                    super.onMessage(message);
                } catch (RuntimeException e) {
                    Status status = getCorrespondingStatus(e);
                    call.close(status, new Metadata());
                }
            }

            @Override
            public void onHalfClose() {
                try {
                    super.onHalfClose();
                } catch (RuntimeException e) {
                    Status status = getCorrespondingStatus(e);
                    call.close(status, new Metadata());
                }
            }
        };

    }

    private Status getCorrespondingStatus(RuntimeException e) {
        if (e instanceof InvalidRequestException) {
            return Status.INVALID_ARGUMENT.withDescription(e.getMessage());
        } else if (e instanceof StationNotFoundException
                || e instanceof NoMeasurementForStationException) {
            return Status.NOT_FOUND.withDescription(e.getMessage());
        }
        logger.error("Unexpected error", e);
        return Status.INTERNAL.withDescription("Internal server error");
    }
}

package com.example.floodmonitor.grpc;

import com.example.floodmonitor.FixedClockConfig;
import com.example.floodmonitor.InProcessGrpcConfig;
import com.example.floodmonitor.grpc.mapper.CommonMapper;
import com.example.floodmonitor.grpc.v1.*;
import com.example.floodmonitor.repository.MeasurementRepository;
import com.example.floodmonitor.service.MeasurementPublisher;
import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.StationStatus;
import com.example.floodmonitor.service.StationService;
import io.grpc.Context;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.example.floodmonitor.FixedClockConfig.NOW;
import static com.example.floodmonitor.InProcessGrpcConfig.NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(properties = {"simulation.enabled=false", "api.measurements.defaultLimit=4"})
@Import({FixedClockConfig.class, InProcessGrpcConfig.class})
public class FloodMonitorGrpcServiceTest {
    @Autowired
    private MeasurementRepository measurementRepository;

    @Autowired
    private MeasurementPublisher measurementPublisher;

    @SpyBean
    private StationService stationService;

    private ManagedChannel channel;
    private FloodMonitorServiceGrpc.FloodMonitorServiceBlockingStub stub;

    @BeforeEach
    void createStub() {
        channel = InProcessChannelBuilder.forName(NAME).directExecutor().build();
        stub = FloodMonitorServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void shutDownChannel() {
        channel.shutdownNow();
    }

    @Test
    void listAllStations() {
        ListStationsRequest request = ListStationsRequest.newBuilder().build();
        ListStationsResponse stations = stub.listStations(request);

        assertThat(stations.getTotalCount()).isEqualTo(5);
    }

    @Test
    void listStationsWithIsActiveFalseReturnsNone() {
        ListStationsRequest request = ListStationsRequest.newBuilder().setIsActive(false).build();
        ListStationsResponse stations = stub.listStations(request);

        assertThat(stations.getTotalCount()).isEqualTo(0);
    }

    @Test
    void getExistingStation() {
        GetStationRequest request = GetStationRequest.newBuilder().setStationId("ST-001").build();
        Station station = stub.getStation(request);

        assertThat(station.getId()).isEqualTo("ST-001");
    }

    @Test
    void getUnknownStationThrowsNotFound() {
        GetStationRequest request = GetStationRequest.newBuilder().setStationId("ST-999").build();

        assertThatThrownBy(() -> stub.getStation(request))
                .isInstanceOf(StatusRuntimeException.class)
                .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                        .isEqualTo(Status.Code.NOT_FOUND));
    }

    @ParameterizedTest
    @CsvSource({
            "174.9, WARNING_LEVEL_NORMAL, 30",
            "175.0, WARNING_LEVEL_WARNING, 20",
            "199.9, WARNING_LEVEL_WARNING, 10",
            "200.0, WARNING_LEVEL_CRITICAL, 0"
    })
    void waterLevelsReturnCorrectWarningLevel(double waterLevel, WarningLevel warningLevel, int secondsBeforeNow) {
        Measurement measurement = measurement("ST-001", NOW.minusSeconds(secondsBeforeNow), waterLevel);
        measurementRepository.saveMeasurement(measurement);

        GetStationRequest request = GetStationRequest.newBuilder().setStationId("ST-001").build();
        Station station = stub.getStation(request);

        assertThat(station.getCurrentWarningLevel()).isEqualTo(warningLevel);
    }

    @Test
    void subscriptionReceivesCorrectMeasurements() {
        measurementRepository.saveMeasurement(measurement("ST-002", NOW.minusSeconds(10), 140));

        SubscribeMeasurementsRequest request = SubscribeMeasurementsRequest.newBuilder().setStationId("ST-002").build();
        Iterator<com.example.floodmonitor.grpc.v1.Measurement> stream = stub.withDeadlineAfter(5, TimeUnit.SECONDS).subscribeMeasurements(request);

        for (int i = 0; i < 3; i++) {
            Measurement measurement = measurement("ST-002", NOW, 150 + i);
            measurementPublisher.announce(measurement);
        }

        for (int i = 0; i < 3; i++) {
            assertThat(stream.hasNext()).isTrue();
            assertThat(stream.next().getWaterLevel()).isEqualTo(150 + i);
        }
    }

    @Test
    void subscriptionDeliversOnlyMeasurementsMatchingStationAndWarningLevel() {
        SubscribeMeasurementsRequest request = SubscribeMeasurementsRequest.newBuilder().setStationId("ST-002").setWarningLevel(WarningLevel.WARNING_LEVEL_WARNING).build();
        Iterator<com.example.floodmonitor.grpc.v1.Measurement> stream = stub.withDeadlineAfter(5, TimeUnit.SECONDS).subscribeMeasurements(request);

        Measurement otherStation = measurement("ST-003", 160, com.example.floodmonitor.model.WarningLevel.WARNING);
        Measurement otherLevel = measurement("ST-002", 170, com.example.floodmonitor.model.WarningLevel.NORMAL);
        Measurement matching = measurement("ST-002", 180, com.example.floodmonitor.model.WarningLevel.WARNING);
        Measurement end = measurement("ST-002", 999, com.example.floodmonitor.model.WarningLevel.WARNING);

        measurementPublisher.announce(otherStation);
        measurementPublisher.announce(otherLevel);
        measurementPublisher.announce(matching);
        measurementPublisher.announce(end);

        List<Double> received = new ArrayList<>();
        while (stream.hasNext()) {
            double level = stream.next().getWaterLevel();
            if (level == 999) break;
            received.add(level);
        }

        assertThat(received).containsExactly(180.0);
    }

    @Test
    void clientCancelRemovesSubscription() throws Exception {
        int subscriptions = measurementPublisher.getSubscriptionCount();

        SubscribeMeasurementsRequest request = SubscribeMeasurementsRequest.newBuilder().setStationId("ST-002").build();

        try (Context.CancellableContext ctx = Context.current().withCancellation()) {
            Iterator<com.example.floodmonitor.grpc.v1.Measurement> stream = ctx.call(() ->
                    stub.withDeadlineAfter(5, TimeUnit.SECONDS).subscribeMeasurements(request));

            assertThat(measurementPublisher.getSubscriptionCount()).isEqualTo(subscriptions + 1);

            ctx.cancel(null);

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (measurementPublisher.getSubscriptionCount() != subscriptions
                    && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }

            assertThat(measurementPublisher.getSubscriptionCount()).isEqualTo(subscriptions);

            assertThatThrownBy(stream::hasNext).isInstanceOf(StatusRuntimeException.class)
                    .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                            .isEqualTo(Status.Code.CANCELLED));
        }
    }

    @Test
    void slowServerLeadsToDeadlineExceeded() {
        doAnswer(inv -> {
            Thread.sleep(500);
            return inv.callRealMethod();
        }).when(stationService).getStationById(any());

        GetStationRequest request = GetStationRequest.newBuilder().setStationId("ST-001").build();

        assertThatThrownBy(() -> stub.withDeadlineAfter(100, TimeUnit.MILLISECONDS).getStation(request))
                .isInstanceOf(StatusRuntimeException.class).satisfies(e -> assertThat(((StatusRuntimeException) e)
                        .getStatus().getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED));
    }

    @Test
    void getLatestMeasurementReturnsNewest() {
        Measurement m1 = measurement("ST-003", NOW, 100);
        Measurement m2 = measurement("ST-003", NOW.minusSeconds(10), 110);

        measurementRepository.saveMeasurement(m1);
        measurementRepository.saveMeasurement(m2);

        GetLatestMeasurementRequest request = GetLatestMeasurementRequest.newBuilder().setStationId("ST-003").build();
        com.example.floodmonitor.grpc.v1.Measurement latest = stub.getLatestMeasurement(request);
        assertThat(latest.getWaterLevel()).isEqualTo(100);
    }

    @Test
    void periodFilteredMeasurementsReturnsCorrect() {
        Measurement m1 = measurement("ST-001", NOW.minusSeconds(1000), 100);
        Measurement m2 = measurement("ST-001", NOW.minusSeconds(950), 110);
        Measurement m3 = measurement("ST-001", NOW.minusSeconds(900), 120);

        measurementRepository.saveMeasurement(m1);
        measurementRepository.saveMeasurement(m2);
        measurementRepository.saveMeasurement(m3);

        ListMeasurementsRequest request = ListMeasurementsRequest.newBuilder().setStationId("ST-001")
                .setStartTime(CommonMapper.toProto(NOW.minusSeconds(1000)))
                .setEndTime(CommonMapper.toProto(NOW.minusSeconds(901))).build();
        ListMeasurementsResponse measurements = stub.listMeasurements(request);

        assertThat(measurements.getTotalCount()).isEqualTo(2);

        // newest one comes first (m2)
        assertThat(measurements.getMeasurements(0).getWaterLevel()).isEqualTo(110);
        assertThat(measurements.getMeasurements(1).getWaterLevel()).isEqualTo(100);
    }

    @Test
    void fromAfterToThrowsInvalidArgument() {
        Measurement m1 = measurement("ST-001", NOW.minusSeconds(500), 100);
        measurementRepository.saveMeasurement(m1);

        ListMeasurementsRequest request = ListMeasurementsRequest.newBuilder().setStationId("ST-001")
                .setStartTime(CommonMapper.toProto(NOW.minusSeconds(400)))
                .setEndTime(CommonMapper.toProto(NOW.minusSeconds(600))).build();

        assertThatThrownBy(() -> stub.listMeasurements(request)).isInstanceOf(StatusRuntimeException.class)
                .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.INVALID_ARGUMENT));
    }

    @Test
    void filteredPeriodContainingNoMeasurementsReturnsEmptyList() {
        ListMeasurementsRequest request = ListMeasurementsRequest.newBuilder().setStationId("ST-001")
                .setStartTime(CommonMapper.toProto(NOW.minusSeconds(2000)))
                .setEndTime(CommonMapper.toProto(NOW.minusSeconds(1500))).build();

        ListMeasurementsResponse measurements = stub.listMeasurements(request);

        assertThat(measurements.getTotalCount()).isEqualTo(0);
        assertThat(measurements.getMeasurementsList()).isEmpty();
    }

    @Test
    void defaultLimitAppliesLimitToListingMeasurements() {
        for (int i = 0; i < 5; i++) {
            Measurement measurement = measurement("ST-004", NOW.minusSeconds(i), 150 + i);
            measurementRepository.saveMeasurement(measurement);
        }

        ListMeasurementsRequest request = ListMeasurementsRequest.newBuilder().setStationId("ST-004").build();
        ListMeasurementsResponse measurements = stub.listMeasurements(request);

        assertThat(measurements.getTotalCount()).isEqualTo(5);
        assertThat(measurements.getMeasurementsList().size()).isEqualTo(4);
    }

    @Test
    void limitOutsideAllowedRangeThrows() {
        ListMeasurementsRequest request1 = ListMeasurementsRequest.newBuilder().setStationId("ST-001")
                .setLimit(0).build();
        ListMeasurementsRequest request2 = ListMeasurementsRequest.newBuilder().setStationId("ST-001")
                .setLimit(20161).build();

        assertThatThrownBy(() -> stub.listMeasurements(request1)).isInstanceOf(StatusRuntimeException.class)
                .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.INVALID_ARGUMENT));
        assertThatThrownBy(() -> stub.listMeasurements(request2)).isInstanceOf(StatusRuntimeException.class)
                .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                        .isEqualTo(Status.Code.INVALID_ARGUMENT));
    }


    private static Measurement measurement(String stationId, Instant timestamp, double waterLevel) {
        return new Measurement(stationId, timestamp, waterLevel, 100.0, 0.0, 15.0, 80.0,
                StationStatus.ONLINE, com.example.floodmonitor.model.WarningLevel.NORMAL);
    }

    private static Measurement measurement(String stationId, double waterLevel, com.example.floodmonitor.model.WarningLevel warningLevel) {
        return new Measurement(stationId, NOW, waterLevel, 100.0, 0.0, 15.0, 80.0,
                StationStatus.ONLINE, warningLevel);
    }
}

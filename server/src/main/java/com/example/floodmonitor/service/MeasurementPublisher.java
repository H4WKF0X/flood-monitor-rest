package com.example.floodmonitor.service;

import com.example.floodmonitor.model.Measurement;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MeasurementPublisher {
    private final Map<String, Set<MeasurementListener>> listeners = new ConcurrentHashMap<>();

    public void subscribe(String stationId, MeasurementListener listener) {
        listeners.putIfAbsent(stationId, ConcurrentHashMap.newKeySet());
        listeners.get(stationId).add(listener);
    }

    public void unsubscribe(String stationId, MeasurementListener listener) {
        Set<MeasurementListener> listenersForStation = listeners.get(stationId);
        if (listenersForStation != null) {
            listenersForStation.remove(listener);
        }
    }

    public void announce(Measurement measurement) {
        for (MeasurementListener listener : listeners.getOrDefault(measurement.stationId(), Set.of())) {
            try {
                listener.onMeasurement(measurement);
            } catch (RuntimeException e) {
                unsubscribe(measurement.stationId(), listener);
            }
        }
    }

    public void closeAll() {
        for (Set<MeasurementListener> set : listeners.values()) {
            for (MeasurementListener listener : set) {
                listener.onShutdown();
            }
        }
    }

    public int getSubscriptionCount() {
        int subscriptionCount = 0;
        for (Set<MeasurementListener> set : listeners.values()) {
            subscriptionCount += set.size();
        }
        return subscriptionCount;
    }
}

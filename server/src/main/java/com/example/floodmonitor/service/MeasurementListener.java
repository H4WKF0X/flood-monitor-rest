package com.example.floodmonitor.service;

import com.example.floodmonitor.model.Measurement;

public interface MeasurementListener {
    void onMeasurement(Measurement measurement);
    void onShutdown();
}

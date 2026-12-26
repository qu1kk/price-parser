package com.example.priceparser.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class ParserMetrics {

    private final Timer parsingDuration;
    private final Counter parsingSuccess;
    private final Counter parsingErrors;
    private final Counter recordsSaved;
    private final AtomicInteger queueSizeGauge = new AtomicInteger(0);

    public ParserMetrics(MeterRegistry registry) {
        this.parsingDuration = Timer.builder("parsing.duration")
                .description("Duration of a single product parsing operation")
                .publishPercentileHistogram()
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(registry);

        this.parsingSuccess = Counter.builder("parsing.success")
                .description("Number of successful parsing operations")
                .register(registry);

        this.parsingErrors = Counter.builder("parsing.errors")
                .description("Number of failed parsing operations")
                .register(registry);

        this.recordsSaved = Counter.builder("parsing.records.saved")
                .description("Total number of product records saved to the database")
                .register(registry);

        registry.gauge("parsing.queue.size", queueSizeGauge);
    }

    public void recordDurationNanos(long nanos) {
        parsingDuration.record(nanos, TimeUnit.NANOSECONDS);
    }

    public void incrementSuccess() {
        parsingSuccess.increment();
    }

    public void incrementErrors() {
        parsingErrors.increment();
    }

    public void incrementRecordsSaved(int count) {
        recordsSaved.increment(count);
    }

    public void updateQueueSize(int size) {
        queueSizeGauge.set(size);
    }

    public double getSuccessCount() {
        return parsingSuccess.count();
    }

    public double getErrorCount() {
        return parsingErrors.count();
    }

    public double getRecordsSavedCount() {
        return recordsSaved.count();
    }
}
package com.example.priceparser.benchmark;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.ingestion.service.HtmlJsonProductParser;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 2, time = 1)
@Measurement(iterations = 3, time = 1)
@Fork(0)
public class ParsingJmhBenchmark {

    private List<String> payloads;
    private HtmlJsonProductParser parser;

    @Setup
    public void setup() {
        parser = new HtmlJsonProductParser();
        payloads = new ArrayList<>(500);
        for (int i = 0; i < 500; i++) {
            payloads.add("{\"title\":\"Item " + i + "\",\"description\":\"Benchmark product desc " + i + "\",\"category\":\"electronics\",\"price\":" + (100 + i) + ".5}");
        }
    }

    @Benchmark
    public int parseWithForLoop() {
        int count = 0;
        for (int i = 0; i < payloads.size(); i++) {
            Product p = parser.parse(payloads.get(i), "mock://" + i);
            count += p.getPrice() > 200 ? 1 : 0;
        }
        return count;
    }

    @Benchmark
    public long parseWithStream() {
        return payloads.stream()
                .map(j -> parser.parse(j, "mock://s"))
                .filter(p -> p.getPrice() > 200)
                .count();
    }

    @Benchmark
    public long parseWithParallelStream() {
        return payloads.parallelStream()
                .map(j -> parser.parse(j, "mock://p"))
                .filter(p -> p.getPrice() > 200)
                .count();
    }

    @Benchmark
    public int parseSlowUncompiledRegex() {
        int count = 0;
        for (int i = 0; i < payloads.size(); i++) {
            Product p = parser.parseSlowUncompiled(payloads.get(i), "mock://" + i);
            count += p.getPrice() > 200 ? 1 : 0;
        }
        return count;
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(ParsingJmhBenchmark.class.getSimpleName())
                .build();
        new Runner(opt).run();
    }
}
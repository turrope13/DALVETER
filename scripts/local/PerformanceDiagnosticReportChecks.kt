package ru.dikora.app.data.core

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

fun main() {
    fun test(name: String, run: () -> Unit) { run(); println("PASS $name") }
    test("empty session and clear") {
        val monitor = PerformanceMonitor()
        val empty = monitor.diagnosticReport()
        check("пока нет измерений" in empty)
        monitor.record("private", 5)
        monitor.clear()
        check(monitor.diagnosticReport() == empty)
    }
    test("mixed outcomes and sensitive operation names excluded") {
        val monitor = PerformanceMonitor()
        monitor.record("private@example.invalid", 12)
        monitor.record("private@example.invalid", 9000, PerformanceOutcome.FAILURE)
        monitor.record("secret", 8000, PerformanceOutcome.CANCELLED)
        val before = monitor.snapshot()
        val report = monitor.diagnosticReport()
        check("Последние измерения: 3" in report)
        check("Успешно: 1\nОшибки: 1\nОтменено: 1" in report)
        check("Медиана: 12 мс; P95: 12 мс; максимум: 12 мс" in report)
        check(listOf("private@", "secret", "9000", "8000").none { it in report })
        check(before == monitor.snapshot())
    }
    test("successful percentile calculation") {
        val monitor = PerformanceMonitor()
        for (ms in 20L downTo 1L) monitor.record("load", ms)
        monitor.record("load", 9999, PerformanceOutcome.FAILURE)
        check("Медиана: 10 мс; P95: 19 мс; максимум: 20 мс" in monitor.diagnosticReport())
    }
    test("no successful timings") {
        val monitor = PerformanceMonitor()
        monitor.record("read", 1, PerformanceOutcome.FAILURE)
        monitor.record("read", 2, PerformanceOutcome.CANCELLED)
        val report = monitor.diagnosticReport()
        check("Нет успешных измерений длительности" in report && "Медиана:" !in report)
    }
    test("bounded history reassigns report numbers after eviction") {
        val monitor = PerformanceMonitor(2)
        monitor.record("old", 777)
        monitor.record("new", 1)
        monitor.record("new", 2)
        val report = monitor.diagnosticReport()
        check("Операция №1" in report && "Операция №2" !in report && "777" !in report)
    }
    test("concurrent recording clearing and report snapshots") {
        val monitor = PerformanceMonitor()
        val pool = Executors.newFixedThreadPool(3)
        try {
            val tasks = listOf(
                pool.submit { repeat(1000) { monitor.record("private", it.toLong()) } },
                pool.submit { repeat(1000) { monitor.clear() } },
                pool.submit { repeat(1000) {
                    val report = monitor.diagnosticReport()
                    check("private" !in report)
                    val total = Regex("Последние измерения: ([0-9]+)").find(report)?.groupValues?.get(1)?.toInt()
                    if (total != null) {
                        check(total in 1..64)
                        check("Успешно: $total" in report)
                    } else check("пока нет измерений" in report)
                } }
            )
            tasks.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally { pool.shutdownNow() }
    }
}

# Invoice search – performance report

## Setup

| Item | Value |
|---|---|
| Machine | Apple M1, 8 GB RAM (8,589,934,592 bytes) |
| Database | MySQL 8.4.13 in Docker (`docker/compose.yml`) |
| Application | Spring Boot 4.2.0, Java 21.0.9 |
| `invoice` rows | 1,000,001 |
| `invoice_line_item` rows | 2,999,960 |
| `vendor` rows | 20,002 |
| Load tool | k6, script `perf/k6/invoice-search.js` |
| Load profile | 10 VUs for 60 s; each request uses a random status, a 1-month due-date window and page size 50 |

The request used for EXPLAIN ANALYZE and for counting queries:

```
GET /api/v1/invoices?status=APPROVED&dueFrom=2026-01-01&dueTo=2026-03-31&size=50
```

This request matches 9,901 invoices.

## Summary

| Metric | Baseline | + Batch fetch | + Batch fetch + index (run 2) |
|---|---|---|---|
| p50 | 1300 ms | not measured | 14.93 ms |
| p95 | 5130 ms | not measured | 37.89 ms |
| p99 | 6580 ms | not measured | 74.94 ms |
| req/s | 5.9 | not measured | 519.5 |
| SQL queries per request | 102 | 4 | 4 |

Improvement from baseline to batch fetch + index (run 2), rounded to 2 decimals:

- p50: 1300 / 14.93 = 87.07× faster
- p95: 5130 / 37.89 = 135.39× faster
- p99: 6580 / 74.94 = 87.80× faster
- Throughput: 519.5 / 5.9 = 88.05× more requests per second
- SQL queries per request: 102 / 4 = 25.5× fewer

## Baseline

No batch fetching and no index. Single k6 run:

| Metric | Value |
|---|---|
| p50 | 1300 ms |
| p95 | 5130 ms |
| p99 | 6580 ms |
| avg | 1.69 s |
| max | 6.64 s |
| Throughput | 5.9 req/s |
| Requests | 370 |
| Failed | 0% |

SQL queries per request: 102. MySQL `Com_select` went from 134354 to 134456 for one request. The 102 queries are:

- 1 page query
- 1 count query
- 50 vendor selects
- 50 line-item selects

### EXPLAIN ANALYZE – page query (1.23 s)

```
-> Limit: 50 row(s) (cost=102769 rows=50) (actual time=1160..1160 rows=50 loops=1)
    -> Sort: i.due_date, i.id, limit input to 50 row(s) per chunk (cost=102769 rows=995693) (actual time=1160..1160 rows=50 loops=1)
        -> Filter: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31')) (cost=102769 rows=995693) (actual time=9.66..1155 rows=9901 loops=1)
            -> Table scan on i (cost=102769 rows=995693) (actual time=7.88..1093 rows=1e+6 loops=1)
```

### EXPLAIN ANALYZE – count query (0.34 s)

```
-> Aggregate: count(i.id) (cost=103798 rows=1) (actual time=328..328 rows=1 loops=1)
    -> Filter: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31')) (cost=102692 rows=11061) (actual time=2.47..328 rows=9901 loops=1)
        -> Table scan on i (cost=102692 rows=995693) (actual time=2.37..271 rows=1e+6 loops=1)
```

### Observations

- **Full table scan:** both queries read every row of `invoice` (EXPLAIN shows `rows=1e+6`). Only 9,901 rows match the filter.
- **Filesort:** the page query sorts the 9,901 matching rows by `due_date, id`, then keeps 50. No index gives this order.
- **Two scans per request:** the count query also scans the whole table (328 ms), so each page request pays for two full scans.
- **N+1:** after the page query, Hibernate loads the vendor and the line items one invoice at a time. That is 50 + 50 extra selects, 102 queries in total.
- **High tail latency:** under 10 concurrent users, p50 is 1300 ms, but p95 is 5130 ms and p99 is 6580 ms. Concurrent full scans slow each other down.

## Fix 1: batch fetching

Config in `invoice-service/src/main/resources/application.yml`:

```yaml
spring.jpa.properties.hibernate.default_batch_fetch_size: 100
```

Hibernate now loads the vendors and the line items of a page with one `IN (...)` query each.

- SQL queries per request: 102 → 4
- Evidence: MySQL `Com_select` went from 134693 to 134697 for one request
- The 4 queries: page, count, one vendor `id in (...)` batch, one line-item `invoice_id in (...)` batch
- k6 timing for batch fetching alone: not measured

## Fix 2: composite index

Flyway migration `V3__index_invoice_status_due_date.sql`:

```sql
CREATE INDEX idx_invoice_status_due_date ON invoice (status, due_date);
```

InnoDB appends the primary key `id` to every secondary index. So this index is effectively `(status, due_date, id)`, and it already matches `ORDER BY due_date, id` for a fixed status.

### k6 with batch fetch + index

| Metric | Warm-up run | Run 2 (recorded) |
|---|---|---|
| p50 | 25.41 ms | 14.93 ms |
| p95 | 91.26 ms | 37.89 ms |
| p99 | 190.96 ms | 74.94 ms |
| avg | not measured | 19.13 ms |
| max | 3.72 s | 790.46 ms |
| Throughput | 264.7 req/s | 519.5 req/s |
| Requests | not measured | 31205 |
| Failed | not measured | 0% |

### EXPLAIN ANALYZE – page query, cold (first run after building the index, 0.31 s)

```
-> Limit: 50 row(s)  (cost=9827 rows=50) (actual time=235..235 rows=50 loops=1)
    -> Index range scan on i using idx_invoice_status_due_date over (status = 'APPROVED' AND '2026-01-01' <= due_date <= '2026-03-31'), with index condition: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31'))  (cost=9827 rows=18234) (actual time=235..235 rows=50 loops=1)
```

### EXPLAIN ANALYZE – page query, warm (second of two back-to-back runs, measured 2026-12-27; total time not measured)

```
-> Limit: 50 row(s)  (cost=15599 rows=50) (actual time=3.3..3.31 rows=50 loops=1)
    -> Index range scan on i using idx_invoice_status_due_date over (status = 'APPROVED' AND '2026-01-01' <= due_date <= '2026-03-31'), with index condition: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31'))  (cost=15599 rows=18234) (actual time=3.3..3.31 rows=50 loops=1)
```

### EXPLAIN ANALYZE – count query (0.05 s)

```
-> Aggregate: count(i.id)  (cost=5676 rows=1) (actual time=18.3..18.3 rows=1 loops=1)
    -> Filter: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31'))  (cost=3853 rows=18234) (actual time=4.39..17.3 rows=9901 loops=1)
        -> Covering index range scan on i using idx_invoice_status_due_date over (status = 'APPROVED' AND '2026-01-01' <= due_date <= '2026-03-31')  (cost=3853 rows=18234) (actual time=4.37..14.7 rows=9901 loops=1)
```

### Observations

- **Range scan:** the page query reads the index in `(status, due_date, id)` order and stops after 50 rows (`rows=50`). It no longer reads the whole table.
- **No Sort step:** the index already gives the rows in the right order, so the filesort is gone.
- **Cold vs warm:** the page query took 235 ms on the first run after building the index and 3.3 ms when warm. The first run had to load index and table pages from disk into the buffer pool.
- **Covering count:** the count query reads only the index, never the table rows. Its time dropped from 328 ms to 18.3 ms.
- **Count still reads all matches:** the count query still visits all 9,901 matching index entries.

## Limitations

- Batch fetching and the index were benchmarked together. The effect of each fix alone on latency is not measured.
- The baseline is a single k6 run. There is no repeat to show run-to-run variance.
- All runs were on a local laptop with MySQL in Docker. k6, the application and MySQL shared the same machine.
- The count query still touches every matching index entry. Wide filters will make it slower.
- The warm EXPLAIN was measured later than the other numbers (2026-12-27). Its row counts come from the database at that time.

## Next ideas

These are ideas only. None of them is measured.

- **Skip the count query:** return a `Slice` instead of a `Page`, or use keyset pagination (`WHERE (due_date, id) > (?, ?)`), so no request pays for counting.
- **Caching:** cache frequent searches or the total count for a short time.
- **Connection pool tuning:** check the HikariCP pool size against the number of concurrent users and MySQL's limits.

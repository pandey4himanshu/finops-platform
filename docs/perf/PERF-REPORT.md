## Baseline (naive version)
| Metric | Run 2 | Run 3 |
|---|---|---|
| p50 (ms) | 1300 
| p95 (ms) | 5130 
| p99 (ms) | 6580 
| Requests/s | 5.9 
| SQL queries per request | 102

Other k6 numbers (Run 2): avg 1.69 s, max 6.64 s, 370 requests in 60 s, 0% failed (all returned 200).

### EXPLAIN ANALYZE – main query
```
-> Limit: 50 row(s) (cost=102769 rows=50) (actual time=1160..1160 rows=50 loops=1)
    -> Sort: i.due_date, i.id, limit input to 50 row(s) per chunk (cost=102769 rows=995693) (actual time=1160..1160 rows=50 loops=1)
        -> Filter: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31')) (cost=102769 rows=995693) (actual time=9.66..1155 rows=9901 loops=1)
            -> Table scan on i (cost=102769 rows=995693) (actual time=7.88..1093 rows=1e+6 loops=1)
```
Total: 1.23 s

### EXPLAIN ANALYZE – count query
```
-> Aggregate: count(i.id) (cost=103798 rows=1) (actual time=328..328 rows=1 loops=1)
    -> Filter: ((i.`status` = 'APPROVED') and (i.due_date >= DATE'2026-01-01') and (i.due_date <= DATE'2026-03-31')) (cost=102692 rows=11061) (actual time=2.47..328 rows=9901 loops=1)
        -> Table scan on i (cost=102692 rows=995693) (actual time=2.37..271 rows=1e+6 loops=1)
```
Total: 0.34 s

### Observations
- **Table scan:** both queries read all 1,000,000 invoice rows, but only 9,901 match the filter. About 99% of the work is thrown away.
- **Filesort:** the page query sorts the 9,901 matching rows in MySQL because no index provides the order `due_date, id`, then keeps only 50.
- **Count query:** it scans the whole table too (0.34 s), so every page request pays for two full scans.
- **N+1:** after the page query, Hibernate runs one vendor select and one line-item select per invoice (up to 50 each), so a single request makes YOU FILL queries in total.
- **Under load:** with 10 users at once, p50 is 1.3 s but p95 is 5.13 s and p99 is 6.58 s. Throughput is only about 5.9 requests/s. Each request is slow on its own, and concurrent requests make each other slower because they all scan the same table. The slowest requests wait several times longer than the median.
- **Planned fix:** a composite index on `(status, due_date, id)` through a Flyway migration, plus batch fetching for vendors and line items.
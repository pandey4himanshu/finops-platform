package com.finops.invoice_service.seed;

import com.finops.invoice_service.domain.InvoiceStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Bulk-loads realistic test data with plain JDBC batches.
 * Runs ONLY with the "seed" profile:
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=seed
 */
@Component
@Profile("seed")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    static final int BATCH_SIZE = 5_000;
    private static final long SKIP_IF_INVOICES_ABOVE = 100_000;
    private static final int LOG_EVERY = 100_000;

    // 20% of vendors ("heavy") receive 80% of invoices.
    private static final double HEAVY_VENDOR_SHARE = 0.20;
    private static final double HEAVY_INVOICE_SHARE = 0.80;

    // Cumulative status thresholds: PAID 65%, APPROVED 12%, SUBMITTED 10%, DRAFT 8%, REJECTED 5%.
    private static final double PAID_UPTO = 0.65;
    private static final double APPROVED_UPTO = 0.77;
    private static final double SUBMITTED_UPTO = 0.87;
    private static final double DRAFT_UPTO = 0.95;

    private static final String[] CURRENCIES = {"INR", "INR", "INR", "INR", "INR", "INR", "INR", "INR", "USD", "EUR"};
    private static final String[] NAME_WORDS = {"Blue", "River", "Summit", "Nova", "Apex", "Cedar", "Orbit", "Harbor", "Lotus", "Granite"};
    private static final String[] NAME_KINDS = {"Traders", "Logistics", "Systems", "Foods", "Textiles", "Services", "Supplies", "Labs"};
    private static final String[] ITEMS = {"Cloud hosting", "Consulting hours", "Office supplies", "Software licence",
            "Freight charges", "Maintenance contract", "Raw material", "Packaging", "Training session", "Support plan"};

    private static final String INSERT_VENDOR =
            "INSERT INTO vendor (id, name, email, tax_id, created_at) VALUES (?, ?, ?, ?, ?)";
    private static final String INSERT_INVOICE =
            "INSERT INTO invoice (id, invoice_number, vendor_id, status, currency, total_amount, issue_date, due_date, "
                    + "version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)";
    private static final String INSERT_LINE_ITEM =
            "INSERT INTO invoice_line_item (id, invoice_id, description, quantity, unit_price, line_total) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";

    private record VendorRow(long id, String name, String email, String taxId, Timestamp createdAt) {}

    private record InvoiceRow(long id, String invoiceNumber, long vendorId, String status, String currency,
                              BigDecimal totalAmount, LocalDate issueDate, LocalDate dueDate,
                              Timestamp createdAt, Timestamp updatedAt) {}

    private record LineItemRow(long id, long invoiceId, String description, int quantity,
                               BigDecimal unitPrice, BigDecimal lineTotal) {}

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final int vendorCount;
    private final int invoiceCount;
    private final long randomSeed;

    public DataSeeder(JdbcTemplate jdbc, TransactionTemplate tx,
                      @Value("${seed.vendors:20000}") int vendorCount,
                      @Value("${seed.invoices:1000000}") int invoiceCount,
                      @Value("${seed.random-seed:42}") long randomSeed) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.vendorCount = vendorCount;
        this.invoiceCount = invoiceCount;
        this.randomSeed = randomSeed;
    }

    @Override
    public void run(String... args) {
        long existing = jdbc.queryForObject("SELECT COUNT(*) FROM invoice", Long.class);
        if (existing > SKIP_IF_INVOICES_ABOVE) {
            log.info("Seeding skipped: invoice table already has {} rows (> {})", existing, SKIP_IF_INVOICES_ABOVE);
            return;
        }

        log.info("Seeding {} vendors and {} invoices (batch size {}, random seed {})",
                vendorCount, invoiceCount, BATCH_SIZE, randomSeed);
        long start = System.nanoTime();
        SplittableRandom random = new SplittableRandom(randomSeed);   // fixed seed -> same data every run

        long[] vendorIds = seedVendors(random);
        long lineItems = seedInvoices(random, vendorIds);

        log.info("Seeding finished: {} vendors, {} invoices, {} line items in {}",
                vendorCount, invoiceCount, lineItems, format(Duration.ofNanos(System.nanoTime() - start)));
    }

    // ---------------------------------------------------------------- vendors

    private long[] seedVendors(SplittableRandom random) {
        long firstId = nextId("vendor");
        Instant now = Instant.now();
        List<VendorRow> batch = new ArrayList<>(BATCH_SIZE);
        long[] ids = new long[vendorCount];

        for (int i = 0; i < vendorCount; i++) {
            long id = firstId + i;
            ids[i] = id;
            String name = pick(random, NAME_WORDS) + " " + pick(random, NAME_KINDS) + " " + id;
            Instant createdAt = now.minus(3 * 365 + random.nextInt(365), ChronoUnit.DAYS); // before the oldest invoice
            batch.add(new VendorRow(id, name, "ap@vendor" + id + ".example", "TAX-" + id, Timestamp.from(createdAt)));

            if (batch.size() == BATCH_SIZE || i == vendorCount - 1) {
                insertVendors(batch);
                batch.clear();
            }
        }
        log.info("Vendors: {} inserted (ids {}..{})", vendorCount, firstId, firstId + vendorCount - 1);

        shuffle(ids, random);   // heavy vendors = first 20% of a shuffled array, so they are not id-contiguous
        return ids;
    }

    private void insertVendors(List<VendorRow> rows) {
        tx.executeWithoutResult(status -> jdbc.batchUpdate(INSERT_VENDOR, rows, BATCH_SIZE, (ps, v) -> {
            ps.setLong(1, v.id());
            ps.setString(2, v.name());
            ps.setString(3, v.email());
            ps.setString(4, v.taxId());
            ps.setTimestamp(5, v.createdAt());
        }));
    }

    // --------------------------------------------------------------- invoices

    private long seedInvoices(SplittableRandom random, long[] shuffledVendorIds) {
        int heavyCount = Math.max(1, (int) Math.round(shuffledVendorIds.length * HEAVY_VENDOR_SHARE));
        int lightCount = shuffledVendorIds.length - heavyCount;

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate oldest = today.minusYears(3);
        long dateRangeDays = ChronoUnit.DAYS.between(oldest, today);
        Instant now = Instant.now();

        long invoiceId = nextId("invoice");
        long lineItemId = nextId("invoice_line_item");
        long lineItemsTotal = 0;
        long chunkStart = System.nanoTime();

        List<InvoiceRow> invoices = new ArrayList<>(BATCH_SIZE);
        List<LineItemRow> lines = new ArrayList<>(BATCH_SIZE * 5);

        for (int i = 0; i < invoiceCount; i++, invoiceId++) {
            long vendorId = (lightCount == 0 || random.nextDouble() < HEAVY_INVOICE_SHARE)
                    ? shuffledVendorIds[random.nextInt(heavyCount)]
                    : shuffledVendorIds[heavyCount + random.nextInt(lightCount)];

            LocalDate issueDate = oldest.plusDays(random.nextLong(dateRangeDays + 1));
            LocalDate dueDate = issueDate.plusDays(15 + random.nextInt(46));          // +15..60 days

            // 1..5 line items; the invoice total is the exact sum of their line totals.
            BigDecimal total = BigDecimal.ZERO;
            int itemCount = 1 + random.nextInt(5);
            for (int n = 0; n < itemCount; n++) {
                int quantity = 1 + random.nextInt(20);
                BigDecimal unitPrice = BigDecimal.valueOf(100 + random.nextInt(500_000), 2)   // 1.00 .. 5000.99
                        .setScale(4, RoundingMode.UNNECESSARY);
                BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
                total = total.add(lineTotal);
                lines.add(new LineItemRow(lineItemId++, invoiceId, pick(random, ITEMS), quantity, unitPrice, lineTotal));
            }

            Instant createdAt = issueDate.atStartOfDay(ZoneOffset.UTC).toInstant().plusSeconds(random.nextInt(86_400));
            Instant updatedAt = min(createdAt.plus(random.nextInt(31), ChronoUnit.DAYS), now);

            invoices.add(new InvoiceRow(invoiceId, "INV-" + invoiceId, vendorId, randomStatus(random),
                    pick(random, CURRENCIES), total, issueDate, dueDate,
                    Timestamp.from(createdAt), Timestamp.from(updatedAt)));

            if (invoices.size() == BATCH_SIZE || i == invoiceCount - 1) {
                insertInvoicesWithLines(invoices, lines);
                lineItemsTotal += lines.size();
                invoices.clear();
                lines.clear();
            }

            int done = i + 1;
            if (done % LOG_EVERY == 0 || done == invoiceCount) {
                long elapsedMs = Duration.ofNanos(System.nanoTime() - chunkStart).toMillis();
                log.info("Invoices: {}/{} ({}%), line items so far: {}, last {} invoices took {} ms",
                        done, invoiceCount, done * 100L / invoiceCount, lineItemsTotal,
                        done % LOG_EVERY == 0 ? LOG_EVERY : done % LOG_EVERY, elapsedMs);
                chunkStart = System.nanoTime();
            }
        }
        return lineItemsTotal;
    }

    /** One transaction per chunk: invoices first (FK parent), then their line items. */
    private void insertInvoicesWithLines(List<InvoiceRow> invoices, List<LineItemRow> lines) {
        tx.executeWithoutResult(status -> {
            jdbc.batchUpdate(INSERT_INVOICE, invoices, BATCH_SIZE, (ps, inv) -> {
                ps.setLong(1, inv.id());
                ps.setString(2, inv.invoiceNumber());
                ps.setLong(3, inv.vendorId());
                ps.setString(4, inv.status());
                ps.setString(5, inv.currency());
                ps.setBigDecimal(6, inv.totalAmount());
                ps.setObject(7, inv.issueDate());   // LocalDate -> DATE, no time-zone shifting
                ps.setObject(8, inv.dueDate());
                ps.setTimestamp(9, inv.createdAt());
                ps.setTimestamp(10, inv.updatedAt());
            });
            jdbc.batchUpdate(INSERT_LINE_ITEM, lines, BATCH_SIZE, (ps, li) -> {
                ps.setLong(1, li.id());
                ps.setLong(2, li.invoiceId());
                ps.setString(3, li.description());
                ps.setInt(4, li.quantity());
                ps.setBigDecimal(5, li.unitPrice());
                ps.setBigDecimal(6, li.lineTotal());
            });
        });
    }

    // ---------------------------------------------------------------- helpers

    private static String randomStatus(SplittableRandom random) {
        double r = random.nextDouble();
        if (r < PAID_UPTO) return InvoiceStatus.PAID.name();
        if (r < APPROVED_UPTO) return InvoiceStatus.APPROVED.name();
        if (r < SUBMITTED_UPTO) return InvoiceStatus.SUBMITTED.name();
        if (r < DRAFT_UPTO) return InvoiceStatus.DRAFT.name();
        return InvoiceStatus.REJECTED.name();
    }

    /** Explicit ids start after the current max, so seeding next to existing rows never collides. */
    private long nextId(String table) {   // table is always one of our constants, never user input
        return jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) + 1 FROM " + table, Long.class);
    }

    private static String pick(SplittableRandom random, String[] values) {
        return values[random.nextInt(values.length)];
    }

    private static void shuffle(long[] a, SplittableRandom random) {   // Fisher-Yates
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            long t = a[i]; a[i] = a[j]; a[j] = t;
        }
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private static String format(Duration d) {
        return String.format("%dm %02ds", d.toMinutes(), d.toSecondsPart());
    }
}

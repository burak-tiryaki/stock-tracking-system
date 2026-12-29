package com.stocktracking;

import java.time.LocalDate;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class CommandsTest {
    private final Shop shop = new Shop("test-admin");
    private String run(String command) { return Commands.execute(shop, "admin", command); }

    @BeforeEach void stock() {
        assertEquals("Saved", run("catalog|Paint|Interior|123|KG|3.5|false|200|20|5|true|true"));
        run("supplier|Factory|555");
        run("move|R1|Paint|30|100|Factory|IN|");
    }

    @Test void approvalAndPaymentConfirmation() {
        run("employee|desk|test-desk|false|true|10");
        assertEquals("Line 0 | Total TRY 204.0", Commands.execute(shop,"desk","add|Paint|1|KG|15|0|"));
        assertThrows(IllegalArgumentException.class, () -> Commands.execute(shop,"desk","complete|S1|CARD|true"));
        Commands.execute(shop,"desk","approve|0|admin|test-admin");
        assertEquals("Payment pending", Commands.execute(shop,"desk","complete|S1|CARD|false"));
        assertTrue(run("find|123").contains("30.0 KG"));
        assertEquals("Paid TRY 204.0", Commands.execute(shop,"desk","complete|S1|CARD|true"));
        assertTrue(run("find|Paint").contains("29.0 KG"));
    }

    @Test void reportsUseNetSalesAndCost() {
        run("add|Paint|2|KG|0|0|");
        run("complete|S2|CASH|true");
        for (String period : new String[]{"day","week","month"}) {
            LocalDate date = LocalDate.now();
            if (period.equals("month")) date = date.withDayOfMonth(1);
            assertTrue(run("report|" + date + "|" + period)
                    .startsWith("Sales excl. VAT 400.0 | Gross profit TRY 200.0"));
        }
    }

    @Test void malformedCommandsAreRejected() {
        for (String command : new String[]{"unknown","report|2026-01-01|year","complete|S3|CARD|yes"})
            assertThrows(IllegalArgumentException.class, () -> run(command));
    }
}

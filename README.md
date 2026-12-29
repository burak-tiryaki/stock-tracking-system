# Stock Tracking and Sales Management
CSE 305

## Run the standalone demonstration
Use JDK 21 or newer. From this directory on macOS or Linux run

    STORE_PASSWORD="$(uuidgen)" sh run.sh demo

This starts a new in-memory shop. Expect 30 kg, TRY 540 paid, TRY 216 refunded, TRY 324 cancelled and 30 kg again. See demo.txt. For manual testing set STORE_PASSWORD (at least eight characters), then use sh run.sh and enter admin, the password and one command at each prompt. Use disposable test credentials. The console echoes command arguments. State is discarded on exit.

## Spring application
Use JDK 21, Maven 3.9+, an empty local PostgreSQL database and a role with schema creation rights. Set DB_URL (jdbc:postgresql://localhost:5432/stock), DB_USER, DB_PASSWORD and STORE_PASSWORD in your environment. Use a separate database for tests. Run mvn clean verify then mvn spring-boot:run. Open http://127.0.0.1:8080/ and sign in as admin with the initial STORE_PASSWORD. Use Products to add an item, Inventory to receive stock, then Sales to add a cart line and confirm a simulated payment. Returns lists receipts with remaining quantities. Managers can cancel entire sales after recovery and refund. Reports use calendar days, Monday-based weeks and calendar months.

Employee edits require a new password and set the store-wide discount limit. Cashiers can request manager approval in the cart. No real payments are processed. Use disposable local credentials. The web panel uses session cookies and CSRF tokens. The CLI still accepts demo.txt commands.

## Verification limits
The original tests.txt records the standalone run. Maven verify also passed all 19 unit tests. The panel was smoke-tested against local PostgreSQL 17. No automated database suite is included. Run `mvn clean verify` to generate `target/site/jacoco/index.html`. The 19-test run covered 115 of 229 Java lines and 122 of 301 branches, including 115 of 123 lines in Shop.java. Manual browser checks and JavaScript are outside this measurement. Keep the serialized snapshot in a trusted local database only. Refresh after a concurrent update.

## Git
The accompanying repository.bundle preserves the local branches and merges. Run git clone repository.bundle stock-history from the extracted package and git -C stock-history log --graph --oneline --all. No hosted remote or pull request was created.

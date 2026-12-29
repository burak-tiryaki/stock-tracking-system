# Stock Tracking and Sales Management
CSE 305

## Run the standalone demonstration
Use JDK 21 or newer. From this directory on macOS or Linux run

    STORE_PASSWORD="$(uuidgen)" sh run.sh demo

This starts a new in-memory shop. Expect 30 kg, TRY 540 paid, TRY 216 refunded, TRY 324 cancelled and 30 kg again. See demo.txt. For manual testing set STORE_PASSWORD (at least eight characters), then use sh run.sh and enter admin, the password and one command at each prompt. Use disposable test credentials. The console echoes command arguments. State is discarded on exit.

## Spring application
Use JDK 21, Maven 3.9+, an empty local PostgreSQL database and a role with schema creation rights. Set DB_URL (jdbc:postgresql://localhost:5432/stock), DB_USER, DB_PASSWORD and STORE_PASSWORD in your environment. Use a separate database for tests. Run mvn clean verify then mvn spring-boot:run. Open http://127.0.0.1:8080/ and submit one demo.txt line at a time with admin credentials. The initial password is used only when creating the store. The template lists every command. Use a unique request ID per event. Stock movements use base quantities. Use the first calendar day for monthly reports.

To test approval create an account with employee|desk|TEMPORARY_PASSWORD|false|true|10 (replace the password). As desk add a line with discount 15. On the same account the manager enters approve|0|admin|MANAGER_PASSWORD using the actual password. Then confirm payment. No real payment is made.

## Verification limits
tests.txt records the local JUnit Platform run of StoreTest against Shop. The CLI was compiled and run separately. Maven Central was unavailable. Spring MVC, Flyway, database concurrency and packaging still require verification. No PostgreSQL IT suite or coverage result is included. The single snapshot is for a trusted local test database only. Do not expose this classroom prototype publicly. A conflicting database update requires reloading and retrying. One open sale is held per employee. Low stock is shown on lookup and reports.

## Git
The accompanying repository.bundle preserves the local branches and merges. Run git clone repository.bundle stock-history from the extracted package and git -C stock-history log --graph --oneline --all. No hosted remote or pull request was created.

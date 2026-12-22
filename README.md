# Spring Boot backend setup

This is a runnable starter for the office asset lending assignment. The assignment's login, roles, assets, borrowing rules, and business endpoints still need to be implemented.

## Installed tools

- Microsoft Build of OpenJDK 25.0.2 LTS: `C:\Users\fauza\AppData\Local\Programs\JavaTools\jdk-25.0.2`
- Apache Maven 3.9.16: `C:\Users\fauza\AppData\Local\Programs\JavaTools\apache-maven-3.9.16`
- Spring Boot 4.0.11: declared in `pom.xml`; downloaded dependencies are cached in `C:\Users\fauza\.m2\repository`.
- MySQL 8.4.3 was already installed: `C:\laragon\bin\mysql\mysql-8.4.3-winx64`.

`JAVA_HOME`, `MAVEN_HOME`, and the user `PATH` are configured. Restart your IDE and open a new terminal to pick up these settings. Spring Boot is a project dependency, so there is no separate Spring Boot executable to install. An embedded Tomcat server is included.

## Run locally

From PowerShell:

```powershell
cd C:\Users\fauza\Desktop\Playground\sreeya-sewu\backend
java -version
mvn -version
.\mvnw.cmd spring-boot:run
```

The Maven wrapper (`mvnw.cmd`) uses the project's pinned Maven version and downloads it on its first run. You can also use the installed Maven with `mvn spring-boot:run`.

Check <http://localhost:8080/actuator/health>; it should return `{"status":"UP"}`. Stop the server with Ctrl+C. The default `mysql` profile connects to your Laragon MySQL database; start MySQL before running the application (see below). Tests use the `local` profile with an in-memory H2 database, whose contents disappear when the application stops. To run without MySQL temporarily, use `.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=local'`.

Spring Security protects application routes by default. Until you implement authentication, the temporary username is `user` and the generated password appears in the startup log. The health endpoint is public. A login page or a 401 response at other URLs is expected; no business endpoints have been created yet.

## Run with your existing MySQL

1. Start MySQL in Laragon. Its configured port is 3306.
   During setup, the existing MySQL server was started and the `asset_lending` database was created. The current local root account was verified with an empty password. No existing password was changed.
2. Create a database using DBeaver or the MySQL client:

```powershell
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS asset_lending CHARACTER SET utf8mb4;"
```

3. Set the connection credentials and select the `mysql` profile:

```powershell
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = 'your-local-mysql-password'
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=mysql'
```

If your Laragon root account has an empty password, set `$env:DB_PASSWORD = ''` (or leave it unset). You can override the full JDBC connection URL through `DB_URL`. Passwords belong in environment variables, not committed source files. The server started during setup is a normal background process, not a new Windows service; start it through Laragon after rebooting.

## Build and test

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean package
java -jar .\target\asset-lending-0.0.1-SNAPSHOT.jar
```

To run the packaged app with MySQL, set the database variables above and use `java -jar .\target\asset-lending-0.0.1-SNAPSHOT.jar --spring.profiles.active=mysql`.

## Where to work

- `pom.xml`: dependency and build configuration. Maven downloads declared dependencies automatically.
- `src/main/java/com/sreeyasewu/assetlending`: Java application code.
- `src/main/resources/application*.properties`: shared and database-specific settings.
- `src/test/java`: tests.

Included dependencies: Spring Web MVC, Spring Data JPA/Hibernate, Spring Security, Jakarta Bean Validation, MySQL Connector/J, H2, Actuator, and Spring Boot testing support.

Setup verification passed: `mvnw.cmd verify` (one context test, no failures), executable JAR startup using the default MySQL profile, a successful MySQL connection, and an HTTP health response with `status: UP`. The verification app was stopped afterward; MySQL was left running.

Reference: [Spring Boot requirements](https://docs.spring.io/spring-boot/4.0/system-requirements.html), [Maven installation](https://maven.apache.org/install.html).

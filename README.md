# NEON RUNNER: DATA BREACH PROTOCOL


## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Project Structure](#project-structure)
3. [Building the Project](#building-the-project)
4. [Running the Game](#running-the-game)
5. [Running the Tests](#running-the-tests)
6. [Code Coverage (JaCoCo)](#code-coverage-jacoco)
7. [Cleaning the Build](#cleaning-the-build)
8. [Troubleshooting](#troubleshooting)

---

## Prerequisites

Before building or running the project, make sure the following tools are installed on your machine:

- **Java 21** (JDK 21 or later)  
  Verify with: `java -version`
- **Apache Maven 3.8+**  
  Verify with: `mvn -version`

> **Tip:** Make sure `JAVA_HOME` is set to your JDK 21 installation and that both `java` and `mvn` are available on your system's `PATH`.

---

## Project Structure

```
Spring2026Team11/
├── src/
│   ├── main/
│   │   └── java/          # Production source code (entry point: Main.java)
│   └── test/
│       └── java/          # JUnit test classes
├── Design/                # Design documents
├── Documents/             # Phase reports
├── pom.xml                # Maven build configuration
└── README.md
```

---

## Building the Project

Run the following commands from the **project root directory** (where `pom.xml` is located):

```bash
mvn compile
```

This compiles all source files under `src/main/java/`.

---

## Running the Game

```bash
mvn exec:java
```

This uses the `exec-maven-plugin` configured in `pom.xml` and launches the `Main` class directly.

Alternatively, you may create a .jar file by running:
```bash
mvn package
```
and using the following command to launch the game:
```bash
java -jar CMPT276Project-1.0-SNAPSHOT.jar
```

---

## Running the Tests

```bash
mvn test
```

This uses the Maven Surefire Plugin to automatically discover and execute all JUnit test classes under `src/test/java/`.

After running, detailed plain-text and XML reports are available in:

```
target/surefire-reports/
```

---

## Code Coverage (JaCoCo)

To measure line and branch coverage, run:

```bash
mvn verify
```

This runs the full test suite and generates an HTML coverage report at:

```
target/site/jacoco/index.html
```

Open that file in any browser to view per-class line and branch coverage results.

---

## Cleaning the Build

To remove all compiled output and start fresh:

```bash
mvn clean
```

To clean and rebuild in one step:

```bash
mvn clean compile
```

---

## Troubleshooting

| Problem | Fix |
|---|---|
| `java: error: release version 21 not supported` | Upgrade your JDK to version 21 or later. |
| `mvn: command not found` | Install Maven and ensure it is on your `PATH`. |
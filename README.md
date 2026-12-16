# Round-Robin Racing Game

A Java implementation of a round-robin racing simulation for the CSE233 Operating Systems course at Alamein International University. Each car will be represented by a thread, with the main thread scheduling cars in cyclic order.

## Project status

Project setup is in progress. The race configuration, car threads, scheduler, results, tests, and full usage documentation will be added in subsequent features.

## Requirements

- Java 17 or newer

## Build and test

Build and run tests from the project root with the Maven Wrapper (Maven 3.9.9 is downloaded automatically if needed):

```text
./mvnw -q test
```

On Windows, use `mvnw.cmd -q test`. Run instructions and the race input format will be documented when the race application is implemented.
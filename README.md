# Campus Ledger

Campus Ledger is a native Android app written in Java for the 1BAIL306 OOP lab. The Observation Book (page 33) and Record Book (page 48) list a teacher-led mobile app demo without describing the app. Campus Ledger uses the student registration, database, and marks-analysis exercises as its project brief.

## Run on Android

- Install `Campus-Ledger.apk` on an Android 8.0 (API 26) or newer device, or drag it onto a running Android emulator.
- To build from source, open this folder in Android Studio with a JDK 17 or 21 and Android SDK Platform 35. Select an Android device and run `app`. From PowerShell, the equivalent build command is `./gradlew.bat :app:assembleDebug`. Gradle writes the result to `app/build/outputs/apk/debug/app-debug.apk`.

## Demo walkthrough

1. In **Students**, add a student or load four fictional sample records into an empty register. Tap a row to edit it or delete it. Search by name, USN, or department.
2. In **Insights**, check the class average, pass count, highest scorers, and students above the average. The demo uses a pass mark of 40 out of 100. The four sample records produce an average of 78.5, with Meera and Aditi above average.
3. In **Lab tools**, run six values through the square/cube workers. Enter a message in the TCP exercise to send it to a loopback server and see the reply on the same device.

Student records persist in the app's local SQLite database. The USN is unique, semester runs from 1 to 8, and marks run from 0 to 100. The TCP demo opens a temporary listener on `127.0.0.1` and works without an internet connection.

## Experiment mapping

| Lab | Where the concept appears |
| --- | --- |
| 1 · Classes, objects, constructors | `Student` encapsulates its fields and chains its constructors with `this(...)`. |
| 2 · Inheritance, overloading, overriding | `Student` extends `Person` and overrides `describe()`. `StudentDirectory.find` has variants with and without a filter. |
| 3 · Packages, interfaces, polymorphism | The `student`, `data`, and `lab` packages organize the code. `StudentDirectory` calls the SQLite implementation through the `Repository<Student>` interface. The record card calls `describe()` through a `Person` reference. |
| 4 · Built-in and custom exceptions | The form catches `NumberFormatException` for malformed numbers and `ValidationException` for invalid data or a duplicate USN. |
| 5 · Generics and collections | `Repository<T>`, `List<Student>`, and `ArrayList` hold and expose typed records. |
| 6 · Lambdas and functional interfaces | `StudentDirectory.forEachAboveAverage` uses `Predicate`, `Function`, and `Consumer`. |
| 7 · Streams | Insights uses streams for average, highest mark, pass count, and above-average results. |
| 8 · Three threads | A generator produces six values about one second apart, alternating random even and odd values so both worker paths are visible. Separate workers compute the square and cube. |
| 9 · GUI and events | Android fields, buttons, and click listeners adapt the Swing registration form for a phone. |
| 10 · TCP networking | `TcpExperiment` sends a message and receives a response using `Socket` and `ServerSocket`. |
| 11 · SQL CRUD | `StudentDatabase` adapts the JDBC experiment using Android's `SQLiteOpenHelper` and supports all four CRUD operations. |
| 12 · Student information form | The native form validates and saves student details, then displays them in the register. This is the Android counterpart to the HTML/servlet form flow. |

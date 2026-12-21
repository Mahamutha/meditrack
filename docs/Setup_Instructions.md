# Setup Instructions


## 1. Install a JDK


MediTrack is compiled with `--release 17`, so any JDK 17 or newer works. The development machine used JDK 21.


**macOS (Homebrew)**


```bash
brew install openjdk@17
# Follow the caveats printed by brew, then open a new terminal.
```


**Windows or Linux:** install Eclipse Temurin 17 from https://adoptium.net and set `JAVA_HOME` to the install folder.


## 2. Verify the installation


```bash
java -version
javac -version
```


Both must report version 17 or higher.


![java -version and javac -version output](images/java-version.png)


## 3. Get the project and compile


```bash
cd meditrack
javac --release 17 -Xlint:all -d out $(find src -name '*.java')
```


`-d out` puts the compiled `.class` files in `out/`. That folder is in `.gitignore`.


## 4. Run the application


```bash
java -cp out com.airtribe.meditrack.Main              # starts with empty data
java -cp out com.airtribe.meditrack.Main --loadData   # starts with the CSV files in data/
java -cp out com.airtribe.meditrack.Main --reminders  # also prints reminders for appointments starting within the hour
```


## 5. Run the manual tests


```bash
java -cp out com.airtribe.meditrack.test.TestRunner
```


The runner prints PASS or FAIL for each check and exits with status 1 if any check fails.


The output is long, so it is shown in three screenshots, in order. Each one repeats a few lines from the one before, so no check is missing. The last one ends with `162 passed, 0 failed`.


![TestRunner output, part 1: the command, then validation to services](images/test-results-1.png)


![TestRunner output, part 2: services to the start of iterator](images/test-results-2.png)


![TestRunner output, part 3: iterator to the final count, 162 passed, 0 failed](images/test-results-3.png)


## 6. Generate JavaDoc (bonus)


```bash
javadoc -quiet -d docs/javadoc -sourcepath src/main/java -subpackages com.airtribe.meditrack
```


## 7. IDE setup (optional)


In IntelliJ IDEA: **File → Open** the `meditrack` folder, set the Project SDK to JDK 17 or newer, and mark `src/main/java` as the Sources root.


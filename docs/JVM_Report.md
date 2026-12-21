# JVM Report

This report explains how the JVM runs MediTrack. It covers the parts named in the brief.

## JDK, JRE and JVM

- **JVM (Java Virtual Machine):** the program that runs Java bytecode. It loads classes, manages memory, and runs or compiles the code.
- **JRE (Java Runtime Environment):** the JVM plus the standard class libraries (such as `java.util`). It is enough to *run* Java programs.
- **JDK (Java Development Kit):** the JRE plus development tools, mainly `javac` (the compiler), `javadoc`, and `jar`. It is needed to *compile* MediTrack.

Since Java 9 the separate JRE is no longer shipped. A JDK contains a full runtime image, and that is what this project uses.

## The path from source to running code

1. `javac` compiles each `.java` file into a `.class` file of **bytecode**. Bytecode is not machine code for any one CPU.
2. `java -cp out com.airtribe.meditrack.Main` starts the JVM and asks it to load `Main`.
3. The **class loader** finds, checks, and links the classes.
4. The **execution engine** runs the bytecode. It interprets it at first and compiles hot code to machine code.

## Class Loader

Class loading has three steps: **loading** (find the bytes), **linking** (verify, prepare, resolve), and **initialization** (run static initializers).

The JVM uses three built-in loaders, arranged in a parent-first chain:

| Loader | Loads | Example in MediTrack |
|---|---|---|
| Bootstrap | Core runtime classes (`java.base`) | `java.util.ArrayList`, `String` |
| Platform | Platform modules | (not used directly) |
| Application (System) | Classes on the classpath (`-cp out`) | `Main`, `Patient`, `DataStore` |

Because of parent-first delegation, the application loader asks its parent first. A class such as `java.lang.String` therefore always comes from the bootstrap loader, so user code cannot replace it.

**Where initialization matters in MediTrack.** `Constants` has a `static { }` block. The JVM runs it once, on the first use of `Constants.TAX_RATE`, before any value is read. `IdGenerator` uses the *lazy holder* idiom: `Holder` is not initialized until `getInstance()` is called, and the JVM guarantees that `Holder.INSTANCE` is created only once, even with several threads.

## Runtime Data Areas

| Area | Shared by | What it holds in MediTrack |
|---|---|---|
| **Method area** (metaspace in HotSpot) | All threads | Class metadata, method bytecode, static fields such as `Constants.TAX_RATE` and `Specialization` values |
| **Heap** | All threads | Every object: `Patient`, `Doctor`, `Bill`, the `ArrayList` and `HashMap` inside `DataStore`. Garbage-collected |
| **Java stack** | One per thread | One frame per method call (`main` → `run` → `doctorMenu` → `add`). Holds local variables and references |
| **PC register** | One per thread | The address of the bytecode instruction being run now |
| **Native method stack** | One per thread | Used by native (C/C++) code, such as parts of the I/O library |

A `Patient` object lives on the heap. The local variable `p` in a method is a reference on the stack that points to it. When `p` goes out of scope, the object becomes unreachable and the garbage collector can reclaim it.

## Execution Engine

The execution engine runs bytecode in two ways:

- **Interpreter:** reads one bytecode instruction at a time and performs it. Starts quickly, but is slower per operation.
- **JIT (Just-In-Time) compiler:** finds code that runs often ("hot" methods) and compiles it into native machine code while the program runs.

## JIT Compiler vs Interpreter

| | Interpreter | JIT compiler |
|---|---|---|
| Startup | Fast, no compile step | Slower to warm up |
| Steady-state speed | Slow | Fast |
| Work | Per instruction, every time | Once per hot method, then reused |

HotSpot (the JVM used here) starts with the interpreter. It compiles hot methods with **C1** (a quick compiler) and later with **C2** (an optimizing compiler). For a short console program like MediTrack, most of the run is interpreted. The JIT matters mainly for long-running server code.

## "Write Once, Run Anywhere"

The bytecode in `out/` is the same on every operating system. What differs is the JVM. Each platform has its own JVM that turns the same bytecode into that platform's machine code.

So the same `out/` folder runs on macOS, Windows, and Linux, as long as each machine has a JVM of version 17 or newer. This is why the project depends on `--release 17` rather than the JDK on the build machine: the bytecode version is fixed to 17, so a JDK 21 build still runs on JDK 17.

**Limits of the promise:** code that depends on the operating system, such as file path separators, can still behave differently. MediTrack uses `java.nio.file.Path`, which handles the separators for each platform.

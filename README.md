# Linear Algebra Engine (LAE)

A multithreaded Linear Algebra Engine implemented in Java.  
The engine parses nested linear algebra expressions from JSON files, builds an Abstract Syntax Tree (AST), and evaluates the computation concurrently using a custom-built thread pool and scheduling mechanism.

The supported operations are:
- Matrix addition (`+`)
- Matrix multiplication (`*`)
- Transposition (`T`)
- Negation (`-`)

The project focuses on safe shared-memory concurrency, fair task scheduling, and fine-grained synchronization.

---

## Concurrency Design

The thread pool and scheduling logic were implemented manually using Java monitor primitives.  
High-level concurrency frameworks such as `ExecutorService` or `ForkJoinPool` were intentionally avoided in order to build the scheduling and synchronization mechanisms from the ground up.

Synchronization is based on:

- `synchronized` blocks  
- `wait()`, `notify()`, `notifyAll()`  
- `ReentrantReadWriteLock` (for protecting shared vector data)

The goal was to design a lightweight concurrent execution engine while maintaining correctness and balanced workload distribution.

---

## High-Level Execution Flow

1. The input JSON file is parsed into a computation tree (`ComputationNode`).
2. The engine iteratively locates the next *resolvable* node (a node whose operands are already concrete matrices).
3. The operand matrices are loaded into two shared matrices (`M1` and `M2`).
4. The operation is decomposed into vector-level `Runnable` tasks.
5. The tasks are submitted as a batch to the custom executor.
6. The main thread blocks until all tasks in the batch complete.
7. The result (stored in `M1`) is written back into the computation tree.
8. Once the root node is resolved, the final matrix is written to the output file.

This batching mechanism ensures intermediate results are not reused before all concurrent updates have completed.

---

## Custom Thread Pool – `TiredExecutor`

The engine uses a custom thread pool composed of `TiredThread` workers.

Each worker:
- Has a hidden fatigue factor (randomized in the range 0.5–1.5)
- Tracks CPU time spent executing tasks
- Computes fatigue as:  
  `fatigue = fatigueFactor × timeUsed`

### Scheduling Policy

Tasks are assigned to the least-fatigued *idle* worker at submission time.

The executor:
- Maintains a dynamic ordering of idle workers based on current fatigue
- Re-evaluates fatigue after each task completion
- Blocks task submission if no workers are idle
- Uses a one-element handoff queue per worker
- Tracks active tasks using a shared counter to support batch synchronization

The objective is to reduce long-term workload imbalance by prioritizing less-fatigued threads.

Shutdown is handled gracefully using a poison-pill mechanism.

---

## Shared Memory Model

Two shared matrices (`M1`, `M2`) are reused throughout execution.

### `SharedMatrix`
- Manages an array of `SharedVector` instances
- Does not implement locking
- Responsible only for structural organization and orientation (Row-Major / Column-Major)

### `SharedVector`
- Wraps a `double[]`
- Owns a `ReentrantReadWriteLock`
- Supports concurrent reads via read lock
- Requires exclusive write lock for in-place updates

Tasks operate at vector granularity (e.g., computing one result row at a time).  
This fine-grained locking reduces contention compared to coarse matrix-level locking.

---

## Expression Handling

The parser supports nested expressions of arbitrary depth.

If an operator contains more than two operands, it is converted into a left-associative binary structure before execution.

For example:
`*(A, B, C)`
is evaluated as:
`((A * B) * C)`

This normalization simplifies scheduling and keeps task decomposition consistent.

---

## Error Handling

Before decomposing a computation into tasks, the engine validates:

- Matrix dimensions (for multiplication)
- Operand count (for unary and binary operators)

If an illegal operation is detected, execution stops and a JSON error message is written to the output file.  
No partial results are produced.

---

## Development Challenges

During development, several concurrency-related challenges arose:

- Ensuring the main thread blocks until all tasks in a batch complete without busy waiting  
- Preventing deadlocks when multiple tasks required overlapping write access  
- Recomputing fatigue ordering dynamically to avoid stale scheduling decisions  
- Avoiding unnecessary contention when multiple tasks read from the same vectors  
- Choosing an appropriate task granularity that balances scheduling overhead and parallel efficiency  

---

## Performance Considerations

The design aims to:

- Maximize worker utilization  
- Minimize idle time  
- Reduce synchronization bottlenecks  
- Avoid unnecessary blocking  

Parallelism becomes most effective for large matrices and wide computation trees.  
For small inputs, scheduling overhead may outweigh parallel gains.

---

## Build & Run

### Compile and Package

```bash
mvn clean package
```

### Run

The program expects three arguments:
`<number_of_threads> <input_file_path> <output_file_path>`

Example:

```bash
java -jar target/lga-1.0.jar 4 Examples/example1.json output.json
```

## Authors

- Noam Sannanes
- Topaz Mohaban

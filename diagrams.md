# Photo Lab: diagrams
PlantUML sources. Each diagram is also stored as a separate `.puml` file in this folder.
In IntelliJ IDEA: install the *PlantUML Integration* plugin (and Graphviz for the component diagram); the Markdown preview then renders the `plantuml` blocks below.

## Components and thread pools

Which classes exist, which ones students implement (yellow), and which pool runs which kind of work.

[1-components.puml](1-components.puml)

```plantuml
@startuml photolab-components
title Photo Lab: components and thread pools

skinparam componentStyle rectangle
skinparam shadowing false
skinparam defaultFontSize 12
skinparam component {
  BackgroundColor<<given>> #E8F0FE
  BorderColor<<given>> #4A6FA5
  BackgroundColor<<student>> #FFF2CC
  BorderColor<<student>> #BF9000
}
skinparam node {
  BackgroundColor #E2F0D9
  BorderColor #548235
}

legend right
  |= Colour |= Meaning |
  |<#E8F0FE> | given |
  |<#FFF2CC> | implemented by students |
endlegend

component "PhotoLab\n(experiment driver)" as Lab <<given>>

package "Part 1: data parallelism" {
  component "ParallelFilter\nsplitRows, apply, applyAsync" as PF <<student>>
  component "Filter / BoxBlurFilter\n(rows [from, to))" as Flt <<given>>
}

package "Part 2: asynchronous batch" {
  component "BatchRunner\nstart all, allOf, ordered reports" as Batch <<student>>
  component "Pipeline\nload -> filter -> save -> report" as Pipe <<student>>
  component "SequentialRunner\nstrategies S1 and S2" as Seq <<student>>
}

package "Part 3: pool pitfalls (extension)" {
  component "StarvationDemo\nbug + 2 fixes" as Starve <<student>>
}

package "Infrastructure" {
  component "Pools\nfixed(), close()" as Pools <<student>>
  component "NamedThreadFactory" as NTF <<student>>
  component "ImageSource\nsimulated disk" as Src <<given>>
  component "ImageReport / BatchResult / Config" as Data <<given>>
}

node "io pool\n(8 threads: io-1 ... io-8)" as IO
node "compute pool\n(one thread per core)" as CP

Lab --> Batch : S3
Lab --> Seq : S1, S2
Lab --> PF : Part 1
Lab --> Starve : Part 3
Lab ..> Pools : create / close pools

Batch --> Pipe : process(id) for every image
Pipe --> Src : load, save
Pipe --> PF : thenCompose(applyAsync)
Seq --> PF : S2 only (apply)
Seq --> Src
Starve --> PF
PF --> Flt : filter.apply(rows)

Pools --> NTF : names the threads
Pools ..> IO : creates
Pools ..> CP : creates

Pipe ..> IO : load, save
PF ..> CP : strips
Pipe ..> Data : builds
Batch ..> Data : returns

@enduml
```

## Sequence: asynchronous pipeline of one image (Part 2)

Starting all images without blocking, the stages of one image, failure and timeout paths, shutdown.

```plantuml
@startuml photolab-pipeline
title Photo Lab, Part 2: asynchronous pipeline of one image

skinparam shadowing false
skinparam sequenceMessageAlign left
autonumber

participant "main thread" as Main
participant BatchRunner as Batch
participant Pipeline as Pipe
participant "io pool" as IO
participant ImageSource as Src
participant ParallelFilter as PF
participant "compute pool" as CP
participant "timer\norTimeout(2000 ms)" as Timer

== Start: all images at once, nothing blocks ==
Main -> Batch : runAsync(cfg, 24 images)
loop for every image id
  Batch -> Pipe : process(id)
  Pipe -> IO : supplyAsync(load)
  Pipe -> Timer : orTimeout(2000 ms)
  Pipe --> Batch : CompletableFuture<ImageReport>\n(returns immediately)
  Batch -> Batch : thenAccept(progress line)
end
Batch -> Batch : allOf(all futures).join()\n(the only place where we wait)

== One image, running inside the pools ==
IO -> Src : load(id)  (sleeps 100-200 ms)

alt image is corrupted (id % 7 == 3)
  Src --> IO : CorruptedImageException
  IO --> Pipe : chain completes exceptionally
  Pipe -> Pipe : handle(...) -> ImageReport FAILED
else loaded
  Src --> IO : ImageData
  IO -> PF : thenCompose(applyAsync(img))
  note right of PF
    strips read the same source array
    and write different rows of dst:
    no locks needed
  end note
  PF -> CP : runAsync(strip 1)
  PF -> CP : runAsync(strip 2)
  PF -> CP : runAsync(strip k)
  CP --> PF : allOf(strips) completed
  PF --> IO : thenApplyAsync(save)
  IO -> Src : save(id, out)  (sleeps 50-100 ms)
  Src --> IO : done
  IO --> Pipe : result image
  Pipe -> Pipe : handle(...) -> ImageReport OK + checksum
end

== Slow image (id 5): the timeout wins ==
Timer -> Pipe : TimeoutException after 2000 ms
Pipe -> Pipe : handle(...) -> ImageReport TIMED_OUT
note over IO
  The load of image 5 is not stopped by orTimeout:
  it keeps sleeping until Pools.close() interrupts it.
end note

== Finish ==
Batch --> Main : allOf completes -> BatchResult\n(reports in id order, total time)
Main -> IO : Pools.close() (shutdown, awaitTermination, shutdownNow)
Main -> CP : Pools.close()

@enduml
```

## Sequence: starvation deadlock and two fixes (Part 3)

Why a blocking task in a one-thread pool hangs, and how to fix it in two ways.

```plantuml
@startuml photolab-starvation
title Photo Lab, Part 3: pool starvation deadlock and two fixes

skinparam shadowing false
skinparam sequenceMessageAlign left

participant "main thread" as Main
participant "pool\n(ONE thread: starve-1)" as Pool
participant ParallelFilter as PF

== The bug: a blocking task submits sub-tasks to its own pool ==
Main -> Pool : submit(outer task)
activate Pool
Pool -> PF : apply(img, pool, strips)
PF -> Pool : submit(strip 1..4)
note right of Pool
  The strips wait in the queue:
  the only thread is busy running the outer task.
end note
PF -> PF : Future.get()  blocks starve-1
note over Pool, PF #FFD9D9
  starve-1 waits for strips, the strips wait for starve-1.
  Nothing can ever run: the program hangs.
end note
Main -> Pool : outer.get(2 s)
Pool --> Main : TimeoutException
Main -> Pool : printStacks(), shutdownNow()
deactivate Pool

== Fix 1: do not block (non-blocking chain) ==
Main -> Pool : supplyAsync(...).thenCompose(applyAsync)
Pool -> PF : applyAsync(img, pool, strips)
PF -> Pool : runAsync(strip 1..4)
PF --> Pool : returns a future at once
note right of Pool
  The thread is free again and runs the queued strips
  one after another. The future completes.
end note
Pool --> Main : result (main waits, not a pool thread)

== Fix 2: separate pools ==
participant "coordinator pool\n(1 thread)" as Coord
participant "worker pool\n(N threads)" as Work
Main -> Coord : submit(outer task)
Coord -> PF : apply(img, workerPool, strips)
PF -> Work : submit(strip 1..4)
note right of Work
  Blocking in the coordinator is safe:
  the strips run in other threads.
end note
Work --> PF : strips done
PF --> Coord : result
Coord --> Main : result

@enduml
```
